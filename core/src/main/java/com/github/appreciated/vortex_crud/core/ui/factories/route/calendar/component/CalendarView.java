package com.github.appreciated.vortex_crud.core.ui.factories.route.calendar.component;

import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_crud.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import jakarta.annotation.Nullable;
import org.vaadin.stefan.fullcalendar.Entry;
import org.vaadin.stefan.fullcalendar.CalendarViewImpl;
import org.vaadin.stefan.fullcalendar.FullCalendar;
import org.vaadin.stefan.fullcalendar.FullCalendarBuilder;
import org.vaadin.stefan.fullcalendar.dataprovider.EntryProvider;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;
import java.util.stream.Stream;

@CssImport("./vortex-calendar.css")
public class CalendarView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    /** For one visible period, usually a month. */
    private static final int MAX_ENTRIES = 10_000;

    private final CalendarRoute<ModelClass, FieldType, RepositoryType> calendarRoute;
    private final RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer;
    private final VortexCrudDataStore<FieldType, Object> dataStore;
    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final VortexCrudPathToRouteResolver routeResolver;

    private final EntryProvider<Entry> entries;
    private String searchText = "";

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

        // Create the FullCalendar instance
        FullCalendar calendar = FullCalendarBuilder.create().build();
        calendar.setLocale(getLocale());
        calendar.setSizeFull();
        // The others open through a "+ more" link
        calendar.setMaxEntriesPerDayFitToCell();
        calendar.addClassName("vortex-calendar");
        entries = EntryProvider.fromCallbacks(period -> entriesWithin(period.getStart(), period.getEnd()),
                id -> createEntryFromEntity(dataStore.getRecordById(dataStore.parseId(id))));
        calendar.setEntryProvider(entries);
        Div toolbar = createToolbar(calendar);

        // Add click listeners
        calendar.addEntryClickedListener(event -> {
            Object entity = dataStore.getRecordById(dataStore.parseId(event.getEntry().getId()));
            if (entity != null) {
                openDialog(entity);
            }
        });

        boolean canCreate = calendarRoute.form() != null && calendarRoute.form().dialogFactory() != null
                && context.canWrite(calendarRoute.form());
        if (canCreate) {
            calendar.addTimeslotClickedListener(event -> onAdd(event.getDateTime()));
        }

        // Jump to the first entry's date if present
        load(List.of(), 1).findFirst().ifPresent(first -> calendar.gotoDate(first.getStart().toLocalDate()));

        boolean showHeader = detailRouteSetting == null || !detailRouteSetting.isHeaderHidden();
        var header = new RouteHeaderBarWithSaveDeleteBack(false, false, null,
                showHeader && canCreate ? event -> onAdd(null) : null, null, null,
                showHeader ? new RouteHeader(routeRenderer) : new com.vaadin.flow.component.html.Div());
        header.addClassName("calendar-heading");
        if (calendarRoute.searchField() != null) {
            SearchField search = new SearchField(event -> applyFilter(event.getValue()));
            search.setClearButtonVisible(true);
            search.setAriaLabel(search.getPlaceholder());
            header.add(search);
        }
        if (showHeader || calendarRoute.searchField() != null) add(header);
        addClassName("vortex-calendar-view");
        add(toolbar, calendar);
        setFlexGrow(1, calendar);
        setSizeFull();
        setPadding(true);
    }

    private Div createToolbar(FullCalendar calendar) {
        var previous = new Button(VaadinIcon.ANGLE_LEFT.create(), event -> calendar.previous());
        previous.setAriaLabel(getTranslation("calendar.previous"));
        var next = new Button(VaadinIcon.ANGLE_RIGHT.create(), event -> calendar.next());
        next.setAriaLabel(getTranslation("calendar.next"));
        var today = new Button(getTranslation("button.today.title"), event -> calendar.today());
        var navigation = new Div(previous, today, next);
        navigation.addClassName("calendar-controls");

        var month = new Button(getTranslation("calendar.month"), event -> calendar.changeView(CalendarViewImpl.DAY_GRID_MONTH));
        var week = new Button(getTranslation("calendar.week"), event -> calendar.changeView(CalendarViewImpl.TIME_GRID_WEEK));
        var day = new Button(getTranslation("calendar.day"), event -> calendar.changeView(CalendarViewImpl.TIME_GRID_DAY));
        var views = new Div(month, week, day);
        views.addClassName("calendar-controls");

        var title = new H2();
        title.addClassName("calendar-period");
        title.getElement().setAttribute("aria-live", "polite");
        var toolbar = new Div(navigation, title, views);
        toolbar.addClassName("calendar-toolbar");
        calendar.addDatesRenderedListener(event -> {
            LocalDate start = event.getIntervalStart();
            var view = event.getViewName();
            var date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(getLocale());
            title.setText(switch (view) {
                case "timeGridDay" -> date.format(start);
                case "timeGridWeek" -> date.format(start) + " – " + date.format(event.getIntervalEnd().minusDays(1));
                default -> DateTimeFormatter.ofPattern("LLLL yyyy", getLocale()).format(start);
            });
            setSelected(month, view.equals("dayGridMonth"));
            setSelected(week, view.equals("timeGridWeek"));
            setSelected(day, view.equals("timeGridDay"));
        });
        return toolbar;
    }

    private static void setSelected(Button button, boolean selected) {
        if (selected) button.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        else button.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
        button.getElement().setAttribute("aria-pressed", String.valueOf(selected));
    }

    private void refreshCalendar() {
        entries.refreshAll();
    }

    private Stream<Entry> entriesWithin(LocalDateTime from, LocalDateTime to) {
        if (calendarRoute.startDateField() == null) {
            return Stream.empty();
        }
        return load(List.of(new PeriodRouteFilter<>(calendarRoute.startDateField(), calendarRoute.endDateField(), from, to)), MAX_ENTRIES);
    }

    private Stream<Entry> load(List<RouteFilter<FieldType>> period, int limit) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>(period);
        if (routeRenderer.filters() != null) {
            filters.addAll(routeRenderer.filters());
        }
        List<Object> records = searchText.isBlank()
                ? dataStore.getRecordsFromTableWhereFiltersEqual(filters, 0, limit)
                : dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqual(calendarRoute.searchField(), searchText, filters, 0, limit);
        return records.stream().map(this::createEntryFromEntity).filter(Objects::nonNull);
    }

    private Entry createEntryFromEntity(Object entity) {
        if (entity == null || calendarRoute.titleField() == null || calendarRoute.startDateField() == null) {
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

        Entry entry = new Entry(String.valueOf(dataStoreUtil.getId(entity)));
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

        if (calendarRoute.entryCustomizer() != null) {
            calendarRoute.entryCustomizer().customize(entry, (ModelClass) entity, reflectionService);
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
        searchText = filterText == null ? "" : filterText;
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
                        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), null);
                        Optional<UI> ui1 = getUI();
                        ui1.ifPresent(ui -> ui.navigate(nextRoute));
                    },
                    () -> {
                        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), null);
                        Optional<UI> ui1 = getUI();
                        ui1.ifPresent(ui -> ui.navigate(nextRoute));
                    });
            dialog.open();
        }
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        Integer currentIndex = routeResolver.determineViewIndex();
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
            var payloadBuilder = com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload.<FieldType>builder().matching(singleChildRenderer.filters());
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
