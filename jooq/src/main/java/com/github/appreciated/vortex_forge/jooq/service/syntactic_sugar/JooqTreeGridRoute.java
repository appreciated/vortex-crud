package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.FormElement;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.TreeGridRoute;
import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class JooqTreeGridRoute extends TreeGridRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    public static TreeGridRoute.TreeGridRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return TreeGridRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }

    /**
     * Starts a compile-time typed builder for {@code table}. Datastore, form, parent field,
     * search field, and columns are all constrained to {@code R}.
     */
    public static <R extends TableRecord<R>> TypedBuilder<R> forTable(TableImpl<R> table) {
        return new TypedBuilder<>(table);
    }

    public static class TypedBuilder<R extends TableRecord<R>> {
        private final TableImpl<R> table;
        private final TreeGridRoute.TreeGridRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> delegate =
                TreeGridRoute.builder();
        private final List<InternalFormElement<TableField<?, ?>>> columns = new ArrayList<>();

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

        public TypedBuilder<R> parentField(TableField<R, ?> parentField) {
            delegate.parentField(parentField);
            return this;
        }

        public TypedBuilder<R> defaultRoute(boolean defaultRoute) {
            delegate.defaultRoute(defaultRoute);
            return this;
        }

        public TypedBuilder<R> factory(VortexRouteFactory<TableRecord<?>, TableField<?, ?>, TableImpl<?>> factory) {
            delegate.factory(factory);
            return this;
        }

        public TypedBuilder<R> dialogFactory(VortexDialogFactory<TableRecord<?>, TableField<?, ?>, TableImpl<?>> dialogFactory) {
            delegate.dialogFactory(dialogFactory);
            return this;
        }

        public TypedBuilder<R> hiddenInMenu(boolean hiddenInMenu) {
            delegate.hiddenInMenu(hiddenInMenu);
            return this;
        }

        public TypedBuilder<R> itemFactory(VortexItemFactory<TableField<?, ?>> itemFactory) {
            delegate.itemFactory(itemFactory);
            return this;
        }

        public TypedBuilder<R> resourceProvider(VortexResourceProvider resourceProvider) {
            delegate.resourceProvider(resourceProvider);
            return this;
        }

        public TypedBuilder<R> searchField(TableField<R, ?> searchField) {
            delegate.searchField(searchField);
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

        public TypedBuilder<R> parentRoute(String parentRouteName, TableField<R, ?> parentRouteField) {
            delegate.parentRouteName(parentRouteName);
            delegate.parentRouteField(parentRouteField);
            return this;
        }

        public TreeGridRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> build() {
            Objects.requireNonNull(table);
            delegate.columns(List.copyOf(columns));
            return delegate.build();
        }
    }
}
