package com.github.appreciated.vortex_forge.demo.shopping;

import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.ui.components.StepperForm;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.CartChanged;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.CartItem;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.Contact;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.OrderDetails;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.Payment;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.PaymentDeclined;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.PickupLocation;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.Receipt;
import com.github.appreciated.vortex_forge.demo.shopping.CheckoutService.Review;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.QueryParameters;

import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_forge.demo.shopping.ShopUi.*;
import static io.github.dr0idbot.vlucide.LucideIcon.MINUS;
import static io.github.dr0idbot.vlucide.LucideIcon.PLUS;

final class CheckoutView {
    private final CheckoutService service;
    private final String shopperId;
    private final Runnable onCartChange;

    CheckoutView(CheckoutService service, String shopperId, Runnable onCartChange) {
        this.service = service;
        this.shopperId = shopperId;
        this.onCartChange = onCartChange;
    }

    Component cart() {
        var panel = box("section");
        fillCart(panel);
        return panel;
    }

    private void fillCart(Div panel) {
        var cart = service.cart(shopperId);
        panel.removeAll();
        panel.add(new H1(text("cart.title")));
        if (cart.isEmpty()) {
            panel.add(box("empty", new Paragraph(text("cart.empty")), link("shop", text("shop.browse"), "primary")));
            return;
        }
        var list = box("paper");
        for (var entry : cart) {
            var line = entry.item();
            var minus = new Button(MINUS.create(), e -> edit(panel, line.skuId(), -1));
            minus.setAriaLabel(text("cart.decrease", line.name()));
            var plus = new Button(PLUS.create(), e -> edit(panel, line.skuId(), 1));
            plus.setAriaLabel(text("cart.increase", line.name()));
            var remove = new Button(text("cart.remove"), e -> edit(panel, line.skuId(), -line.quantity()));
            var availability = line.quantity() > entry.stock() ? text("cart.reduce-quantity") : money(line.priceCents());
            list.add(box("line", photo(entry.photo()), box("line-main", link(productUrl(line.productId()),
                            line.name(), "product-name"), new Span(line.choice()), new Span(availability)),
                    box("quantity", minus, new Span(String.valueOf(line.quantity())), plus),
                    new Strong(money(line.subtotal())), remove));
        }
        int total = CheckoutService.totalOf(cart.stream().map(CartItem::item).toList());
        panel.add(box("split", list, box("paper summary", new H2(text("cart.summary")),
                new Strong(money(total)), link("checkout", text("cart.checkout"), "primary"))));
    }

    private void edit(Div panel, int skuId, int delta) {
        try {
            service.changeQuantity(shopperId, skuId, delta);
        } catch (CartChanged ex) {
            Notification.show(ex.text());
        }
        onCartChange.run();
        fillCart(panel);
    }

    Component checkout() {
        var review = service.review(shopperId);
        if (review.items().isEmpty()) return cart();
        var pickup = new Select<PickupLocation>();
        pickup.setLabel(text("checkout.pickup-location"));
        pickup.setItems(PickupLocation.values());
        pickup.setItemLabelGenerator(CheckoutView::pickupLabel);
        pickup.setValue(PickupLocation.RIVERFRONT);
        var summary = box("paper summary", new H2(text("checkout.summary")));
        review.items().forEach(line -> summary.add(box("summary-line",
                new Span(line.quantity() + " × " + line.name() + " · " + line.choice()),
                new Strong(money(line.subtotal())))));
        summary.add(new Strong(money(review.total())));
        var feedback = new Span();
        feedback.getElement().setAttribute("role", "status");
        var pickupStep = box("summary", pickup, new Paragraph(text("checkout.choose-store")));
        var window = new Select<String>();
        window.setLabel(text("checkout.pickup-window"));
        window.setItems(CheckoutService.PICKUP_WINDOWS);
        var name = new TextField(text("checkout.name"));
        var email = new EmailField(text("checkout.email"));
        var payment = new RadioButtonGroup<Payment>(text("checkout.payment-method"));
        payment.setItems(Payment.values());
        payment.setItemLabelGenerator(choice -> text(choice.key()));
        payment.setValue(Payment.TEST_CARD);
        var reviewPickup = new Paragraph(pickupLabel(pickup.getValue()));
        var reviewPayment = new Paragraph(text(payment.getValue().key()));
        var reviewStep = box("summary", new H2(text("checkout.review-title")), reviewPickup, reviewPayment,
                new Paragraph(text("checkout.review-note")), feedback);
        var locationStep = new StepperForm.Step("pickup", text("checkout.steps.pickup"), pickupStep);
        var windowStep = new StepperForm.Step("window", text("checkout.steps.window"), box("summary", window), () ->
                window.isEmpty() ? StepperForm.Validation.invalid(text("checkout.errors.window")) : StepperForm.Validation.valid());
        var contactStep = new StepperForm.Step("contact", text("checkout.steps.contact"), box("summary", name, email), () ->
                new Contact(name.getValue(), email.getValue()).valid() ? StepperForm.Validation.valid()
                        : StepperForm.Validation.invalid(text("checkout.errors.contact")));
        var paymentStep = new StepperForm.Step("payment", text("checkout.steps.payment"), box("summary", payment,
                new Paragraph(text("checkout.payment-note"))));
        var confirmation = new StepperForm.Step("review", text("checkout.steps.review"), reviewStep);
        var stepper = new StepperForm(List.of(locationStep, contactStep, paymentStep, confirmation), text("checkout.back"), text("checkout.continue"), text("checkout.place-order"),
                StepperForm.Validation::valid, () -> submit(review, new OrderDetails(pickup.getValue(), window.getValue(),
                        new Contact(name.getValue(), email.getValue()), payment.getValue(), UI.getCurrent().getLocale()), feedback));
        Runnable updatePickup = () -> reviewPickup.setText(window.getValue() == null || !pickup.getValue().requiresWindow()
                ? pickupLabel(pickup.getValue()) : pickupLabel(pickup.getValue()) + " · " + window.getValue());
        pickup.addValueChangeListener(event -> {
            stepper.setSteps(event.getValue().requiresWindow() ? List.of(locationStep, windowStep, contactStep, paymentStep, confirmation)
                    : List.of(locationStep, contactStep, paymentStep, confirmation));
            updatePickup.run();
        });
        window.addValueChangeListener(event -> updatePickup.run());
        payment.addValueChangeListener(event -> reviewPayment.setText(text(event.getValue().key())));
        return box("section", link("cart", "← " + text("checkout.back-to-cart"), "back"), new H1(text("route.checkout")),
                box("split", box("paper", stepper), summary));
    }

