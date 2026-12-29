package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.ui.components.StepperForm;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.CartChanged;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.CartItem;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Contact;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.OrderDetails;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Payment;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.PaymentDeclined;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.PickupLocation;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Receipt;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Review;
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

import static com.github.appreciated.vortex_crud.demo.shopping.ShopUi.*;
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
        panel.add(new H1("Your cart"));
        if (cart.isEmpty()) {
            panel.add(box("empty", new Paragraph("Your cart is empty."), link("shop", "Browse gear", "primary")));
            return;
        }
        var list = box("paper");
        for (var entry : cart) {
            var line = entry.item();
            var minus = new Button(MINUS.create(), e -> edit(panel, line.skuId(), -1));
            minus.setAriaLabel("Decrease quantity of " + line.name());
            var plus = new Button(PLUS.create(), e -> edit(panel, line.skuId(), 1));
            plus.setAriaLabel("Increase quantity of " + line.name());
            var remove = new Button("Remove", e -> edit(panel, line.skuId(), -line.quantity()));
            var availability = line.quantity() > entry.stock() ? "Stock changed. Reduce quantity." : money(line.priceCents());
            list.add(box("line", photo(entry.photo()), box("line-main", link(productUrl(line.productId()),
                            line.name(), "product-name"), new Span(line.choice()), new Span(availability)),
                    box("quantity", minus, new Span(String.valueOf(line.quantity())), plus),
                    new Strong(money(line.subtotal())), remove));
        }
        int total = CheckoutService.totalOf(cart.stream().map(CartItem::item).toList());
        panel.add(box("split", list, box("paper summary", new H2("Summary"),
                new Strong(money(total)), link("checkout", "Checkout", "primary"))));
    }

    private void edit(Div panel, int skuId, int delta) {
        try {
            service.changeQuantity(shopperId, skuId, delta);
        } catch (CartChanged ex) {
            Notification.show(ex.getMessage());
        }
        onCartChange.run();
        fillCart(panel);
    }

    Component checkout() {
        var review = service.review(shopperId);
        if (review.items().isEmpty()) return cart();
        var pickup = new Select<PickupLocation>();
        pickup.setLabel("Pickup location");
        pickup.setItems(PickupLocation.values());
        pickup.setItemLabelGenerator(PickupLocation::label);
        pickup.setValue(PickupLocation.RIVERFRONT);
        var summary = box("paper summary", new H2("Order summary"));
        review.items().forEach(line -> summary.add(box("summary-line",
                new Span(line.quantity() + " × " + line.name() + " · " + line.choice()),
                new Strong(money(line.subtotal())))));
        summary.add(new Strong(money(review.total())));
        var feedback = new Span();
        feedback.getElement().setAttribute("role", "status");
        var pickupStep = box("summary", pickup, new Paragraph("Choose a store for local pickup."));
        var window = new Select<String>();
        window.setLabel("Pickup window");
        window.setItems(CheckoutService.PICKUP_WINDOWS);
        var name = new TextField("Name");
        var email = new EmailField("Email");
        var payment = new RadioButtonGroup<Payment>("Payment method");
        payment.setItems(Payment.values());
        payment.setItemLabelGenerator(Payment::label);
        payment.setValue(Payment.TEST_CARD);
        var reviewPickup = new Paragraph(pickup.getValue().label());
        var reviewPayment = new Paragraph(payment.getValue().label());
        var reviewStep = box("summary", new H2("Review your order"), reviewPickup, reviewPayment,
                new Paragraph("Demo order for pickup. The payment is simulated."), feedback);
        var locationStep = new StepperForm.Step("pickup", "Pickup", pickupStep);
        var windowStep = new StepperForm.Step("window", "Time window", box("summary", window), () ->
                window.isEmpty() ? StepperForm.Validation.invalid("Choose a pickup window.") : StepperForm.Validation.valid());
        var contactStep = new StepperForm.Step("contact", "Contact", box("summary", name, email), () ->
                new Contact(name.getValue(), email.getValue()).valid() ? StepperForm.Validation.valid()
                        : StepperForm.Validation.invalid("Enter a name and a valid email address."));
        var paymentStep = new StepperForm.Step("payment", "Payment", box("summary", payment,
                new Paragraph("Payments are simulated. The demo never asks for card details.")));
        var confirmation = new StepperForm.Step("review", "Review", reviewStep);
        var stepper = new StepperForm(List.of(locationStep, contactStep, paymentStep, confirmation), "Back", "Continue", "Place demo order",
                StepperForm.Validation::valid, () -> submit(review, new OrderDetails(pickup.getValue(), window.getValue(),
                        new Contact(name.getValue(), email.getValue()), payment.getValue()), feedback));
        Runnable updatePickup = () -> reviewPickup.setText(pickup.getValue().description(window.getValue()));
        pickup.addValueChangeListener(event -> {
            stepper.setSteps(event.getValue().requiresWindow() ? List.of(locationStep, windowStep, contactStep, paymentStep, confirmation)
                    : List.of(locationStep, contactStep, paymentStep, confirmation));
            updatePickup.run();
        });
        window.addValueChangeListener(event -> updatePickup.run());
        payment.addValueChangeListener(event -> reviewPayment.setText(event.getValue().label()));
        return box("section", link("cart", "← Back to cart", "back"), new H1("Checkout"),
                box("split", box("paper", stepper), summary));
    }

    private void submit(Review review, OrderDetails details, Span feedback) {
        try {
            int id = service.placeOrder(shopperId, review, details);
            UI.getCurrent().navigate("orders", QueryParameters.simple(Map.of("id", String.valueOf(id))));
        } catch (CartChanged | PaymentDeclined ex) {
            feedback.setText(ex.getMessage());
        }
    }

    Component orders(String selected) {
        var panel = box("section");
        fillOrders(panel, selected);
        return panel;
    }

    private void fillOrders(Div panel, String selected) {
        panel.removeAll();
        panel.add(new H1("Your orders"));
        var orders = service.receipts(shopperId);
        if (orders.isEmpty()) {
            panel.add(box("empty", new Paragraph("No orders yet."), link("shop", "Browse gear", "primary")));
            return;
        }
        for (var receipt : orders) {
            boolean justPlaced = String.valueOf(receipt.id()).equals(selected);
            var list = receipt(receipt, justPlaced ? "Order placed" : "Order #" + receipt.id() + " · " + status(panel, receipt.status()));
            if (receipt.status().cancellable()) {
                list.add(new Button("Cancel order", e -> cancel(panel, () -> service.cancelOrder(shopperId, receipt.id()), () -> fillOrders(panel, ""))));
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
            panel.add(new H1("Your order"), box("empty", new Paragraph("This link doesn't belong to an order."), link("shop", "Browse gear", "primary")));
            return;
        }
        var list = receipt(order, status(panel, order.status()));
        if (order.status().cancellable()) {
            list.add(new Button("Cancel order", e -> cancel(panel, () -> service.cancelOrderOf(token), () -> fillOrder(panel, token))));
        }
        panel.add(new H1("Order #" + order.id()), list);
    }

    static String status(Component view, OrderStatus status) {
        return view.getTranslation("selects.order-status." + status.name().toLowerCase());
    }

    static Div receipt(Receipt receipt, String heading) {
        var list = box("paper receipt", new H2(heading),
                new Span(receipt.placedAt() + " · " + receipt.pickup()),
                new Span(receipt.contact().name() + " · " + receipt.contact().email() + " · " + receipt.payment().label()));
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
