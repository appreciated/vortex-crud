package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.CartLineRecord;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.PurchaseLineRecord;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.PurchaseRecord;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.SkuRecord;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.*;

final class CheckoutService {
    static final List<String> PICKUP_WINDOWS = List.of("09:00–12:00", "13:00–17:00");

    enum PickupLocation {
        RIVERFRONT("Riverfront store", false),
        CENTRAL("Central station", true),
        NORTHSIDE("Northside store", false);

        private final String label;
        private final boolean requiresWindow;

        PickupLocation(String label, boolean requiresWindow) {
            this.label = label;
            this.requiresWindow = requiresWindow;
        }

        String label() { return label; }
        boolean requiresWindow() { return requiresWindow; }

        String description(String window) {
            return requiresWindow && window != null ? label + " · " + window : label;
        }
    }

    /** Payments are mocked. The demo never asks for real card data. */
    enum Payment {
        TEST_CARD, DECLINED_TEST_CARD, AT_PICKUP;

        String key() { return "payment." + name().toLowerCase(Locale.ROOT); }
    }

    record Contact(String name, String email) {
        boolean valid() {
            return !name.isBlank() && email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
        }
    }

    record OrderDetails(PickupLocation pickup, String window, Contact contact, Payment payment, Locale language) {}

    record ReviewedItem(int cartLineId, int skuId, int productId, String name, String color,
                        String variant, int priceCents, int quantity) {
        int subtotal() { return Math.multiplyExact(priceCents, quantity); }
        String choice() { return color + " · " + variant; }
    }

    /** @param stock 0 if the product is no longer in the shop */
    record CartItem(ReviewedItem item, int photo, int stock) {}

    record Review(String key, List<ReviewedItem> items) {
        Review {
            items = List.copyOf(items);
        }

        int total() { return totalOf(items); }
    }

    record ReceiptItem(int skuId, String name, String option, int priceCents, int quantity) {}

    record Receipt(int id, LocalDate placedAt, String pickup, int totalCents, Contact contact, Payment payment,
                   OrderStatus status, List<ReceiptItem> items) {}

    /** The view translates the key that says why. */
    static class OrderRejected extends RuntimeException {
        private final String key;
        private final Object[] parameters;

        OrderRejected(String key, Object... parameters) {
            super(key);
            this.key = key;
            this.parameters = parameters;
        }

        String text() { return ShopUi.text(key, parameters); }
    }

    static final class CartChanged extends OrderRejected {
        CartChanged(String key, Object... parameters) { super(key, parameters); }
    }

    static final class PaymentDeclined extends OrderRejected {
        PaymentDeclined() { super("checkout.errors.payment-declined"); }
    }

    private record LoadedCart(List<CartItem> items, Map<Integer, SkuRecord> variants) {}

    private final ShopTables db;
    private final VortexCrudTransactions transactions;
    private final OrderMail mail;

    CheckoutService(ShopTables db, VortexCrudTransactions transactions, OrderMail mail) {
        this.mail = mail;
        this.db = db;
        this.transactions = transactions;
    }

    int itemCount(String shopperId) {
        return cartRows(shopperId).stream().mapToInt(CartLineRecord::getQuantity).sum();
    }

    List<CartItem> cart(String shopperId) {
        return loadCart(shopperId).items();
    }

    Review review(String shopperId) {
        return new Review(UUID.randomUUID().toString(), reviewedItems(cart(shopperId)));
    }

