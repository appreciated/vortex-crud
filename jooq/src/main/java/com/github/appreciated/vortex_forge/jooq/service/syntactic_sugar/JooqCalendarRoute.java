package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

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
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public class JooqCalendarRoute extends CalendarRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    public static CalendarRoute.CalendarRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return CalendarRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }

    /**
     * Starts a compile-time typed calendar route builder for {@code table}. Datastore, form, date/color/title
     * fields, and {@code entryCustomizer} are all constrained to {@code R}.
     */
    public static <R extends TableRecord<R>> TypedBuilder<R> forTable(TableImpl<R> table) {
        return new TypedBuilder<>(table);
    }

    public static class TypedBuilder<R extends TableRecord<R>> {
        private final TableImpl<R> table;
        private final CalendarRoute.CalendarRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> delegate =
                CalendarRoute.builder();
        private CalendarRoute.EntryCustomizer<TableRecord<?>, TableField<?, ?>> entryCustomizer;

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

        public TypedBuilder<R> titleField(TableField<R, ?> titleField) {
            delegate.titleField(titleField);
            return this;
        }

        public TypedBuilder<R> descriptionField(TableField<R, ?> descriptionField) {
            delegate.descriptionField(descriptionField);
            return this;
        }

        public TypedBuilder<R> startDateField(TableField<R, ?> startDateField) {
            delegate.startDateField(startDateField);
            return this;
        }

        public TypedBuilder<R> endDateField(TableField<R, ?> endDateField) {
            delegate.endDateField(endDateField);
            return this;
        }

        public TypedBuilder<R> allDayField(TableField<R, ?> allDayField) {
            delegate.allDayField(allDayField);
            return this;
        }

        public TypedBuilder<R> colorField(TableField<R, ?> colorField) {
            delegate.colorField(colorField);
            return this;
        }

        public TypedBuilder<R> imageField(TableField<R, ?> imageField) {
            delegate.imageField(imageField);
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

        public TypedBuilder<R> initialDate(SerializableSupplier<LocalDate> initialDate) {
            delegate.initialDate(initialDate);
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

        public TypedBuilder<R> filterToggle(FilterToggle<TableField<?, ?>> toggle) {
            delegate.filterToggle(toggle);
            return this;
        }

        public TypedBuilder<R> entryCustomizer(CalendarRoute.EntryCustomizer<R, TableField<?, ?>> customizer) {
            Objects.requireNonNull(customizer, "customizer");
            Class<? extends R> recordType = table.getRecordType();
            this.entryCustomizer = (entry, record, reflection) ->
                    customizer.customize(entry, recordType.cast(record), reflection);
            return this;
        }

        public CalendarRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> build() {
            CalendarRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> route = delegate.build();
            if (entryCustomizer != null) {
                route.entryCustomizer(entryCustomizer);
            }
            return route;
        }
    }
}

