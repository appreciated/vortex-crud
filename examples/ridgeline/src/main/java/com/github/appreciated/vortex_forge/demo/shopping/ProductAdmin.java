package com.github.appreciated.vortex_forge.demo.shopping;

import java.util.stream.IntStream;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.FieldValidator;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.IntegerNumberFieldFactory;
import com.github.appreciated.vortex_forge.demo.shopping.jooq.tables.records.ProductRecord;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.*;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.github.appreciated.vortex_forge.demo.shopping.ShopUi.*;
import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.PRODUCT;
import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.SKU;

/** Staff manage the products with their options and see what has to be reordered. */
final class ProductAdmin {
    private static final int PHOTOS = 9;

    private final DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> products;
    private final ShopTables tables;
    private final DSLContext dsl;

    ProductAdmin(ShopTables tables, DSLContext dsl) {
        this.tables = tables;
        this.dsl = dsl;
        products = JooqDataStoreConfig.of(PRODUCT)
                .dataStoreInstance(tables.products.dataStoreInstance())
                .fields(Map.of(
                        PRODUCT.NAME, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(100))).build(),
                        PRODUCT.CATEGORY, JooqSelectField.builder().required(true).values("category").build(),
                        PRODUCT.DESCRIPTION, JooqTextAreaField.builder().required(true).validators(List.of(FieldValidator.maxLength(1000))).build(),
                        PRODUCT.COLOR, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(50))).build(),
                        PRODUCT.PRICE_CENTS, JooqIntegerField.builder().required(true).validators(List.of(notNegative())).factory(editedWith(PriceField::new)).build(),
                        PRODUCT.PHOTO, JooqIntegerField.builder().required(true).factory(editedWith(ProductAdmin::photos)).build(),
                        PRODUCT.OFFERED, JooqSwitchField.builder().build()))
                .build();
    }

    RouteRenderer<?, ?, ?> productRoute() {
        return JooqGridRoute.builder()
                .title("route.products")
                .dataStoreConfig(products)
                .titleField(PRODUCT.NAME)
                .searchField(PRODUCT.NAME)
                .itemFactory((route, product, maxWidth, context) -> card((ProductRecord) product))
                .form(JooqFormRoute.builder()
                        .titleField(PRODUCT.NAME)
                        .dialogFactory(FormSlideFactory.docked())
                        .fields(List.of(
                                JooqFormElement.of(PRODUCT.NAME, "products.name").span(2).build(),
                                JooqFormElement.of(PRODUCT.DESCRIPTION, "products.description").span(2).build(),
                                JooqFormElement.of(PRODUCT.PHOTO, "products.photo").span(2).build(),
                                JooqCollection.builder()
                                        .span(2)
                                        .field(SKU.VARIANT)
                                        .label("products.options")
                                        .emptyMessage("products.no-options")
                                        .listFactory(new ListCollectionFactory<>())
                                        .dialogFactory(FormSlideFactory.docked())
                                        .dataStoreConfig(options(tables.variants.dataStoreInstance()))
                                        .oneToMany(new JooqOneToMany(SKU.PRODUCT_ID))
                                        .children(List.of(SKU.VARIANT, SKU.STOCK))
                                        .form(JooqFormRoute.builder()
                                                .titleField(SKU.VARIANT)
                                                .fields(List.of(
                                                        JooqFormElement.of(SKU.VARIANT, "products.option").build(),
                                                        JooqFormElement.of(SKU.STOCK, "products.stock").build()))
                                                .build())
                                        .build()))
                        .contextFields(List.of(
                                JooqFormElement.of(PRODUCT.OFFERED, "products.offered").build(),
                                JooqFormElement.of(PRODUCT.CATEGORY, "products.category").build(),
                                JooqFormElement.of(PRODUCT.PRICE_CENTS, "products.price").build(),
                                JooqFormElement.of(PRODUCT.COLOR, "products.color").build()))
                        .build())
                .build();
    }

    RouteRenderer<?, ?, ?> lowStockRoute() {
        var fields = List.of(
                JooqFormElement.of(SKU.PRODUCT_ID, "products.product").build(),
                JooqFormElement.of(SKU.VARIANT, "products.option").build(),
                JooqFormElement.of(SKU.STOCK, "products.stock").build());
        return JooqListRoute.builder()
                .title("route.low-stock")
                .dataStoreConfig(options(new StockStore(dsl, () -> SKU.STOCK.le(StockStore.LOW)
                        .and(SKU.PRODUCT_ID.in(dsl.select(PRODUCT.ID).from(PRODUCT).where(PRODUCT.OFFERED))))))
                .searchField(SKU.VARIANT)
                .createButtonHidden(true)
                .inlineEditable(true)
                .columns(List.copyOf(fields))
                .form(JooqFormRoute.builder().titleField(SKU.VARIANT).fields(List.copyOf(fields)).build())
                .build();
    }

    private DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> options(VortexDataStore<?, ?> store) {
        return JooqDataStoreConfig.of(SKU)
                .dataStoreInstance(store)
                .fields(Map.of(
                        SKU.PRODUCT_ID, JooqReferenceField.builder().required(true).dataStore(products.dataStoreInstance()).field(SKU.PRODUCT_ID)
                                .searchField(PRODUCT.NAME).children(List.of(PRODUCT.NAME)).build(),
                        SKU.VARIANT, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(50))).build(),
                        SKU.STOCK, JooqIntegerField.builder().required(true).validators(List.of(notNegative())).build()))
                .build();
    }

    private static FieldValidator<Integer> notNegative() {
        return new FieldValidator<>(value -> value == null || value >= 0, "products.errors.negative");
    }

    private static IntegerNumberFieldFactory<TableRecord<?>, TableField<?, ?>, TableImpl<?>> editedWith(Supplier<Component> component) {
        return new IntegerNumberFieldFactory<>() {
            @Override
            public Component createComponent(TableImpl<?> table, TableField<?, ?> field, Field<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config,
                                             VortexContext<TableRecord<?>, TableField<?, ?>, TableImpl<?>> context) {
                return component.get();
            }
        };
    }

    private static Component photos() {
        var choice = new RadioButtonGroup<Integer>();
        choice.addClassName("photo-choice");
        choice.setItems(IntStream.rangeClosed(1, PHOTOS).boxed().toList());
        choice.setRenderer(new ComponentRenderer<>(number -> {
            var photo = photo(number);
            photo.getElement().setAttribute("role", "img");
            photo.getElement().setAttribute("aria-label", text("products.photo-number", number));
            return photo;
        }));
        return choice;
    }

    private static Component card(ProductRecord product) {
        return box("product-card", photo(product.getPhoto()), box("product-info",
                new Span(choice("category", product.getCategory()) + (product.getOffered() ? "" : " · " + text("products.not-offered"))),
                new Strong(product.getName()),
                box("product-meta", new Span(product.getColor()), new Strong(money(product.getPriceCents())))));
    }
}
