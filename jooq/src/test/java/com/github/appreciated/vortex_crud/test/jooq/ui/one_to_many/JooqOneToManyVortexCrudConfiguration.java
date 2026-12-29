package com.github.appreciated.vortex_crud.test.jooq.ui.one_to_many;

import com.github.appreciated.vortex_crud.jooq.models.tables.records.OneToManyChildRecord;
import com.vaadin.flow.component.button.Button;
import com.github.appreciated.vortex_crud.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.JooqReferenceField;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_crud.jooq.models.tables.OneToManyChild.ONE_TO_MANY_CHILD;
import static com.github.appreciated.vortex_crud.jooq.models.tables.OneToManyParent.ONE_TO_MANY_PARENT;
import static com.vaadin.flow.component.icon.VaadinIcon.FACTORY;

@Service
public class JooqOneToManyVortexCrudConfiguration implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqOneToManyVortexCrudConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        JooqDataStore parentStore = new JooqDataStore(ONE_TO_MANY_PARENT.getRecordType(), dsl);
        var parentConfig = JooqDataStoreConfig.of(ONE_TO_MANY_PARENT)
                        .dataStoreInstance(parentStore)
                        .fields(Map.of(
                                ONE_TO_MANY_PARENT.ID, NumericIdField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                                ONE_TO_MANY_PARENT.NAME, TextField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build()
                        )).build();

        JooqDataStore childStore = new JooqDataStore(ONE_TO_MANY_CHILD.getRecordType(), dsl);
        var childConfig = JooqDataStoreConfig.of(ONE_TO_MANY_CHILD)
                        .dataStoreInstance(childStore)
                        .fields(Map.of(
                                ONE_TO_MANY_CHILD.ID, NumericIdField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                                ONE_TO_MANY_CHILD.NAME, TextField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                                ONE_TO_MANY_CHILD.PARENT_ID, JooqReferenceField.builder().dataStore(parentStore).field(ONE_TO_MANY_CHILD.PARENT_ID)
                                        .searchField(ONE_TO_MANY_PARENT.NAME).children(List.of(ONE_TO_MANY_PARENT.NAME)).build()
                        )).build();

        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> childForm = JooqFormRoute.builder()
                .titleField(ONE_TO_MANY_CHILD.NAME)
                .actions(List.of(SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                        .componentFactory(() -> new Button("Rename"))
                        .handler(context -> context.updateSelected(OneToManyChildRecord.class, child -> child.setName(child.getName() + " renamed")))
                        .build()))
                .fields(List.of(
                        JooqFormElement.of(ONE_TO_MANY_CHILD.NAME, "relations.labels.name").build()
                ))
                .build();

        List<InternalFormElement<TableField<?, ?>>> parentFields = List.of(
                        JooqFormElement.of(ONE_TO_MANY_PARENT.NAME, "relations.labels.name").build(),
                        JooqCollection.builder()
                                .field(ONE_TO_MANY_CHILD.NAME)
                                .label("relations.labels.children")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(childConfig)
                                .oneToMany(new JooqOneToMany(ONE_TO_MANY_CHILD.PARENT_ID))
                                .children(List.of(ONE_TO_MANY_CHILD.NAME, ONE_TO_MANY_CHILD.PARENT_ID))
                                .emptyMessage("relations.children.empty")
                                .form(childForm)
                                .build()
                );
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> parentForm = JooqFormRoute.builder().titleField(ONE_TO_MANY_PARENT.NAME).fields(parentFields).build();
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> readOnlyForm = JooqFormRoute.builder().titleField(ONE_TO_MANY_PARENT.NAME).fields(parentFields).readOnly(true).build();
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> undeletableForm = JooqFormRoute.builder().titleField(ONE_TO_MANY_PARENT.NAME).fields(parentFields).isDeleteButtonHidden(true).build();
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> readOnlyElementForm = JooqFormRoute.builder().titleField(ONE_TO_MANY_PARENT.NAME)
                .fields(List.of(JooqFormElement.of(ONE_TO_MANY_PARENT.NAME, "relations.labels.name").readOnly(true).build()))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("one-to-many-test", JooqListRoute.builder()
                .dataStoreConfig(parentConfig)
                .iconFactory(FACTORY::create)
                .title("relations.tests.one-to-many.title")
                .searchField(ONE_TO_MANY_PARENT.NAME)
                .columns(List.of(
                        JooqFormElement.of(ONE_TO_MANY_PARENT.NAME, "relations.labels.name").build()
                ))
                .form(parentForm)
                .build());
        routes.put("many-to-one-test", JooqListRoute.builder()
                .dataStoreConfig(childConfig)
                .iconFactory(FACTORY::create)
                .title("relations.labels.children")
                .searchField(ONE_TO_MANY_CHILD.NAME)
                .columns(List.of(
                        JooqFormElement.of(ONE_TO_MANY_CHILD.NAME, "relations.labels.name").build(),
                        JooqFormElement.of(ONE_TO_MANY_CHILD.PARENT_ID, "relations.labels.name").build()
                ))
                .form(childForm)
                .build());

        Map.of("read-only-test", readOnlyForm, "undeletable-test", undeletableForm, "read-only-element-test", readOnlyElementForm)
                .forEach((path, form) -> routes.put(path, JooqListRoute.builder()
                        .dataStoreConfig(parentConfig)
                        .iconFactory(FACTORY::create)
                        .title("relations.tests.one-to-many.title")
                        .searchField(ONE_TO_MANY_PARENT.NAME)
                        .columns(List.of(JooqFormElement.of(ONE_TO_MANY_PARENT.NAME, "relations.labels.name").build()))
                        .form(form)
                        .build()));

        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