    private static String pickupLabel(PickupLocation location) {
        return text("checkout.pickup." + location.name().toLowerCase(java.util.Locale.ROOT));
    }

    private void submit(Review review, OrderDetails details, Span feedback) {
        try {
            int id = service.placeOrder(shopperId, review, details);
            UI.getCurrent().navigate("orders", QueryParameters.simple(Map.of("id", String.valueOf(id))));
        } catch (CartChanged | PaymentDeclined ex) {
            feedback.setText(ex.text());
        }
    }

    Component orders(String selected) {
        var panel = box("section");
        fillOrders(panel, selected);
        return panel;
    }

    private void fillOrders(Div panel, String selected) {
        panel.removeAll();
        panel.add(new H1(text("orders.title")));
        var orders = service.receipts(shopperId);
        if (orders.isEmpty()) {
            panel.add(box("empty", new Paragraph(text("orders.empty")), link("shop", text("shop.browse"), "primary")));
            return;
        }
        for (var receipt : orders) {
            boolean justPlaced = String.valueOf(receipt.id()).equals(selected);
            var list = receipt(receipt, justPlaced ? text("orders.placed") : text("orders.number", String.valueOf(receipt.id())) + " · " + status(panel, receipt.status()));
            if (receipt.status().cancellable()) {
                list.add(new Button(text("orders.cancel"), e -> cancel(panel, () -> service.cancelOrder(shopperId, receipt.id()), () -> fillOrders(panel, ""))));
            }
            panel.add(list);
        }
    }

    /** Works in any browser, because the link in the confirmation email contains the token. */
    Component order(String token) {
        var panel = box("section");
        fillOrder(panel, token);
        return panel;
    }

    private void fillOrder(Div panel, String token) {
        panel.removeAll();
        var order = service.orderOf(token).map(service::receipt).orElse(null);
        if (order == null) {
            panel.add(new H1(text("route.order")), box("empty", new Paragraph(text("orders.unknown-link")), link("shop", text("shop.browse"), "primary")));
            return;
        }
        var list = receipt(order, status(panel, order.status()));
        if (order.status().cancellable()) {
            list.add(new Button(text("orders.cancel"), e -> cancel(panel, () -> service.cancelOrderOf(token), () -> fillOrder(panel, token))));
        }
        panel.add(new H1(text("orders.number", String.valueOf(order.id()))), list);
    }

    static String status(Component view, OrderStatus status) {
        return view.getTranslation("selects.order-status." + status.name().toLowerCase());
    }

    static Div receipt(Receipt receipt, String heading) {
        var list = box("paper receipt", new H2(heading),
                new Span(receipt.placedAt() + " · " + receipt.pickup()),
                new Span(receipt.contact().name() + " · " + receipt.contact().email() + " · " + text(receipt.payment().key())));
        for (var item : receipt.items()) {
            list.add(box("summary-line",
                    new Span(item.quantity() + " × " + item.name() + " · " + item.option()),
                    new Strong(money(item.priceCents()))));
        }
        list.add(new Strong(money(receipt.totalCents())));
        return list;
    }

    private static void cancel(Div panel, Runnable cancellation, Runnable refresh) {
        try {
            cancellation.run();
        } catch (HookValidationException ex) {
            Notification.show(ex.getMessage(panel));
        }
        refresh.run();
    }
}