    void changeQuantity(String shopperId, int skuId, int delta) {
        transactions.executeWithoutResult(() -> {
            var store = db.cart.dataStoreInstance();
            var existing = store.getRecordsFromTableWhereFiltersEqual(List.of(
                    new StaticRouteFilter<>(CART_LINE.SHOPPER, shopperId),
                    new StaticRouteFilter<>(CART_LINE.SKU_ID, skuId)), 0, 1).stream().findFirst();
            long quantity = existing.map(CartLineRecord::getQuantity).orElse(0) + (long) delta;
            if (quantity <= 0) {
                existing.ifPresent(store::deleteRecord);
                return;
            }
            var sku = db.variants.dataStoreInstance().getRecordById(skuId);
            if (sku == null || quantity > 99 || delta > 0 && (quantity > sku.getStock()
                    || !db.products.dataStoreInstance().getRecordById(sku.getProductId()).getOffered())) {
                throw new CartChanged("cart.errors.no-more");
            }
            var row = existing.orElseGet(store::newInstance);
            row.setQuantity((int) quantity);
            if (existing.isEmpty()) {
                row.setShopper(shopperId);
                row.setSkuId(skuId);
                store.insertRecord(row);
            } else {
                store.updateRecordById(row);
            }
        });
    }

    int placeOrder(String shopperId, Review review, OrderDetails details) {
        var pickup = details.pickup();
        var window = details.window();
        if (pickup.requiresWindow() && (window == null || !PICKUP_WINDOWS.contains(window))) {
            throw new IllegalArgumentException("Choose a pickup window.");
        }
        if (!details.contact().valid()) {
            throw new IllegalArgumentException("Enter a name and a valid email address.");
        }
        return transactions.execute(() -> {
            var purchases = db.purchases.dataStoreInstance();
            var prior = purchases.getRecordsFromTableWhereFiltersEqual(List.of(
                    new StaticRouteFilter<>(PURCHASE.SHOPPER, shopperId),
                    new StaticRouteFilter<>(PURCHASE.REQUEST_KEY, review.key())), 0, 1);
            if (!prior.isEmpty()) return prior.getFirst().getId();

            var current = loadCart(shopperId);
            if (current.items().isEmpty() || !review.items().equals(reviewedItems(current.items()))) {
                throw new CartChanged("cart.errors.changed");
            }
            current.items().stream().filter(entry -> entry.item().quantity() > entry.stock()).findFirst().ifPresent(entry -> {
                throw new CartChanged("cart.errors.insufficient-stock", entry.item().name());
            });

            var order = purchases.newInstance();
            order.setRequestKey(review.key());
            order.setShopper(shopperId);
            order.setPlacedAt(LocalDate.now());
            order.setPickup(pickup.description(window));
            order.setTotalCents(review.total());
            order.setCustomerName(details.contact().name().strip());
            order.setCustomerEmail(details.contact().email().strip());
            order.setPayment(details.payment().name());
            order.setLanguage(details.language().getLanguage());
            order.setStatus(OrderStatus.PLACED);
            order.setToken(UUID.randomUUID().toString());
            purchases.insertRecord(order);
            for (var line : review.items()) {
                reserve(current.variants().get(line.skuId()), line);
                insertReceiptLine(order.getId(), line);
                db.cart.dataStoreInstance().deleteRecordById(line.cartLineId());
            }
            // Last, so that nothing is charged for an order that fails, and a declined payment releases the stock
            charge(details.payment());
            var receipt = receipt(order);
            transactions.afterCommit(() -> mail.confirm(order, receipt));
            return order.getId();
        });
    }

    void cancelOrder(String shopperId, int orderId) {
        var purchases = db.purchases.dataStoreInstance();
        var order = purchases.getRecordById(orderId);
        if (order == null || !shopperId.equals(order.getShopper())) return;
        cancel(order);
    }

    /** The order of the private link in the confirmation email. */
    Optional<PurchaseRecord> orderOf(String token) {
        return db.purchases.dataStoreInstance().getRecordsFromTableWhereColumnEquals(PURCHASE.TOKEN, token, 0, 1).stream().findFirst();
    }

    void cancelOrderOf(String token) {
        orderOf(token).ifPresent(this::cancel);
    }

    private void cancel(PurchaseRecord order) {
        order.setStatus(OrderStatus.CANCELLED);
        db.purchases.dataStoreInstance().updateRecordById(order);
    }

    private static void charge(Payment payment) {
        if (payment == Payment.DECLINED_TEST_CARD) throw new PaymentDeclined();
    }

