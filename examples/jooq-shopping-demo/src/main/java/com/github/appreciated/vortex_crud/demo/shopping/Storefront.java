package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.ui.components.StepperForm;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.*;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.annotation.SpringComponent;
import com.vaadin.flow.spring.annotation.UIScope;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.TableField;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionOperations;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.*;

import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.*;
import static io.github.dr0idbot.vlucide.LucideIcon.*;

@SpringComponent
@UIScope
public class Storefront extends Div implements RouterLayout {
    private static final List<String> PICKUP = List.of("Riverfront store", "Central station", "Northside store");
    private static final List<String> CATEGORIES = List.of("All gear", "Packs", "Apparel", "Camp");
    private static final List<String> SORT = List.of("Featured", "Price low to high", "Price high to low");
    private final ShopTables db;
    private final ReflectionService<TableField<?, ?>> fields;
    private final TransactionOperations transactions;
    private final Shopper shopper;
    private final Span count = new Span();
    private final TextField search = new TextField();

    record Shopper(String id, Set<Integer> saved) implements java.io.Serializable {
        Shopper() { this(UUID.randomUUID().toString(), new HashSet<>()); }

        static Shopper current() {
            var session = VaadinSession.getCurrent();
            if (session.getAttribute(Shopper.class) == null) session.setAttribute(Shopper.class, new Shopper());
            return session.getAttribute(Shopper.class);
        }
    }

    record Product(int id, String name, String category, String description, String color, int cents, int photo) {}
    record Variant(int id, String label, int stock) {}
    record Line(int id, Product product, Variant variant, int quantity) {
        int subtotal() { return Math.multiplyExact(product.cents(), quantity); }
        String choice() { return product.color() + " · " + variant.label(); }
    }
    record Review(String key, List<Line> lines) {
        int total() { return lines.stream().mapToInt(Line::subtotal).reduce(0, Math::addExact); }
    }

    static class CartChanged extends RuntimeException {
        CartChanged(String message) { super(message); }
    }

    @Tag("strong")
    static class Strong extends Component {
        Strong(String text) {
            getElement().setText(text);
        }
    }

    @Autowired
    public Storefront(ShopTables db, ReflectionService<TableField<?, ?>> fields, TransactionOperations transactions) {
        this(db, fields, transactions, Shopper.current());
    }

    Storefront(ShopTables db, ReflectionService<TableField<?, ?>> fields, TransactionOperations transactions, Shopper shopper) {
        this.db = db;
        this.fields = fields;
        this.transactions = transactions;
        this.shopper = shopper;
        addClassName("ridgeline");
        search.setPlaceholder("Search gear, colors and collections");
        search.setAriaLabel("Search products");
        search.setPrefixComponent(SEARCH.create());
        search.setClearButtonVisible(true);
        search.addKeyPressListener(Key.ENTER,
                e -> UI.getCurrent().navigate("shop", QueryParameters.simple(Map.of("q", search.getValue().strip()))));
        var cart = nav("cart", "Cart", SHOPPING_CART);
        count.addClassName("cart-count");
        cart.add(count);
        var brand = link("shop", "", "brand");
        brand.add(new Image("logo.png", ""), new Span("RIDGELINE"));
        add(box("mast", brand, search,
                box("links", nav("saved", "Saved", HEART), nav("orders", "Orders", PACKAGE), cart)));
    }

    private int number(Object row, TableField<?, ?> field) { return (int) fields.getValue(row, field); }

    private Product product(ProductRecord row) {
        return new Product((int) fields.getId(row), fields.getString(row, PRODUCT.NAME),
                fields.getString(row, PRODUCT.CATEGORY), fields.getString(row, PRODUCT.DESCRIPTION),
                fields.getString(row, PRODUCT.COLOR), number(row, PRODUCT.PRICE_CENTS), number(row, PRODUCT.PHOTO));
    }

    private Variant variant(SkuRecord row) {
        return new Variant((int) fields.getId(row), fields.getString(row, SKU.VARIANT), number(row, SKU.STOCK));
    }

