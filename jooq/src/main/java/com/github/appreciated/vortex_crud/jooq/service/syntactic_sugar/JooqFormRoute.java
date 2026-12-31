package com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.DynamicFieldsConfiguration;
import com.github.appreciated.vortex_crud.core.config.model.FormElement;
import com.github.appreciated.vortex_crud.core.config.model.FormLogic;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.FormSection;
import com.github.appreciated.vortex_crud.core.config.model.FormValidator;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.function.SerializableSupplier;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public class JooqFormRoute extends FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    public static FormRoute.FormRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return FormRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }

    /**
     * Starts a compile-time typed form builder for {@code table}. Every field, context field,
     * {@code editableWhen} predicate, and {@code formValidator} is constrained to {@code R}.
     */
    public static <R extends TableRecord<R>> TypedBuilder<R> forTable(TableImpl<R> table) {
        return new TypedBuilder<>(table);
    }

    public static class TypedBuilder<R extends TableRecord<R>> {
        private final TableImpl<R> table;
        private final FormRoute.FormRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> delegate =
                FormRoute.builder();
        private final List<InternalFormElement<TableField<?, ?>>> fields = new ArrayList<>();
        private final List<InternalFormElement<TableField<?, ?>>> contextFields = new ArrayList<>();
        private final List<FormValidator<TableRecord<?>, TableField<?, ?>>> formValidators = new ArrayList<>();

        private TypedBuilder(TableImpl<R> table) {
            this.table = Objects.requireNonNull(table, "table");
        }

        public TypedBuilder<R> defaultRoute(boolean defaultRoute) {
            delegate.defaultRoute(defaultRoute);
            return this;
        }

        public TypedBuilder<R> factory(VortexCrudRouteFactory<TableRecord<?>, TableField<?, ?>, TableImpl<?>> factory) {
            delegate.factory(factory);
            return this;
        }

        public TypedBuilder<R> dialogFactory(VortexCrudDialogFactory<TableRecord<?>, TableField<?, ?>, TableImpl<?>> dialogFactory) {
            delegate.dialogFactory(dialogFactory);
            return this;
        }

        public TypedBuilder<R> hiddenInMenu(boolean hiddenInMenu) {
            delegate.hiddenInMenu(hiddenInMenu);
            return this;
        }

        public TypedBuilder<R> isDeleteButtonHidden(boolean isDeleteButtonHidden) {
            delegate.isDeleteButtonHidden(isDeleteButtonHidden);
            return this;
        }

        public TypedBuilder<R> readOnly(boolean readOnly) {
            delegate.readOnly(readOnly);
            return this;
        }

        public TypedBuilder<R> itemFactory(VortexCrudItemFactory<TableField<?, ?>> itemFactory) {
            delegate.itemFactory(itemFactory);
            return this;
        }

        public TypedBuilder<R> titleField(TableField<R, ?> titleField) {
            delegate.titleField(titleField);
            return this;
        }

        public TypedBuilder<R> descriptionField(TableField<R, ?> descriptionField) {
            delegate.descriptionField(descriptionField);
            return this;
        }

        public TypedBuilder<R> imageField(TableField<R, ?> imageField) {
            delegate.imageField(imageField);
            return this;
        }

        public TypedBuilder<R> resourceProvider(VortexCrudResourceProvider resourceProvider) {
            delegate.resourceProvider(resourceProvider);
            return this;
        }

        public TypedBuilder<R> searchField(TableField<R, ?> searchField) {
            delegate.searchField(searchField);
            return this;
        }

        public TypedBuilder<R> field(TableField<R, ?> field, String label) {
            this.fields.add(JooqFormElement.of(field, label).build());
            return this;
        }

        public TypedBuilder<R> field(
                TableField<R, ?> field,
                String label,
                Consumer<FormElement.FormElementBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>, ?, ?>> customizer
        ) {
            var elementBuilder = JooqFormElement.of(field, label);
            customizer.accept(elementBuilder);
            this.fields.add(elementBuilder.build());
            return this;
        }

        public TypedBuilder<R> collection(Collection<TableRecord<?>, TableField<?, ?>, TableImpl<?>> collection) {
            this.fields.add(Objects.requireNonNull(collection, "collection"));
            return this;
        }

        public TypedBuilder<R> section(String title, Consumer<SectionBuilder<R>> customizer) {
            SectionBuilder<R> section = new SectionBuilder<>(title);
            customizer.accept(section);
            this.fields.add(section.build());
            return this;
        }

        public TypedBuilder<R> contextField(TableField<R, ?> field, String label) {
            this.contextFields.add(JooqFormElement.of(field, label).build());
            return this;
        }

        public TypedBuilder<R> contextField(
                TableField<R, ?> field,
                String label,
                Consumer<FormElement.FormElementBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>, ?, ?>> customizer
        ) {
            var elementBuilder = JooqFormElement.of(field, label);
            customizer.accept(elementBuilder);
            this.contextFields.add(elementBuilder.build());
            return this;
        }

        public TypedBuilder<R> contextCollection(Collection<TableRecord<?>, TableField<?, ?>, TableImpl<?>> collection) {
            this.contextFields.add(Objects.requireNonNull(collection, "collection"));
            return this;
        }

        public TypedBuilder<R> iconFactory(SerializableSupplier<Component> iconFactory) {
            delegate.iconFactory(iconFactory);
            return this;
        }

        public TypedBuilder<R> writeRoles(List<String> writeRoles) {
            delegate.writeRoles(writeRoles);
            return this;
        }

        public TypedBuilder<R> readOnlyRoles(List<String> readOnlyRoles) {
            delegate.readOnlyRoles(readOnlyRoles);
            return this;
        }

        public TypedBuilder<R> actions(List<RouteAction<TableField<?, ?>, TableRecord<?>>> actions) {
            delegate.actions(actions);
            return this;
        }

        public TypedBuilder<R> routes(Map<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> routes) {
            delegate.routes(routes);
            return this;
        }

        public TypedBuilder<R> formLogic(FormLogic<TableRecord<?>, TableField<?, ?>, TableImpl<?>> formLogic) {
            delegate.formLogic(formLogic);
            return this;
        }

        public TypedBuilder<R> dynamicFields(DynamicFieldsConfiguration<TableRecord<?>, TableField<?, ?>, TableImpl<?>> dynamicFields) {
            delegate.dynamicFields(dynamicFields);
            return this;
        }

        public TypedBuilder<R> editableWhen(SerializablePredicate<R> predicate) {
            Objects.requireNonNull(predicate, "predicate");
            Class<? extends R> recordType = table.getRecordType();
            delegate.editableWhen(record -> predicate.test(recordType.cast(record)));
            return this;
        }

        public TypedBuilder<R> helpText(String helpText) {
            delegate.helpText(helpText);
            return this;
        }

        public TypedBuilder<R> formValidator(FormValidator<R, TableField<?, ?>> validator) {
            Objects.requireNonNull(validator, "validator");
            Class<? extends R> recordType = table.getRecordType();
            this.formValidators.add((record, reflection) -> validator.validate(recordType.cast(record), reflection));
            return this;
        }

        public TypedJooqFormRoute<R> build() {
            delegate.fields(List.copyOf(fields));
            if (!contextFields.isEmpty()) {
                delegate.contextFields(List.copyOf(contextFields));
            }
            if (!formValidators.isEmpty()) {
                delegate.formValidators(List.copyOf(formValidators));
            }
            return new TypedJooqFormRoute<>(table, delegate.build());
        }
    }

    public static class SectionBuilder<R extends TableRecord<R>> {
        private final FormSection.FormSectionBuilder<TableField<?, ?>> delegate;
        private final List<InternalFormElement<TableField<?, ?>>> elements = new ArrayList<>();

        private SectionBuilder(String title) {
            this.delegate = FormSection.<TableField<?, ?>>builder().title(title);
        }

        public SectionBuilder<R> description(String description) {
            delegate.description(description);
            return this;
        }

        public SectionBuilder<R> collapsible(boolean collapsible) {
            delegate.collapsible(collapsible);
            return this;
        }

        public SectionBuilder<R> opened(boolean opened) {
            delegate.opened(opened);
            return this;
        }

        public SectionBuilder<R> field(TableField<R, ?> field, String label) {
            this.elements.add(JooqFormElement.of(field, label).build());
            return this;
        }

        public SectionBuilder<R> field(
                TableField<R, ?> field,
                String label,
                Consumer<FormElement.FormElementBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>, ?, ?>> customizer
        ) {
            var elementBuilder = JooqFormElement.of(field, label);
            customizer.accept(elementBuilder);
            this.elements.add(elementBuilder.build());
            return this;
        }

        private FormSection<TableField<?, ?>> build() {
            return delegate.elements(List.copyOf(elements)).build();
        }
    }
}
