package com.github.appreciated.vortex_forge.demo.shopping;

import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.core.security.VortexLogoutService;
import com.github.appreciated.vortex_forge.demo.shopping.jooq.tables.records.ProductRecord;
import com.github.appreciated.vortex_forge.demo.shopping.jooq.tables.records.SkuRecord;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinResponse;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.annotation.SpringComponent;
import com.vaadin.flow.spring.annotation.UIScope;
import io.github.dr0idbot.vlucide.LucideIcon;
import jakarta.servlet.http.Cookie;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.*;

import static com.github.appreciated.vortex_forge.demo.shopping.ShopUi.*;
import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.PRODUCT;
import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.SKU;
import static io.github.dr0idbot.vlucide.LucideIcon.*;

@SpringComponent
@UIScope
public class Storefront extends Div implements RouterLayout {
    static final List<String> CATEGORIES = List.of("All gear", "Packs", "Apparel", "Camp");
    private static final int PAGE_SIZE = 24;
    private static final List<String> SORT = List.of("Featured", "Price low to high", "Price high to low");
    private final ShopTables db;
    private final DSLContext dsl;
    private final CheckoutService checkoutService;
    private final CheckoutView checkout;
    private final Shopper shopper;
    private final Span count = new Span();
    private final TextField search = new TextField();
    private final CurrentUser currentUser;
    private final Div shopperLinks;
    private final Div staff;
    private final Anchor staffSignIn = link("login", text("staff.sign-in"), "back");

    record Shopper(String id, Set<Integer> saved) implements java.io.Serializable {
        private static final String COOKIE = "ridgeline-shopper";

        static Shopper current() {
            var session = VaadinSession.getCurrent();
            if (session.getAttribute(Shopper.class) == null) session.setAttribute(Shopper.class, new Shopper(rememberedId(), new HashSet<>()));
            return session.getAttribute(Shopper.class);
        }

        /** The cookie leads to the cart and the orders after the session has ended. It works like a password, so scripts can't read it. */
        private static String rememberedId() {
            var request = VaadinRequest.getCurrent();
            var cookies = Optional.ofNullable(request.getCookies()).orElse(new Cookie[0]);
            var id = Arrays.stream(cookies).filter(cookie -> COOKIE.equals(cookie.getName())).map(Cookie::getValue)
                    .findFirst().orElseGet(() -> UUID.randomUUID().toString());
            var cookie = new Cookie(COOKIE, id);
            cookie.setMaxAge((int) Duration.ofDays(365).toSeconds());
            cookie.setPath("/");
            cookie.setHttpOnly(true);
            cookie.setSecure(request.isSecure());
            cookie.setAttribute("SameSite", "Lax");
            VaadinResponse.getCurrent().addCookie(cookie);
            return id;
        }
    }

    @Autowired
    public Storefront(ShopTables db, DSLContext dsl, CheckoutService checkoutService,
                      CurrentUser currentUser, VortexLogoutService logoutService) {
        this.currentUser = currentUser;
        this.db = db;
        this.dsl = dsl;
        this.checkoutService = checkoutService;
        shopper = Shopper.current();
        checkout = new CheckoutView(checkoutService, shopper.id(), this::updateCount);
        addClassName("ridgeline");
        search.setPlaceholder(text("shop.search-placeholder"));
        search.setAriaLabel(text("shop.search"));
        search.setPrefixComponent(SEARCH.create());
        search.setClearButtonVisible(true);
        search.addKeyPressListener(Key.ENTER,
                e -> UI.getCurrent().navigate("shop", QueryParameters.simple(Map.of("q", search.getValue().strip()))));
        var cart = nav("cart", text("route.cart"), SHOPPING_CART);
        count.addClassName("cart-count");
        cart.add(count);
        var brand = link("shop", "", "brand");
        brand.add(new Image("VAADIN/branding/logo.png", ""), new Span("RIDGELINE"));
        staff = box("links nav-group",
                nav("staff", text("staff.title"), CLIPBOARD_LIST),
                nav("products", text("route.products"), TAG),
                nav("low-stock", text("route.low-stock"), TRIANGLE_ALERT),
                nav("accounts", text("staff.accounts"), USERS),
                new Button(text("staff.sign-out"), e -> logoutService.logout()));
        shopperLinks = box("links nav-group",
                nav("saved", text("route.saved"), HEART),
                nav("orders", text("route.orders"), PACKAGE),
                cart);
        add(box("mast", brand, search, box("links", shopperLinks, staff)));
    }