    private List<Variant> variants(int productId) {
        return db.variants.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                SKU.PRODUCT_ID, productId, SKU.ID, 0, Integer.MAX_VALUE).stream().map(this::variant).toList();
    }

    private List<CartLineRecord> cartRows() {
        return db.cart.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                CART_LINE.SHOPPER, shopper.id(), CART_LINE.ID, 0, Integer.MAX_VALUE);
    }

    private List<Line> lines() {
        return cartRows().stream().map(row -> {
            var sku = db.variants.dataStoreInstance().getRecordById(number(row, CART_LINE.SKU_ID));
            var item = db.products.dataStoreInstance().getRecordById(number(sku, SKU.PRODUCT_ID));
            return new Line((int) fields.getId(row), product(item), variant(sku), number(row, CART_LINE.QUANTITY));
        }).toList();
    }

    private void updateCount() {
        count.setText(String.valueOf(cartRows().stream().mapToInt(r -> number(r, CART_LINE.QUANTITY)).sum()));
    }

    void change(int skuId, int delta) {
        transactions.executeWithoutResult(status -> {
            var store = db.cart.dataStoreInstance();
            var existing = cartRows().stream().filter(r -> number(r, CART_LINE.SKU_ID) == skuId).findFirst();
            int quantity = existing.map(r -> number(r, CART_LINE.QUANTITY)).orElse(0) + delta;
            if (quantity <= 0) {
                existing.ifPresent(store::deleteRecord);
                return;
            }
            var sku = db.variants.dataStoreInstance().getRecordById(skuId);
            if (sku == null || quantity > 99 || delta > 0 && quantity > number(sku, SKU.STOCK)) {
                throw new CartChanged("No more of this option available.");
            }
            var row = existing.orElseGet(store::newInstance);
            fields.setValue(row, CART_LINE.QUANTITY, quantity);
            if (existing.isEmpty()) {
                fields.setValue(row, CART_LINE.SHOPPER, shopper.id());
                fields.setValue(row, CART_LINE.SKU_ID, skuId);
                store.insertRecord(row);
            } else {
                store.updateRecordById(row);
            }
        });
    }

    Review review() { return new Review(UUID.randomUUID().toString(), lines()); }

    private List<PurchaseRecord> purchases() {
        return db.purchases.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                PURCHASE.SHOPPER, shopper.id(), PURCHASE.ID, 0, Integer.MAX_VALUE).reversed();
    }

    // One SQLite connection serializes checkouts. All configured stores participate in the same commit.
    int place(Review review, String pickup, String window) {
        if (!PICKUP.contains(pickup)) throw new IllegalArgumentException("Invalid pickup location");
        if (requiresWindow(pickup) && (window == null || window.isBlank())) {
            throw new IllegalArgumentException("This location requires a pickup window");
        }
        return transactions.execute(status -> {
            var replay = purchases().stream().filter(p -> review.key().equals(fields.getString(p, PURCHASE.REQUEST_KEY)))
                    .findFirst();
            if (replay.isPresent()) return (int) fields.getId(replay.get());
            var current = lines();
            if (current.isEmpty() || current.size() != review.lines().size()) {
                throw new CartChanged("Your cart changed. Review it before ordering.");
            }
            var orders = db.purchases.dataStoreInstance();
            var order = orders.newInstance();
            fields.setValue(order, PURCHASE.REQUEST_KEY, review.key());
            fields.setValue(order, PURCHASE.SHOPPER, shopper.id());
            fields.setValue(order, PURCHASE.PLACED_AT, LocalDate.now().toString());
            fields.setValue(order, PURCHASE.PICKUP, window == null ? pickup : pickup + " · " + window);
            fields.setValue(order, PURCHASE.TOTAL_CENTS, review.total());
            int orderId = Integer.parseInt(orders.insertRecord(order).toString());
            for (int i = 0; i < current.size(); i++) {
                Line line = current.get(i);
                Line shown = review.lines().get(i);
                if (line.id() != shown.id() || !line.product().equals(shown.product())
                        || line.quantity() != shown.quantity() || line.variant().id() != shown.variant().id()
                        || !line.variant().label().equals(shown.variant().label())) {
                    throw new CartChanged("Your cart or a price changed. Review it before ordering.");
                }
                if (line.quantity() > line.variant().stock()) {
                    throw new CartChanged("Insufficient stock for " + line.product().name() + ". Update your cart.");
                }
                var inventory = db.variants.dataStoreInstance();
                var sku = inventory.getRecordById(line.variant().id());
                fields.setValue(sku, SKU.STOCK, line.variant().stock() - line.quantity());
                inventory.updateRecordById(sku);

                var items = db.lines.dataStoreInstance();
                var item = items.newInstance();
                fields.setValue(item, PURCHASE_LINE.PURCHASE_ID, orderId);
                fields.setValue(item, PURCHASE_LINE.SKU_ID, line.variant().id());
                fields.setValue(item, PURCHASE_LINE.NAME, line.product().name());
                fields.setValue(item, PURCHASE_LINE.VARIANT, line.choice());
                fields.setValue(item, PURCHASE_LINE.PRICE_CENTS, line.product().cents());
                fields.setValue(item, PURCHASE_LINE.QUANTITY, line.quantity());
                items.insertRecord(item);
                db.cart.dataStoreInstance().deleteRecordById(line.id());
            }
            return orderId;
        });
    }

    Component render(String page, QueryParameters query) {
        updateCount();
        String term = query.getSingleParameter("q").orElse("");
        search.setValue("shop".equals(page) ? term : "");
        return box("content", switch (page) {
            case "product" -> detail(query.getSingleParameter("id").orElse(""));
            case "saved" -> box("section", new H1("Saved gear"), catalog(allProducts().stream()
                    .filter(product -> shopper.saved().contains(product.id())).toList(), "Save gear to compare it later."));
            case "cart" -> cart();
            case "checkout" -> checkout();
            case "orders" -> orders(query.getSingleParameter("id").orElse(""));
            default -> shop(query, term);
        });
    }

    private List<Product> allProducts() {
        return db.products.dataStoreInstance().getRecordsFromTable(0, Integer.MAX_VALUE).stream().map(this::product).toList();
    }

    private Component shop(QueryParameters query, String term) {
        String category = query.getSingleParameter("category").filter(CATEGORIES::contains).orElse(CATEGORIES.getFirst());
        String order = query.getSingleParameter("sort").filter(SORT::contains).orElse(SORT.getFirst());
        var chips = box("categories");
        for (String item : CATEGORIES) {
            var chip = link(shopUrl(item, term, order), item, "chip");
            if (category.equals(item)) chip.getElement().setAttribute("aria-current", "page");
            chips.add(chip);
        }
        var sort = new Select<String>();
        sort.setAriaLabel("Sort products");
        sort.setItems(SORT);
        sort.setValue(order);
        sort.addValueChangeListener(e -> UI.getCurrent().navigate(shopUrl(category, term, e.getValue())));
        var result = allProducts().stream().filter(p -> category.equals(CATEGORIES.getFirst()) || p.category().equals(category))
                .filter(p -> (p.name() + " " + p.category() + " " + p.color()).toLowerCase(Locale.ROOT)
                        .contains(term.toLowerCase(Locale.ROOT)));
        if (order.equals(SORT.get(1))) result = result.sorted(Comparator.comparingInt(Product::cents));
        if (order.equals(SORT.get(2))) result = result.sorted(Comparator.comparingInt(Product::cents).reversed());
        var products = result.toList();
        var shelf = box("section", box("shelf-title", new H2(term.isBlank() ? "Shop gear" : "Results for “" + term + "”"),
                new Span(products.size() + " items"), sort), chips, catalog(products, "No gear matches this search."));
        if (!term.isBlank() || !category.equals(CATEGORIES.getFirst())) return shelf;
        var hero = box("hero", box("hero-copy", new H1("Out there is better."), new Paragraph("Trail-tested gear for camp, summit and everywhere between."),
                link("shop?category=Packs", "Shop packs", "primary")));
        return box("home", hero, shelf);
    }

    private static String shopUrl(String category, String term, String order) {
        return "shop?" + QueryParameters.simple(Map.of("category", category, "q", term, "sort", order)).getQueryString();
    }

    private Component catalog(List<Product> products, String empty) {
        if (products.isEmpty()) return box("empty", new Paragraph(empty), link("shop", "Browse all gear", "primary"));
        var grid = box("products");
        for (var item : products) {
            var photoLink = link(productUrl(item), "", "product-photo");
            photoLink.getElement().setAttribute("aria-label", "View " + item.name());
            photoLink.add(photo(item));
            grid.add(box("product-card", box("photo-container", photoLink, save(item)),
                    box("product-info", new Span(item.category()), link(productUrl(item), item.name(), "product-name"),
                            box("product-meta", new Span(item.color()), new Strong(money(item.cents()))))));
        }
        return grid;
    }

    private Button save(Product item) {
        var button = new Button(HEART.create());
        button.addClassName("save-item");
        button.setAriaLabel("Save " + item.name());
        button.getElement().setAttribute("aria-pressed", String.valueOf(shopper.saved().contains(item.id())));
        button.addClickListener(e -> {
            boolean saved = !shopper.saved().remove(item.id());
            if (saved) shopper.saved().add(item.id());
            button.getElement().setAttribute("aria-pressed", String.valueOf(saved));
            Notification.show(saved ? "Saved to your list" : "Removed from saved gear");
        });
        return button;
    }

    private Component detail(String id) {
        ProductRecord row = id.matches("[1-9][0-9]{0,8}") ? db.products.dataStoreInstance().getRecordById(Integer.parseInt(id)) : null;
        if (row == null) return box("empty", new H1("Product unavailable"), link("shop", "Browse gear", "primary"));
        Product item = product(row);
        var variants = variants(item.id());
        var option = new Select<Variant>();
        option.setLabel("Option");
        option.setItems(variants);
        option.setItemLabelGenerator(v -> v.label() + (v.stock() == 0 ? " · Sold out" : ""));
        option.setValue(variants.stream().filter(v -> v.stock() > 0).findFirst().orElse(variants.getFirst()));
        var availability = new Span();
        availability.addClassName("availability");
        var add = new Button("Add to cart", SHOPPING_CART.create(), e -> {
            try {
                change(option.getValue().id(), 1);
                updateCount();
                Notification.show("Added " + item.name() + " to cart");
            } catch (CartChanged ex) {
                Notification.show(ex.getMessage());
            }
        });
        add.addClassName("primary");
        Runnable update = () -> {
            int stock = option.getValue().stock();
            availability.setText(stock == 0 ? "Sold out" : stock <= 3 ? "Only " + stock + " left" : "In stock");
            add.setEnabled(stock > 0);
        };
        option.addValueChangeListener(e -> update.run());
        update.run();
        return box("section", link("shop", "← Back to shop", "back"),
                box("detail", photo(item), box("detail-info", new Span(item.category()), new H1(item.name()),
                        new Strong(money(item.cents())), new Paragraph(item.description()), new Span(item.color()),
                        option, availability, box("detail-actions", add, save(item)))));
    }

    private Component cart() {
        var panel = box("section");
        fillCart(panel);
        return panel;
    }

    private void fillCart(Div panel) {
        var review = review();
        updateCount();
        panel.removeAll();
        panel.add(new H1("Your cart"));
        if (review.lines().isEmpty()) {
            panel.add(box("empty", new Paragraph("Your cart is empty."), link("shop", "Browse gear", "primary")));
            return;
        }
        var list = box("paper");
        for (var line : review.lines()) {
            var minus = new Button(MINUS.create(), e -> edit(panel, line, -1));
            minus.setAriaLabel("Decrease quantity of " + line.product().name());
            var plus = new Button(PLUS.create(), e -> edit(panel, line, 1));
            plus.setAriaLabel("Increase quantity of " + line.product().name());
            var remove = new Button("Remove", e -> edit(panel, line, -line.quantity()));
            var item = box("line", photo(line.product()), box("line-main", link(productUrl(line.product()),
                    line.product().name(), "product-name"), new Span(line.choice()),
                    new Span(line.quantity() > line.variant().stock() ? "Stock changed. Reduce quantity." : money(line.product().cents()))),
                    box("quantity", minus, new Span(String.valueOf(line.quantity())), plus), new Strong(money(line.subtotal())), remove);
            list.add(item);
        }
        panel.add(box("split", list, box("paper summary", new H2("Summary"),
                new Strong(money(review.total())), link("checkout", "Checkout", "primary"))));
    }

    private void edit(Div panel, Line line, int change) {
        try {
            change(line.variant().id(), change);
        } catch (CartChanged ex) {
            Notification.show(ex.getMessage());
        }
        fillCart(panel);
    }

    private Component checkout() {
        var review = review();
        if (review.lines().isEmpty()) return cart();
        var pickup = new Select<String>();
        pickup.setLabel("Pickup location");
        pickup.setItems(PICKUP);
        pickup.setValue(PICKUP.getFirst());
        var summary = box("paper summary", new H2("Order summary"));
        review.lines().forEach(line -> summary.add(box("summary-line",
                new Span(line.quantity() + " × " + line.product().name() + " · " + line.choice()),
                new Strong(money(line.subtotal())))));
        summary.add(new Strong(money(review.total())));
        var feedback = new Span();
        feedback.getElement().setAttribute("role", "status");
        var pickupStep = box("summary", pickup, new Paragraph("Choose a store for local pickup."));
        var window = new Select<String>();
        window.setLabel("Pickup window");
        window.setItems("Morning · 09:00–12:00", "Afternoon · 13:00–17:00");
        var reviewPickup = new Paragraph(pickup.getValue());
        var reviewStep = box("summary", new H2("Review your order"), reviewPickup,
                new Paragraph("Demo order for pickup. No payment is collected."), feedback);
        var locationStep = new StepperForm.Step("pickup", "Pickup", pickupStep);
        var windowStep = new StepperForm.Step("window", "Time window", box("summary", window), () ->
                window.isEmpty() ? StepperForm.Validation.invalid("Choose a pickup window.") : StepperForm.Validation.valid());
        var confirmation = new StepperForm.Step("review", "Review", reviewStep);
        var stepper = new StepperForm(List.of(locationStep, confirmation), "Back", "Continue", "Place demo order",
                StepperForm.Validation::valid, () -> {
            try {
                int id = place(review, pickup.getValue(), requiresWindow(pickup.getValue()) ? window.getValue() : null);
                UI.getCurrent().navigate("orders", QueryParameters.simple(Map.of("id", String.valueOf(id))));
            } catch (CartChanged ex) {
                feedback.setText(ex.getMessage());
            }
        });
        Runnable updatePickup = () -> reviewPickup.setText(requiresWindow(pickup.getValue()) && !window.isEmpty()
                ? pickup.getValue() + " · " + window.getValue() : pickup.getValue());
        pickup.addValueChangeListener(event -> {
            stepper.setSteps(requiresWindow(event.getValue()) ? List.of(locationStep, windowStep, confirmation)
                    : List.of(locationStep, confirmation));
            updatePickup.run();
        });
        window.addValueChangeListener(event -> updatePickup.run());
        return box("section", link("cart", "← Back to cart", "back"), new H1("Checkout"),
                box("split", box("paper", stepper), summary));
    }

    private static boolean requiresWindow(String pickup) { return "Central station".equals(pickup); }

    private Component orders(String selected) {
        var panel = box("section", new H1("Your orders"));
        var orders = purchases();
        if (orders.isEmpty()) return box("section", new H1("Your orders"), box("empty", new Paragraph("No orders yet."), link("shop", "Browse gear", "primary")));
        for (var order : orders) {
            int id = (int) fields.getId(order);
            var heading = String.valueOf(id).equals(selected) ? "Order placed" : "Order #" + id;
            var list = box("paper receipt", new H2(heading),
                    new Span(fields.getString(order, PURCHASE.PLACED_AT) + " · " + fields.getString(order, PURCHASE.PICKUP)));
            var items = db.lines.dataStoreInstance().getRecordsFromTableWhereColumnEquals(
                    PURCHASE_LINE.PURCHASE_ID, id, 0, Integer.MAX_VALUE);
            for (var item : items) {
                list.add(box("summary-line",
                        new Span(number(item, PURCHASE_LINE.QUANTITY) + " × " + fields.getString(item, PURCHASE_LINE.NAME)
                                + " · " + fields.getString(item, PURCHASE_LINE.VARIANT)),
                        new Strong(money(number(item, PURCHASE_LINE.PRICE_CENTS)))));
            }
            list.add(new Strong(money(number(order, PURCHASE.TOTAL_CENTS))));
            panel.add(list);
        }
        return panel;
    }

    private static String money(int cents) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(java.math.BigDecimal.valueOf(cents, 2));
    }

    private static String productUrl(Product product) { return "product?id=" + product.id(); }

    private static Div photo(Product item) {
        var photo = box("gear");
        int cell = item.photo() - 1;
        photo.getStyle().set("background-position", (cell % 3 * 50) + "% " + (cell / 3 * 50) + "%");
        return photo;
    }

    private static Anchor nav(String href, String title, LucideIcon icon) {
        var anchor = link(href, "", "nav-link");
        var graphic = icon.create();
        graphic.addClassName("nav-icon");
        graphic.getElement().setAttribute("aria-hidden", "true");
        anchor.getElement().setAttribute("aria-label", title);
        anchor.add(graphic, new Span(title));
        return anchor;
    }

    private static Anchor link(String href, String title, String style) {
        var anchor = new Anchor(href, title);
        anchor.addClassName(style);
        return anchor;
    }

    private static Div box(String css, Component... children) {
        var box = new Div(children);
        box.addClassNames(css.split(" "));
        return box;
    }
}
