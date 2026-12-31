package com.github.appreciated.vortex_forge.demo.shopping;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.demo.shopping.jooq.tables.records.SkuRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import org.jooq.Condition;
import org.jooq.DSLContext;

import java.util.function.Supplier;

import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.PURCHASE_LINE;
import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.SKU;

/** Orders change the stock while staff edit it, so a new stock is only stored if nobody changed the one it is based on. */
final class StockStore extends JooqDataStore<SkuRecord> {
    static final int LOW = 3;

    StockStore(DSLContext dsl, Supplier<Condition> visibleRecords) {
        super(SkuRecord.class, dsl, DataStoreHooks.<SkuRecord>builder()
                .beforeCreate(sku -> requireUniqueVariant(dsl, sku))
                .beforeUpdate(sku -> requireUniqueVariant(dsl, sku))
                .beforeDelete(sku -> {
                    if (dsl.fetchExists(PURCHASE_LINE, PURCHASE_LINE.SKU_ID.eq(sku.getId()))) {
                        throw HookValidationException.ofKey("products.errors.option-ordered");
                    }
                })
                .build(), visibleRecords);
    }

    @Override
    public void updateRecordById(SkuRecord sku) {
        if (!sku.changed(SKU.STOCK)) {
            super.updateRecordById(sku);
        } else if (!updateRecordByIdIfUnchanged(sku, SKU.STOCK, sku.original(SKU.STOCK))) {
            throw HookValidationException.forFieldKey(SKU.STOCK, "products.errors.stock-changed");
        }
    }

    private static void requireUniqueVariant(DSLContext dsl, SkuRecord sku) {
        var sameName = SKU.PRODUCT_ID.eq(sku.getProductId()).and(SKU.VARIANT.eq(sku.getVariant()));
        if (dsl.fetchExists(SKU, sku.getId() == null ? sameName : sameName.and(SKU.ID.ne(sku.getId())))) {
            throw HookValidationException.forFieldKey(SKU.VARIANT, "products.errors.duplicate-option");
        }
    }
}
