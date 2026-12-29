package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.*;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqWorkflowDataStore;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.shopping.OrderStatus.*;
import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.*;

@Configuration(proxyBeanMethods = false)
class ShopTables {
    final DataStoreConfig<ProductRecord, TableField<ProductRecord, ?>, TableImpl<?>> products;
    final DataStoreConfig<SkuRecord, TableField<SkuRecord, ?>, TableImpl<?>> variants;
    final DataStoreConfig<CartLineRecord, TableField<CartLineRecord, ?>, TableImpl<?>> cart;
    final DataStoreConfig<PurchaseRecord, TableField<PurchaseRecord, ?>, TableImpl<?>> purchases;
    final DataStoreConfig<PurchaseLineRecord, TableField<PurchaseLineRecord, ?>, TableImpl<?>> lines;

    ShopTables(DSLContext dsl, VortexCrudTransactions transactions, OrderMail mail) {
        products = JooqDataStoreConfig.builder(PRODUCT, dsl).fields(Map.of()).build();
        variants = JooqDataStoreConfig.builder(SKU, dsl).fields(Map.of()).build();
        cart = JooqDataStoreConfig.builder(CART_LINE, dsl).fields(Map.of()).build();
        lines = JooqDataStoreConfig.builder(PURCHASE_LINE, dsl).fields(Map.of()).build();
        purchases = DataStoreConfig.<PurchaseRecord, TableField<PurchaseRecord, ?>, TableImpl<?>>builder()
                .factory(PURCHASE)
                .dataStoreInstance(JooqWorkflowDataStore.of(new JooqDataStore<>(PurchaseRecord.class, dsl), PURCHASE.STATUS, orderWorkflow(transactions, mail), transactions))
                .fields(Map.of())
                .build();
    }

    private StateWorkflow<OrderStatus, PurchaseRecord> orderWorkflow(VortexCrudTransactions transactions, OrderMail mail) {
        return StateWorkflow.<OrderStatus, PurchaseRecord>builder()
                .transition(PLACED, READY, step -> step.action(transition ->
                        transactions.afterCommit(() -> mail.readyForPickup(transition.context()))))
                .transition(READY, PLACED)
                .transition(READY, PICKED_UP)
                .transitionsWhen((from, to) -> from.cancellable() && to == CANCELLED,
                        step -> step.action(transition -> returnToStock(transition.context()))
                                .action(transition -> transactions.afterCommit(() -> mail.cancelled(transition.context()))))
                .build();
    }

    private void returnToStock(PurchaseRecord order) {
        var inventory = variants.dataStoreInstance();
        for (var line : lines.dataStoreInstance().getRecordsFromTableWhereColumnEquals(
                PURCHASE_LINE.PURCHASE_ID, order.getId(), 0, Integer.MAX_VALUE)) {
            var sku = inventory.getRecordById(line.getSkuId());
            int stock = sku.getStock();
            sku.setStock(stock + line.getQuantity());
            if (!inventory.updateRecordByIdIfUnchanged(sku, SKU.STOCK, stock)) {
                throw HookValidationException.ofKey("workflow.changed");
            }
        }
    }
}
