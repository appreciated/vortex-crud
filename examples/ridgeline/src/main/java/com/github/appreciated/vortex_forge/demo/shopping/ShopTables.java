package com.github.appreciated.vortex_forge.demo.shopping;

import org.jooq.impl.DSL;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.demo.shopping.jooq.tables.records.*;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqWorkflowDataStore;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static com.github.appreciated.vortex_forge.demo.shopping.OrderStatus.*;
import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.*;

@Configuration(proxyBeanMethods = false)
class ShopTables {
    final DataStoreConfig<ProductRecord, TableField<ProductRecord, ?>, TableImpl<?>> products;
    final DataStoreConfig<SkuRecord, TableField<SkuRecord, ?>, TableImpl<?>> variants;
    final DataStoreConfig<CartLineRecord, TableField<CartLineRecord, ?>, TableImpl<?>> cart;
    final DataStoreConfig<PurchaseRecord, TableField<PurchaseRecord, ?>, TableImpl<?>> purchases;
    final DataStoreConfig<PurchaseLineRecord, TableField<PurchaseLineRecord, ?>, TableImpl<?>> lines;

    ShopTables(DSLContext dsl, VortexTransactions transactions, OrderMail mail) {
        products = JooqDataStoreConfig.builder(PRODUCT, dsl).fields(Map.of())
                .withHooks(DataStoreHooks.<ProductRecord>builder().beforeDelete(product -> requireNeverOrdered(dsl, product)).build())
                .build();
        variants = DataStoreConfig.<SkuRecord, TableField<SkuRecord, ?>, TableImpl<?>>builder()
                .factory(SKU)
                .dataStoreInstance(new StockStore(dsl, DSL::noCondition))
                .fields(Map.of())
                .build();
        cart = JooqDataStoreConfig.builder(CART_LINE, dsl).fields(Map.of()).build();
        lines = JooqDataStoreConfig.builder(PURCHASE_LINE, dsl).fields(Map.of()).build();
        purchases = DataStoreConfig.<PurchaseRecord, TableField<PurchaseRecord, ?>, TableImpl<?>>builder()
                .factory(PURCHASE)
                .dataStoreInstance(JooqWorkflowDataStore.of(new JooqDataStore<>(PurchaseRecord.class, dsl), PURCHASE.STATUS, orderWorkflow(transactions, mail), transactions))
                .fields(Map.of())
                .build();
    }

    /** Deleting a product also deletes its options and removes them from the carts, but orders keep theirs. */
    private static void requireNeverOrdered(DSLContext dsl, ProductRecord product) {
        if (dsl.fetchExists(DSL.selectOne().from(PURCHASE_LINE).join(SKU).on(SKU.ID.eq(PURCHASE_LINE.SKU_ID)).where(SKU.PRODUCT_ID.eq(product.getId())))) {
            throw HookValidationException.ofKey("products.errors.ordered");
        }
    }

    private StateWorkflow<OrderStatus, PurchaseRecord> orderWorkflow(VortexTransactions transactions, OrderMail mail) {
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