    List<Receipt> receipts(String shopperId) {
        var orders = db.purchases.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                PURCHASE.SHOPPER, shopperId, PURCHASE.ID, 0, Integer.MAX_VALUE).reversed();
        return receipts(orders);
    }

    Receipt receipt(PurchaseRecord order) {
        return receipts(List.of(order)).getFirst();
    }

    private List<Receipt> receipts(List<PurchaseRecord> orders) {
        if (orders.isEmpty()) return List.of();

        var orderIds = orders.stream().map(order -> order.getId().toString()).toList();
        var items = db.lines.dataStoreInstance()
                .getRecordsFromTableWhereColumnIn(PURCHASE_LINE.PURCHASE_ID, orderIds, 0, Integer.MAX_VALUE).stream()
                .collect(Collectors.groupingBy(PurchaseLineRecord::getPurchaseId, Collectors.mapping(
                        item -> new ReceiptItem(item.getSkuId(), item.getName(), item.getVariant(),
                                item.getPriceCents(), item.getQuantity()), Collectors.toUnmodifiableList())));
        return orders.stream().map(order -> new Receipt(order.getId(), order.getPlacedAt(), order.getPickup(),
                order.getTotalCents(), new Contact(order.getCustomerName(), order.getCustomerEmail()), Payment.valueOf(order.getPayment()),
                order.getStatus(), items.getOrDefault(order.getId(), List.of()))).toList();
    }

    static int totalOf(List<ReviewedItem> items) {
        return items.stream().mapToInt(ReviewedItem::subtotal).reduce(0, Math::addExact);
    }

    private static List<ReviewedItem> reviewedItems(List<CartItem> items) {
        return items.stream().map(CartItem::item).toList();
    }

    private List<CartLineRecord> cartRows(String shopperId) {
        return db.cart.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                CART_LINE.SHOPPER, shopperId, CART_LINE.ID, 0, Integer.MAX_VALUE);
    }

    private LoadedCart loadCart(String shopperId) {
        var rows = cartRows(shopperId);
        if (rows.isEmpty()) return new LoadedCart(List.of(), Map.of());

        var skuIds = rows.stream().map(row -> row.getSkuId().toString()).distinct().toList();
        var variants = db.variants.dataStoreInstance().getRecordsFromTableWhereColumnIn(SKU.ID, skuIds, 0, skuIds.size())
                .stream().collect(Collectors.toMap(SkuRecord::getId, Function.identity()));
        var productIds = variants.values().stream().map(sku -> sku.getProductId().toString()).distinct().toList();
        var products = db.products.dataStoreInstance().getRecordsFromTableWhereColumnIn(PRODUCT.ID, productIds, 0, productIds.size())
                .stream().collect(Collectors.toMap(product -> product.getId(), Function.identity()));
        var items = rows.stream().map(row -> {
            var sku = variants.get(row.getSkuId());
            var product = products.get(sku.getProductId());
            return new CartItem(new ReviewedItem(row.getId(), sku.getId(), product.getId(), product.getName(),
                    product.getColor(), sku.getVariant(), product.getPriceCents(), row.getQuantity()),
                    product.getPhoto(), product.getOffered() ? sku.getStock() : 0);
        }).toList();
        return new LoadedCart(items, variants);
    }

    private void reserve(SkuRecord sku, ReviewedItem item) {
        int stock = sku.getStock();
        sku.setStock(stock - item.quantity());
        if (!db.variants.dataStoreInstance().updateRecordByIdIfUnchanged(sku, SKU.STOCK, stock)) {
            throw new CartChanged("cart.errors.stock-changed", item.name());
        }
    }

    private void insertReceiptLine(int orderId, ReviewedItem line) {
        var items = db.lines.dataStoreInstance();
        var item = items.newInstance();
        item.setPurchaseId(orderId);
        item.setSkuId(line.skuId());
        item.setName(line.name());
        item.setVariant(line.choice());
        item.setPriceCents(line.priceCents());
        item.setQuantity(line.quantity());
        items.insertRecord(item);
    }
}