    /** Signing in and out leaves the shop's layout, which stays the same for the whole browser tab. */
    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        boolean signedIn = currentUser.id() != null;
        staff.setVisible(signedIn);
        shopperLinks.setVisible(!signedIn);
        search.setVisible(!signedIn);
        staffSignIn.setVisible(!signedIn);
        updateCount();
    }

    private void updateCount() {
        count.setText(String.valueOf(checkoutService.itemCount(shopper.id())));
    }

    Component render(String page, QueryParameters query) {
        updateCount();
        UI.getCurrent().getPage().executeJs("window.scrollTo(0, 0)");
        String term = query.getSingleParameter("q").orElse("");
        search.setValue("shop".equals(page) ? term : "");
        return box("shop-content", switch (page) {
            case "product" -> detail(query.getSingleParameter("id").orElse(""));
            case "saved" -> box("section", new H1(text("saved.title")), catalog(
                    dsl.selectFrom(PRODUCT).where(OFFERED.and(PRODUCT.ID.in(shopper.saved()))).orderBy(PRODUCT.ID).fetch(),
                    text("saved.empty")));
            case "cart" -> checkout.cart();
            case "checkout" -> checkout.checkout();
            case "orders" -> checkout.orders(query.getSingleParameter("id").orElse(""));
            case "order" -> checkout.order(query.getSingleParameter("token").orElse(""));
            default -> shop(query, term);
        });
    }

    /** Products without an option can't be ordered, so they stay hidden until staff add one. */
    static final Condition OFFERED = DSL.condition(PRODUCT.OFFERED).and(DSL.exists(DSL.selectOne().from(SKU).where(SKU.PRODUCT_ID.eq(PRODUCT.ID))));

    static Condition matching(String category, String term) {
        var searchText = DSL.concat(PRODUCT.NAME, DSL.inline(" "), PRODUCT.CATEGORY, DSL.inline(" "), PRODUCT.COLOR);
        return (category.equals(CATEGORIES.getFirst()) ? OFFERED : OFFERED.and(PRODUCT.CATEGORY.eq(category)))
                .and(term.isBlank() ? DSL.noCondition() : searchText.containsIgnoreCase(term));
    }

    static List<ProductRecord> findProducts(DSLContext dsl, String category, String term, String order, int page) {
        return dsl.selectFrom(PRODUCT)
                .where(matching(category, term))
                .orderBy(order.equals(SORT.get(1)) ? PRODUCT.PRICE_CENTS.asc()
                        : order.equals(SORT.get(2)) ? PRODUCT.PRICE_CENTS.desc() : PRODUCT.ID.asc(), PRODUCT.ID.asc())
                .limit(PAGE_SIZE).offset(page * PAGE_SIZE)
                .fetch();
    }

    private Component shop(QueryParameters query, String term) {
        String category = query.getSingleParameter("category").filter(CATEGORIES::contains).orElse(CATEGORIES.getFirst());
        String order = query.getSingleParameter("sort").filter(SORT::contains).orElse(SORT.getFirst());
        var chips = box("categories");
        for (String item : CATEGORIES) {
            var chip = link(shopUrl(item, term, order), choice("category", item), "chip");
            if (category.equals(item)) chip.getElement().setAttribute("aria-current", "page");
            chips.add(chip);
        }
        var sort = new Select<String>();
        sort.setAriaLabel(text("shop.sort"));
        sort.setItems(SORT);
        sort.setItemLabelGenerator(item -> choice("sort", item));
        sort.setValue(order);
        sort.addValueChangeListener(e -> UI.getCurrent().navigate(shopUrl(category, term, e.getValue())));
        int page = query.getSingleParameter("page").filter(number -> number.matches("[0-9]{1,6}")).map(Integer::parseInt).orElse(0);
        int total = dsl.fetchCount(PRODUCT, matching(category, term));
        var products = findProducts(dsl, category, term, order, page);
        var shelf = box("section", box("shelf-title", new H2(term.isBlank() ? text("shop.title") : text("shop.results", term)),
                new Span(text("shop.items", total)), sort), chips, catalog(products, text("shop.no-match")));
        var pages = box("links");
        if (page > 0) pages.add(link(shopUrl(category, term, order) + "&page=" + (page - 1), "← " + text("shop.previous"), "back"));
        if ((page + 1) * PAGE_SIZE < total) pages.add(link(shopUrl(category, term, order) + "&page=" + (page + 1), text("shop.next") + " →", "back"));
        shelf.add(pages);
        if (page > 0 || !term.isBlank() || !category.equals(CATEGORIES.getFirst())) return shelf;
        var hero = box("hero", box("hero-copy", new H1(text("shop.hero")), new Paragraph(text("shop.hero-text")),
                link("shop?category=Packs", text("shop.hero-link"), "primary")));
        return box("home", hero, shelf, staffSignIn);
    }

    private static String shopUrl(String category, String term, String order) {
        return "shop?" + QueryParameters.simple(Map.of("category", category, "q", term, "sort", order)).getQueryString();
    }

    private Component catalog(List<ProductRecord> products, String empty) {
        if (products.isEmpty()) return box("empty", new Paragraph(empty), link("shop", text("shop.browse-all"), "primary"));
        var grid = box("products");
        for (var item : products) {
            var photoLink = link(productUrl(item.getId()), "", "product-photo");
            photoLink.getElement().setAttribute("aria-label", text("product.view", item.getName()));
            photoLink.add(photo(item.getPhoto()));
            grid.add(box("product-card", box("photo-container", photoLink, save(item)),
                    box("product-info", new Span(choice("category", item.getCategory())), link(productUrl(item.getId()), item.getName(), "product-name"),
                            box("product-meta", new Span(item.getColor()), new Strong(money(item.getPriceCents()))))));
        }
        return grid;
    }

    private Button save(ProductRecord item) {
        var button = new Button(HEART.create());
        button.addClassName("save-item");
        button.setAriaLabel(text("product.save", item.getName()));
        button.getElement().setAttribute("aria-pressed", String.valueOf(shopper.saved().contains(item.getId())));
        button.addClickListener(e -> {
            boolean saved = !shopper.saved().remove(item.getId());
            if (saved) shopper.saved().add(item.getId());
            button.getElement().setAttribute("aria-pressed", String.valueOf(saved));
            Notification.show(text(saved ? "saved.added" : "saved.removed"));
        });
        return button;
    }

    private Component detail(String id) {
        ProductRecord item = id.matches("[1-9][0-9]{0,8}") ? dsl.fetchOne(PRODUCT, OFFERED.and(PRODUCT.ID.eq(Integer.parseInt(id)))) : null;
        if (item == null) return box("empty", new H1(text("product.unavailable")), link("shop", text("shop.browse"), "primary"));
        var variants = db.variants.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                SKU.PRODUCT_ID, item.getId(), SKU.ID, 0, Integer.MAX_VALUE);
        var option = new Select<SkuRecord>();
        option.setLabel(text("product.option"));
        option.setItems(variants);
        option.setItemLabelGenerator(v -> v.getVariant() + (v.getStock() == 0 ? " · " + text("product.sold-out") : ""));
        option.setValue(variants.stream().filter(v -> v.getStock() > 0).findFirst().orElse(variants.getFirst()));
        var availability = new Span();
        availability.addClassName("availability");
        var add = new Button(text("product.add"), SHOPPING_CART.create(), e -> {
            try {
                checkoutService.changeQuantity(shopper.id(), option.getValue().getId(), 1);
                updateCount();
                Notification.show(text("product.added", item.getName()));
            } catch (CheckoutService.CartChanged ex) {
                Notification.show(ex.text());
            }
        });
        add.addClassName("primary");
        Runnable update = () -> {
            int stock = option.getValue().getStock();
            availability.setText(stock == 0 ? text("product.sold-out") : stock <= StockStore.LOW ? text("product.left", stock) : text("product.in-stock"));
            add.setEnabled(stock > 0);
        };
        option.addValueChangeListener(e -> update.run());
        update.run();
        return box("section", link("shop", "← " + text("product.back"), "back"),
                box("detail", photo(item.getPhoto()), box("detail-info", new Span(choice("category", item.getCategory())), new H1(item.getName()),
                        new Strong(money(item.getPriceCents())), new Paragraph(item.getDescription()), new Span(item.getColor()),
                        option, availability, box("detail-actions", add, save(item)))));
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
}
