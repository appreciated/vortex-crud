package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.*;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.*;

@Configuration(proxyBeanMethods = false)
class ShopTables {
    final DataStoreConfig<ProductRecord, TableField<ProductRecord, ?>, TableImpl<?>> products;
    final DataStoreConfig<SkuRecord, TableField<SkuRecord, ?>, TableImpl<?>> variants;
    final DataStoreConfig<CartLineRecord, TableField<CartLineRecord, ?>, TableImpl<?>> cart;
    final DataStoreConfig<PurchaseRecord, TableField<PurchaseRecord, ?>, TableImpl<?>> purchases;
    final DataStoreConfig<PurchaseLineRecord, TableField<PurchaseLineRecord, ?>, TableImpl<?>> lines;

    ShopTables(DSLContext dsl) {
        products = JooqDataStoreConfig.builder(PRODUCT, dsl).fields(Map.of()).build();
        variants = JooqDataStoreConfig.builder(SKU, dsl).fields(Map.of()).build();
        cart = JooqDataStoreConfig.builder(CART_LINE, dsl).fields(Map.of()).build();
        purchases = JooqDataStoreConfig.builder(PURCHASE, dsl).fields(Map.of()).build();
        lines = JooqDataStoreConfig.builder(PURCHASE_LINE, dsl).fields(Map.of()).build();
    }
}
