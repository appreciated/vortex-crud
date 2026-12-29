package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.ui.components.StepperForm;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.CartChanged;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.CartItem;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.PickupLocation;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Review;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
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
        var reviewPickup = new Paragraph(pickup.getValue().label());
        var reviewStep = box("summary", new H2("Review your order"), reviewPickup,
                new Paragraph("Demo order for pickup. No payment is collected."), feedback);
        var locationStep = new StepperForm.Step("pickup", "Pickup", pickupStep);
        var windowStep = new StepperForm.Step("window", "Time window", box("summary", window), () ->
                window.isEmpty() ? StepperForm.Validation.invalid("Choose a pickup window.") : StepperForm.Validation.valid());
        var confirmation = new StepperForm.Step("review", "Review", reviewStep);
        var stepper = new StepperForm(List.of(locationStep, confirmation), "Back", "Continue", "Place demo order",
                StepperForm.Validation::valid, () -> submit(review, pickup.getValue(), window.getValue(), feedback));
        Runnable updatePickup = () -> reviewPickup.setText(pickup.getValue().description(window.getValue()));
        pickup.addValueChangeListener(event -> {
            stepper.setSteps(event.getValue().requiresWindow() ? List.of(locationStep, windowStep, confirmation)
                    : List.of(locationStep, confirmation));
            updatePickup.run();
        });
        window.addValueChangeListener(event -> updatePickup.run());
        return box("section", link("cart", "← Back to cart", "back"), new H1("Checkout"),
                box("split", box("paper", stepper), summary));
    }

    private void submit(Review review, PickupLocation pickup, String window, Span feedback) {
        try {
            int id = service.placeOrder(shopperId, review, pickup, window);
            UI.getCurrent().navigate("orders", QueryParameters.simple(Map.of("id", String.valueOf(id))));
        } catch (CartChanged ex) {
            feedback.setText(ex.getMessage());
        }
    }

    Component orders(String selected) {
        var panel = box("section", new H1("Your orders"));
        var orders = service.receipts(shopperId);
        if (orders.isEmpty()) {
            panel.add(box("empty", new Paragraph("No orders yet."), link("shop", "Browse gear", "primary")));
            return panel;
        }
        for (var receipt : orders) {
            var heading = String.valueOf(receipt.id()).equals(selected) ? "Order placed" : "Order #" + receipt.id();
            var list = box("paper receipt", new H2(heading),
                    new Span(receipt.placedAt() + " · " + receipt.pickup()));
            for (var item : receipt.items()) {
                list.add(box("summary-line",
                        new Span(item.quantity() + " × " + item.name() + " · " + item.option()),
                        new Strong(money(item.priceCents()))));
            }
            list.add(new Strong(money(receipt.totalCents())));
            panel.add(list);
        }
        return panel;
    }
}
