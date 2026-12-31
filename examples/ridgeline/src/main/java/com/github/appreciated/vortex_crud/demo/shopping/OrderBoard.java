package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.config.model.CustomViewFactoryRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.demo.shopping.CheckoutService.Payment;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.PurchaseRecord;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqKanbanRoute;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.JooqSelectField;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.shopping.ShopUi.*;
import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.PURCHASE;

/** Staff drag an order from placed to picked up. The checkout creates the orders, so nobody can add or edit one here. */
final class OrderBoard {
    private OrderBoard() {}

    static RouteRenderer<?, ?, ?> route(ShopTables tables, CheckoutService orders) {
        var config = JooqDataStoreConfig.of(PURCHASE)
                .dataStoreInstance(tables.purchases.dataStoreInstance())
                .fields(Map.of(PURCHASE.STATUS, JooqSelectField.builder().values("order-status").build()))
                .build();
        return JooqKanbanRoute.builder()
                .title("route.staff")
                .dataStoreConfig(config)
                .columnField(PURCHASE.STATUS)
                .titleField(PURCHASE.CUSTOMER_NAME)
                .searchField(PURCHASE.CUSTOMER_NAME)
                .itemFactory((route, order, maxWidth, context) -> card((PurchaseRecord) order))
                .form(CustomViewFactoryRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(config)
                        .title("route.staff")
                        .viewFactory(order -> detail(orders.receipt((PurchaseRecord) order)))
                        .build())
                .build();
    }

    private static Component card(PurchaseRecord order) {
        boolean unpaid = Payment.valueOf(order.getPayment()) == Payment.AT_PICKUP;
        return box("paper order-card", new Strong("#" + order.getId() + " · " + order.getCustomerName()),
                new Span(order.getPlacedAt() + " · " + order.getPickup()),
                new Span(text(unpaid ? "staff.to-pay" : "staff.paid", money(order.getTotalCents()))));
    }

    private static Component detail(CheckoutService.Receipt receipt) {
        var heading = new H1(text("orders.number", String.valueOf(receipt.id())));
        return box("shop-content section", link("staff", "← " + text("staff.back"), "back"), heading,
                CheckoutView.receipt(receipt, CheckoutView.status(heading, receipt.status())));
    }
}
