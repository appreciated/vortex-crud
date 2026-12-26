package com.github.appreciated.vortex_crud.core.ui.factories.route.calendar.component;

import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_crud.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.provider.Query;
import jakarta.annotation.Nullable;
import org.vaadin.stefan.fullcalendar.Entry;
import org.vaadin.stefan.fullcalendar.FullCalendar;
import org.vaadin.stefan.fullcalendar.FullCalendarBuilder;
import org.vaadin.stefan.fullcalendar.dataprovider.InMemoryEntryProvider;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

public class CalendarView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private final CalendarRoute<ModelClass, FieldType, RepositoryType> calendarRoute;
    private final RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer;
    private final VortexCrudDataStore<FieldType, Object> dataStore;
    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final VortexCrudPathToRouteResolver routeResolver;

    private final ConfigurableFilterDataProvider<Object, Void, String> dataProvider;
    private final Map<String, Object> entryToEntityMap = new HashMap<>();
    private final InMemoryEntryProvider<Entry> inMemoryData;

    public CalendarView(RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                        VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                        VortexCrudPathToRouteResolver routeResolver,
                        @Nullable DetailRouteSetting detailRouteSetting
    ) {
        this.routeRenderer = routeRenderer;
        this.context = context;
        this.dataStore = (VortexCrudDataStore<FieldType, Object>) routeRenderer.dataStoreInstance();
        this.reflectionService = context.reflectionService();
        this.dataStoreUtil = context.dataStoreUtil();
        this.routeResolver = routeResolver;
        this.calendarRoute = (CalendarRoute<ModelClass, FieldType, RepositoryType>) routeRenderer;

        dataProvider = new GenericFilterableDataProvider<>(this.dataStore, calendarRoute.searchField(), routeRenderer.filters()).withConfigurableFilter();

        // Create the FullCalendar instance
        FullCalendar calendar = FullCalendarBuilder.create().build();
        calendar.setLocale(getLocale());
        calendar.setSizeFull();
        calendar.setMinHeight("540px");
        calendar.getStyle()
                .set("background", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-15pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("padding", "12px");
        inMemoryData = new InMemoryEntryProvider<>();
        calendar.setEntryProvider(inMemoryData);

        // Navigation toolbar for FullCalendar
        com.vaadin.flow.component.button.Button prevBtn = new com.vaadin.flow.component.button.Button(
                com.vaadin.flow.component.icon.VaadinIcon.ANGLE_LEFT.create(), e -> calendar.previous());
        com.vaadin.flow.component.button.Button todayBtn = new com.vaadin.flow.component.button.Button(
                "Today", e -> calendar.today());
        com.vaadin.flow.component.button.Button nextBtn = new com.vaadin.flow.component.button.Button(
                com.vaadin.flow.component.icon.VaadinIcon.ANGLE_RIGHT.create(), e -> calendar.next());
        com.vaadin.flow.component.button.Button monthBtn = new com.vaadin.flow.component.button.Button(
                "Month", e -> calendar.changeView(org.vaadin.stefan.fullcalendar.CalendarViewImpl.DAY_GRID_MONTH));
        com.vaadin.flow.component.button.Button weekBtn = new com.vaadin.flow.component.button.Button(
                "Week", e -> calendar.changeView(org.vaadin.stefan.fullcalendar.CalendarViewImpl.TIME_GRID_WEEK));
        com.vaadin.flow.component.button.Button dayBtn = new com.vaadin.flow.component.button.Button(
                "Day", e -> calendar.changeView(org.vaadin.stefan.fullcalendar.CalendarViewImpl.TIME_GRID_DAY));
        for (var b : java.util.List.of(prevBtn, todayBtn, nextBtn, monthBtn, weekBtn, dayBtn)) {
            b.addThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_SMALL);
        }
        com.vaadin.flow.component.orderedlayout.HorizontalLayout calendarToolbar =
                new com.vaadin.flow.component.orderedlayout.HorizontalLayout(prevBtn, todayBtn, nextBtn, monthBtn, weekBtn, dayBtn);
        calendarToolbar.setAlignItems(Alignment.CENTER);
        calendarToolbar.setSpacing(true);

        // Add click listeners
        calendar.addEntryClickedListener(event -> {
            Entry entry = event.getEntry();
            Object entity = entryToEntityMap.get(entry.getId());
            if (entity != null) {
                openDialog(entity);
            }
        });

        calendar.addTimeslotClickedListener(event -> {
            // When clicking on an empty timeslot, create a new entry
            onAdd(event.getDate().atStartOfDay());
        });

        // Load entries and jump to the first entry's date if present
        refreshCalendar();
        inMemoryData.getEntries().stream()
                .map(Entry::getStart)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .ifPresent(first -> calendar.gotoDate(first.toLocalDate()));

        RouteHeader routeHeader = new RouteHeader(routeRenderer);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(false,
                false,
                null,
                event -> onAdd(null),
                null,
                null,
                routeHeader);

        SearchField search = new SearchField(event -> applyFilter(event.getValue()));

        if (!detailRouteSetting.isHeaderHidden()) {
            add(headerBar, search, calendarToolbar);
        } else {
            add(search, calendarToolbar);
        }

        add(calendar);
        setFlexGrow(1, calendar);
        setSizeFull();
        setPadding(true);
    }

    private void refreshCalendar() {
        inMemoryData.removeAllEntries();

        // Fetch all entities and create entries
        Query<Object, Void> query = new Query<>(0, 10000, Collections.emptyList(), null, null);
        dataProvider.fetch(query).forEach(entity -> {
            Entry entry = createEntryFromEntity(entity);
            if (entry != null) {
                entryToEntityMap.put(entry.getId(), entity);
                // Add entry to calendar
                inMemoryData.addEntries(entry);
            }
        });
        inMemoryData.refreshAll();
    }

    private Entry createEntryFromEntity(Object entity) {
        if (calendarRoute.titleField() == null || calendarRoute.startDateField() == null) {
            return null;
        }

        Object titleValue = reflectionService.getValue(entity, calendarRoute.titleField());
        Object startValue = reflectionService.getValue(entity, calendarRoute.startDateField());

        if (titleValue == null || startValue == null) {
            return null;
        }

        String title = titleValue.toString();
        LocalDateTime start = calendarTime(startValue);

        if (start == null) {
            return null;
        }

        Entry entry = new Entry();
        entry.setTitle(title);
        entry.setStart(start);

        // Set end date if available
        if (calendarRoute.endDateField() != null) {
            Object endValue = reflectionService.getValue(entity, calendarRoute.endDateField());
            if (endValue != null) {
                LocalDateTime end = calendarTime(endValue);
                if (end != null) {
                    entry.setEnd(end);
                }
            }
        }

        // Set all day if available
        if (calendarRoute.allDayField() != null) {
            Object allDayValue = reflectionService.getValue(entity, calendarRoute.allDayField());
            if (allDayValue instanceof Boolean) {
                entry.setAllDay((Boolean) allDayValue);
            }
        }

        // Set color if available
        if (calendarRoute.colorField() != null) {
            Object colorValue = reflectionService.getValue(entity, calendarRoute.colorField());
            if (colorValue != null) {
                entry.setColor(colorValue.toString());
            }
        }

        // Set description if available
        if (calendarRoute.descriptionField() != null) {
            Object descValue = reflectionService.getValue(entity, calendarRoute.descriptionField());
            if (descValue != null) {
                entry.setDescription(descValue.toString());
            }
        }

        return entry;
    }

    // FullCalendar displays local fields as supplied and converts absolute instants to UTC.
    static LocalDateTime calendarTime(Object value) {
        if (value instanceof LocalDateTime time) return time;
        if (value instanceof LocalDate day) return day.atStartOfDay();
        if (value instanceof Instant instant) return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
        if (value instanceof Date date) return LocalDateTime.ofInstant(date.toInstant(), ZoneOffset.UTC);
        return null;
    }

    private void applyFilter(String filterText) {
        dataProvider.setFilter(filterText);
        refreshCalendar();
    }

    private void openDialog(Object entity) {
        RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> singleChildRenderer = (RouteRendererSingleChild<ModelClass, FieldType, RepositoryType>) routeRenderer;
        if (singleChildRenderer.form() != null && singleChildRenderer.form().dialogFactory() != null) {
            Dialog dialog = singleChildRenderer.form().dialogFactory().create(
                    dataStoreUtil.getId(entity),
                    null,
                    null,
                    singleChildRenderer.form(),
                    null,
                    (VortexCrudDataStore<FieldType, ModelClass>) dataStore,
                    context,
                    () -> {
                        Object recordById = dataStore.getRecordById(dataStoreUtil.getId(entity));
                        this.dataStore.updateRecordById(recordById);
                        refreshCalendar();
                        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineActiveRouteIndex(), null);
                        Optional<UI> ui1 = getUI();
                        ui1.ifPresent(ui -> ui.navigate(nextRoute));
                    },
                    () -> {
                        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineActiveRouteIndex(), null);
                        Optional<UI> ui1 = getUI();
                        ui1.ifPresent(ui -> ui.navigate(nextRoute));
                    });
            dialog.open();
        }
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        Integer currentIndex = routeResolver.determineActiveRouteIndex();
        int i = currentIndex + 1;
        if (routeResolver.hasPathForIndex(i)) {
            String pathForIndex = routeResolver.getPathForIndex(i);
            Object recordById = dataStore.getRecordById(pathForIndex);
            openDialog(recordById);
        }
    }

    private void onAdd(LocalDateTime defaultStart) {
        // A null entity ID signals the dialog factory to create a new instance
        RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> singleChildRenderer = (RouteRendererSingleChild<ModelClass, FieldType, RepositoryType>) routeRenderer;

        if (singleChildRenderer.form() != null && singleChildRenderer.form().dialogFactory() != null) {
            var payloadBuilder = com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload.<FieldType>builder();
            if (defaultStart != null) {
                if (calendarRoute.startDateField() != null) {
                    payloadBuilder.field(calendarRoute.startDateField(), defaultStart);
                }
                if (calendarRoute.endDateField() != null) {
                    payloadBuilder.field(calendarRoute.endDateField(), defaultStart.plusHours(1));
                }
            }
            Dialog dialog = singleChildRenderer.form().dialogFactory().create(
                    payloadBuilder.build(),
                    singleChildRenderer.form(),
                    null,
                    (VortexCrudDataStore<FieldType, ModelClass>) dataStore,
                    context,
                    this::refreshCalendar,
                    () -> {
                    });
            dialog.open();
        }
    }
}
