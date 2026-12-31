package com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_crud.core.config.model.KanbanWorkflow;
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

import java.util.List;
import java.util.Objects;

public class JooqKanbanRoute extends KanbanRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    public static KanbanRoute.KanbanRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return KanbanRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }

    /**
     * Starts a compile-time typed Kanban route builder for {@code table}. Datastore, form, and all
     * card/column/ordering fields are constrained to {@code R}.
     */
    public static <R extends TableRecord<R>> TypedBuilder<R> forTable(TableImpl<R> table) {
        return new TypedBuilder<>(table);
    }

    public static class TypedBuilder<R extends TableRecord<R>> {
        private final TableImpl<R> table;
        private final KanbanRoute.KanbanRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> delegate =
                KanbanRoute.builder();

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

        public TypedBuilder<R> parentRoute(String parentRouteName, TableField<R, ?> parentRouteField) {
            delegate.parentRouteName(parentRouteName);
            delegate.parentRouteField(parentRouteField);
            return this;
        }

        public TypedBuilder<R> columnField(TableField<R, ?> columnField) {
            delegate.columnField(columnField);
            return this;
        }

        public TypedBuilder<R> rowIndexField(TableField<R, ?> rowIndexField) {
            delegate.rowIndexField(rowIndexField);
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

        public TypedBuilder<R> actions(List<RouteAction<TableField<?, ?>, TableRecord<?>>> actions) {
            delegate.actions(actions);
            return this;
        }

        public TypedBuilder<R> filter(RouteFilter<TableField<?, ?>> filter) {
            delegate.filter(filter);
            return this;
        }

        public TypedBuilder<R> workflow(KanbanWorkflow<TableRecord<?>, TableField<?, ?>, TableImpl<?>> workflow) {
            delegate.workflow(workflow);
            return this;
        }

        public KanbanRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> build() {
            Objects.requireNonNull(table);
            return delegate.build();
        }
    }
}

