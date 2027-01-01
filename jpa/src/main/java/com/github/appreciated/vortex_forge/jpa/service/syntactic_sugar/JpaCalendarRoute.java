package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_forge.core.config.model.FilterToggle;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public class JpaCalendarRoute extends CalendarRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    public static CalendarRoute.CalendarRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return CalendarRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }

    public static <T> TypedBuilder<T> forEntity(Class<T> entityType) {
        return new TypedBuilder<>(entityType);
    }

    public static class TypedBuilder<T> {
        private final Class<T> entityType;
        private final CalendarRoute.CalendarRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> delegate =
                CalendarRoute.builder();
        private CalendarRoute.EntryCustomizer<JpaRepository<?, ?>, String> entryCustomizer;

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

        public TypedBuilder<T> factory(VortexRouteFactory<JpaRepository<?, ?>, String, JpaRepository<?, ?>> factory) {
            delegate.factory(factory);
            return this;
        }

        public TypedBuilder<T> dialogFactory(VortexDialogFactory<JpaRepository<?, ?>, String, JpaRepository<?, ?>> dialogFactory) {
            delegate.dialogFactory(dialogFactory);
            return this;
        }

        public TypedBuilder<T> hiddenInMenu(boolean hiddenInMenu) {
            delegate.hiddenInMenu(hiddenInMenu);
            return this;
        }

        public TypedBuilder<T> itemFactory(VortexItemFactory<String> itemFactory) {
            delegate.itemFactory(itemFactory);
            return this;
        }

        public TypedBuilder<T> titleField(String titleField) {
            delegate.titleField(titleField);
            return this;
        }

        public TypedBuilder<T> descriptionField(String descriptionField) {
            delegate.descriptionField(descriptionField);
            return this;
        }

        public TypedBuilder<T> startDateField(String startDateField) {
            delegate.startDateField(startDateField);
            return this;
        }

        public TypedBuilder<T> endDateField(String endDateField) {
            delegate.endDateField(endDateField);
            return this;
        }

        public TypedBuilder<T> allDayField(String allDayField) {
            delegate.allDayField(allDayField);
            return this;
        }

        public TypedBuilder<T> colorField(String colorField) {
            delegate.colorField(colorField);
            return this;
        }

        public TypedBuilder<T> imageField(String imageField) {
            delegate.imageField(imageField);
            return this;
        }

        public TypedBuilder<T> resourceProvider(VortexResourceProvider resourceProvider) {
            delegate.resourceProvider(resourceProvider);
            return this;
        }

        public TypedBuilder<T> searchField(String searchField) {
            delegate.searchField(searchField);
            return this;
        }

        public TypedBuilder<T> iconFactory(SerializableSupplier<Component> iconFactory) {
            delegate.iconFactory(iconFactory);
            return this;
        }

        public TypedBuilder<T> initialDate(SerializableSupplier<LocalDate> initialDate) {
            delegate.initialDate(initialDate);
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

        public TypedBuilder<T> actions(List<RouteAction<String, JpaRepository<?, ?>>> actions) {
            delegate.actions(actions);
            return this;
        }

        public TypedBuilder<T> filter(RouteFilter<String> filter) {
            delegate.filter(filter);
            return this;
        }

        public TypedBuilder<T> filterToggle(FilterToggle<String> toggle) {
            delegate.filterToggle(toggle);
            return this;
        }

        @SuppressWarnings("unchecked")
        public TypedBuilder<T> entryCustomizer(CalendarRoute.EntryCustomizer<T, String> customizer) {
            Objects.requireNonNull(customizer, "customizer");
            Class<T> type = this.entityType;
            CalendarRoute.EntryCustomizer<?, String> adapted =
                    (entry, entity, reflection) -> customizer.customize(entry, type.cast(entity), reflection);
            this.entryCustomizer = (CalendarRoute.EntryCustomizer<JpaRepository<?, ?>, String>) adapted;
            return this;
        }

        public CalendarRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> build() {
            CalendarRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> route = delegate.build();
            if (entryCustomizer != null) {
                route.entryCustomizer(entryCustomizer);
            }
            return route;
        }
    }
}

