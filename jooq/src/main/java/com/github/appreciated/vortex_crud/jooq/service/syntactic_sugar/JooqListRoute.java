package com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.FormElement;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class JooqListRoute extends ListRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    public static ListRoute.ListRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return ListRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }

    /**
     * Starts a compile-time typed list route builder for {@code table}. Datastore, form, search field,
     * columns, and filterable columns are all constrained to {@code R}.
     */
    public static <R extends TableRecord<R>> TypedBuilder<R> forTable(TableImpl<R> table) {
        return new TypedBuilder<>(table);
    }

    public static class TypedBuilder<R extends TableRecord<R>> {
        private final TableImpl<R> table;
        private final ListRoute.ListRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> delegate =
                ListRoute.builder();
        private final List<InternalFormElement<TableField<?, ?>>> columns = new ArrayList<>();
        private final List<TableField<?, ?>> filterableColumns = new ArrayList<>();

        private TypedBuilder(TableImpl<R> table) {
            this.table = Objects.requireNonNull(table, "table");
        }

        public TypedBuilder<R> dataStoreConfig(TypedJooqDataStoreConfig<R> dataStoreConfig) {
            delegate.dataStoreConfig(Objects.requireNonNull(dataStoreConfig, "dataStoreConfig").config());
            return this;
        }

        public TypedBuilder<R> title(String title) {
            delegate.title(title);
            return this;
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

        public TypedBuilder<R> itemFactory(VortexCrudItemFactory<TableField<?, ?>> itemFactory) {
            delegate.itemFactory(itemFactory);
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

        public TypedBuilder<R> filterableColumn(TableField<R, ?> field) {
            this.filterableColumns.add(Objects.requireNonNull(field, "field"));
            return this;
        }

        public TypedBuilder<R> filterableColumns(List<TableField<R, ?>> fields) {
            Objects.requireNonNull(fields, "fields").forEach(this::filterableColumn);
            return this;
        }

        public TypedBuilder<R> parentRoute(String parentRouteName, TableField<R, ?> parentRouteField) {
            delegate.parentRouteName(parentRouteName);
            delegate.parentRouteField(parentRouteField);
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

        public TypedBuilder<R> form(TypedJooqFormRoute<R> form) {
            delegate.form(Objects.requireNonNull(form, "form").route());
            return this;
        }

        public TypedBuilder<R> column(TableField<R, ?> field, String label) {
            this.columns.add(JooqFormElement.of(field, label).build());
            return this;
        }

        public TypedBuilder<R> column(
                TableField<R, ?> field,
                String label,
                Consumer<FormElement.FormElementBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>, ?, ?>> customizer
        ) {
            var elementBuilder = JooqFormElement.of(field, label);
            customizer.accept(elementBuilder);
            this.columns.add(elementBuilder.build());
            return this;
        }

        public TypedBuilder<R> actions(List<RouteAction<TableField<?, ?>, TableRecord<?>>> actions) {
            delegate.actions(actions);
            return this;
        }

        public TypedBuilder<R> filter(RouteFilter<TableField<?, ?>> filter) {
            delegate.filter(filter);
            return this;
        }

        public TypedBuilder<R> inlineEditable(boolean inlineEditable) {
            delegate.inlineEditable(inlineEditable);
            return this;
        }

        public TypedBuilder<R> exportEnabled(boolean exportEnabled) {
            delegate.exportEnabled(exportEnabled);
            return this;
        }

        public TypedBuilder<R> importEnabled(boolean importEnabled) {
            delegate.importEnabled(importEnabled);
            return this;
        }

        public TypedBuilder<R> filterBuilderEnabled(boolean filterBuilderEnabled) {
            delegate.filterBuilderEnabled(filterBuilderEnabled);
            return this;
        }

        public TypedBuilder<R> showCountBadge(boolean showCountBadge) {
            delegate.showCountBadge(showCountBadge);
            return this;
        }

        public TypedBuilder<R> countBadge(SerializableSupplier<Integer> countBadge) {
            delegate.countBadge(countBadge);
            return this;
        }

        public TypedBuilder<R> createButtonHidden(boolean createButtonHidden) {
            delegate.createButtonHidden(createButtonHidden);
            return this;
        }

        public ListRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> build() {
            Objects.requireNonNull(table);
            delegate.columns(List.copyOf(columns));
            ListRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> route = delegate.build();
            if (!filterableColumns.isEmpty()) {
                route.filterableColumns(List.copyOf(filterableColumns));
            }
            return route;
        }
    }
}


