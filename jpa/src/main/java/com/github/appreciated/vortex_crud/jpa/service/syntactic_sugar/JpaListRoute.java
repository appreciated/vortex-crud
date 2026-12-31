package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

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
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class JpaListRoute extends ListRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    public static ListRoute.ListRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return ListRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }

    /**
     * Starts a compile-time typed list route builder bound to entity type {@code T}.
     * Datastore and form must both match {@code T}.
     */
    public static <T> TypedBuilder<T> forEntity(Class<T> entityType) {
        return new TypedBuilder<>(entityType);
    }

    public static class TypedBuilder<T> {
        private final Class<T> entityType;
        private final ListRoute.ListRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> delegate =
                ListRoute.builder();
        private final List<InternalFormElement<String>> columns = new ArrayList<>();
        private final List<String> filterableColumns = new ArrayList<>();

        private TypedBuilder(Class<T> entityType) {
            this.entityType = Objects.requireNonNull(entityType, "entityType");
        }

        public TypedBuilder<T> dataStoreConfig(TypedJpaDataStoreConfig<T> dataStoreConfig) {
            delegate.dataStoreConfig(Objects.requireNonNull(dataStoreConfig, "dataStoreConfig").config());
            return this;
        }

        public TypedBuilder<T> title(String title) {
            delegate.title(title);
            return this;
        }

        public TypedBuilder<T> defaultRoute(boolean defaultRoute) {
            delegate.defaultRoute(defaultRoute);
            return this;
        }

        public TypedBuilder<T> factory(VortexCrudRouteFactory<JpaRepository<?, ?>, String, JpaRepository<?, ?>> factory) {
            delegate.factory(factory);
            return this;
        }

        public TypedBuilder<T> dialogFactory(VortexCrudDialogFactory<JpaRepository<?, ?>, String, JpaRepository<?, ?>> dialogFactory) {
            delegate.dialogFactory(dialogFactory);
            return this;
        }

        public TypedBuilder<T> hiddenInMenu(boolean hiddenInMenu) {
            delegate.hiddenInMenu(hiddenInMenu);
            return this;
        }

        public TypedBuilder<T> itemFactory(VortexCrudItemFactory<String> itemFactory) {
            delegate.itemFactory(itemFactory);
            return this;
        }

        public TypedBuilder<T> resourceProvider(VortexCrudResourceProvider resourceProvider) {
            delegate.resourceProvider(resourceProvider);
            return this;
        }

        public TypedBuilder<T> searchField(String searchField) {
            delegate.searchField(searchField);
            return this;
        }

        public TypedBuilder<T> filterableColumn(String field) {
            this.filterableColumns.add(Objects.requireNonNull(field, "field"));
            return this;
        }

        public TypedBuilder<T> filterableColumns(List<String> fields) {
            Objects.requireNonNull(fields, "fields").forEach(this::filterableColumn);
            return this;
        }

        public TypedBuilder<T> parentRoute(String parentRouteName, String parentRouteField) {
            delegate.parentRouteName(parentRouteName);
            delegate.parentRouteField(parentRouteField);
            return this;
        }

        public TypedBuilder<T> iconFactory(SerializableSupplier<Component> iconFactory) {
            delegate.iconFactory(iconFactory);
            return this;
        }

        public TypedBuilder<T> writeRoles(List<String> writeRoles) {
            delegate.writeRoles(writeRoles);
            return this;
        }

        public TypedBuilder<T> readOnlyRoles(List<String> readOnlyRoles) {
            delegate.readOnlyRoles(readOnlyRoles);
            return this;
        }

        public TypedBuilder<T> form(TypedJpaFormRoute<T> form) {
            delegate.form(Objects.requireNonNull(form, "form").route());
            return this;
        }

        public TypedBuilder<T> column(String field, String label) {
            this.columns.add(JpaFormElement.builder(field, label).build());
            return this;
        }

        public TypedBuilder<T> column(
                String field,
                String label,
                Consumer<FormElement.FormElementBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>, ?, ?>> customizer
        ) {
            var elementBuilder = JpaFormElement.builder(field, label);
            customizer.accept(elementBuilder);
            this.columns.add(elementBuilder.build());
            return this;
        }

        public TypedBuilder<T> actions(List<RouteAction<String, JpaRepository<?, ?>>> actions) {
            delegate.actions(actions);
            return this;
        }

        public TypedBuilder<T> filter(RouteFilter<String> filter) {
            delegate.filter(filter);
            return this;
        }

        public TypedBuilder<T> inlineEditable(boolean inlineEditable) {
            delegate.inlineEditable(inlineEditable);
            return this;
        }

        public TypedBuilder<T> exportEnabled(boolean exportEnabled) {
            delegate.exportEnabled(exportEnabled);
            return this;
        }

        public TypedBuilder<T> importEnabled(boolean importEnabled) {
            delegate.importEnabled(importEnabled);
            return this;
        }

        public TypedBuilder<T> filterBuilderEnabled(boolean filterBuilderEnabled) {
            delegate.filterBuilderEnabled(filterBuilderEnabled);
            return this;
        }

        public TypedBuilder<T> showCountBadge(boolean showCountBadge) {
            delegate.showCountBadge(showCountBadge);
            return this;
        }

        public TypedBuilder<T> countBadge(SerializableSupplier<Integer> countBadge) {
            delegate.countBadge(countBadge);
            return this;
        }

        public TypedBuilder<T> createButtonHidden(boolean createButtonHidden) {
            delegate.createButtonHidden(createButtonHidden);
            return this;
        }

        public ListRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> build() {
            Objects.requireNonNull(entityType);
            delegate.columns(List.copyOf(columns));
            ListRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> route = delegate.build();
            if (!filterableColumns.isEmpty()) {
                route.filterableColumns(List.copyOf(filterableColumns));
            }
            return route;
        }
    }
}
