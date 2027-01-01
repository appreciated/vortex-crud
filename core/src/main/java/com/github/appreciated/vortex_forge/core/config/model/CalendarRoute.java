package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.vaadin.stefan.fullcalendar.Entry;
import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.calendar.CalendarFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@Getter
@UsesI18nKeys({"calendar.previous", "calendar.next", "button.today.title", "calendar.month", "calendar.week", "calendar.day"})
public class CalendarRoute<ModelClass, FieldType, RepositoryType> implements RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @I18nKey
    @lombok.NonNull
    private String title;

    private boolean defaultRoute;

    private VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory;

    private VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory;

    private boolean hiddenInMenu;

    private VortexItemFactory<FieldType> itemFactory;

    @lombok.NonNull
    private FieldType titleField;

    /** Not visible by itself. An {@link #entryCustomizer} reads it with {@code entry.getExtendedProp("description")}. */
    private FieldType descriptionField;

    /** Adjust the generated entry without changing the underlying record. */
    @FunctionalInterface
    public interface EntryCustomizer<M, F> extends java.io.Serializable {
        void customize(Entry entry, M entity, ReflectionService<F> fields);
    }

    @lombok.Setter
    private EntryCustomizer<ModelClass, FieldType> entryCustomizer;

    @lombok.NonNull
    private FieldType startDateField;

    /** The last day for a {@code LocalDate}, otherwise the time at which the record ends. */
    private FieldType endDateField;

    /** Not needed for records that start on a {@code LocalDate}, they always take whole days. */
    private FieldType allDayField;

    private FieldType colorField;

    private FieldType imageField;

    private VortexResourceProvider resourceProvider;

    @UsesI18nKeys("search.caption")
    private FieldType searchField;

    private SerializableSupplier<Component> iconFactory;

    /** The calendar opens the month of this date. Asked for on each visit, by default today. */
    private SerializableSupplier<LocalDate> initialDate;

    private List<String> writeRoles;

    private List<String> readOnlyRoles;

    private FormRouteProvider<ModelClass, FieldType, RepositoryType> form;

    private List<RouteAction<FieldType, ModelClass>> actions;

    private List<RouteFilter<FieldType>> filters;

    /** Shown above the calendar. All are off at first, and a choice lasts until the user signs out. */
    private List<FilterToggle<FieldType>> filterToggles;

    @Builder
    public CalendarRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            boolean defaultRoute,
            VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexItemFactory<FieldType> itemFactory,
            @lombok.NonNull FieldType titleField,
            FieldType descriptionField,
            @lombok.NonNull FieldType startDateField,
            FieldType endDateField,
            FieldType allDayField,
            FieldType colorField,
            FieldType imageField,
            VortexResourceProvider resourceProvider,
            FieldType searchField,
            SerializableSupplier<Component> iconFactory,
            SerializableSupplier<LocalDate> initialDate,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            FormRoute<ModelClass, FieldType, RepositoryType> form,
            List<RouteAction<FieldType, ModelClass>> actions,
            @lombok.Singular List<RouteFilter<FieldType>> filters,
            @lombok.Singular List<FilterToggle<FieldType>> filterToggles
    ) {
        this.dataStoreConfig = dataStoreConfig;
        this.title = title;
        this.defaultRoute = defaultRoute;
        this.factory = factory != null ? factory : new CalendarFactory<>();
        this.dialogFactory = dialogFactory;
        this.hiddenInMenu = hiddenInMenu;
        this.itemFactory = itemFactory != null ? itemFactory : new CardFactory<>();
        this.titleField = titleField;
        this.descriptionField = descriptionField;
        this.startDateField = startDateField;
        this.endDateField = endDateField;
        this.allDayField = allDayField;
        this.colorField = colorField;
        this.imageField = imageField;
        this.resourceProvider = resourceProvider;
        this.searchField = searchField;
        this.iconFactory = iconFactory;
        this.initialDate = initialDate != null ? initialDate : LocalDate::now;
        this.writeRoles = writeRoles;
        this.readOnlyRoles = readOnlyRoles;
        this.actions = actions;
        this.filters = filters;
        this.filterToggles = filterToggles;

        // Inject parent's dataStoreConfig and title into child form
        this.form = form != null ? form.inheritRoles(this) : null;
        if (this.form != null) {
            this.form.dataStoreConfig(this.dataStoreConfig);
            this.form.title(this.title);
        }
    }
}
