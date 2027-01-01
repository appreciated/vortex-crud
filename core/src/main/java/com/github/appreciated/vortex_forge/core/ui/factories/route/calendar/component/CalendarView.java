package com.github.appreciated.vortex_forge.core.ui.factories.route.calendar.component;

import com.github.appreciated.vortex_forge.core.ui.components.FilterToggles;
import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_forge.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_forge.core.ui.components.SearchField;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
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
import org.vaadin.stefan.fullcalendar.dataprovider.EntryProvider;
import org.vaadin.stefan.fullcalendar.option.EntryLimitValue;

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
    private final VortexDataStore<FieldType, ModelClass> dataStore;
    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final VortexPathToRouteResolver routeResolver;

    private final EntryProvider<Entry> entries;
    private String searchText = "";
    private final FilterToggles<FieldType> toggles;

    public CalendarView(CalendarRoute<ModelClass, FieldType, RepositoryType> calendarRoute,
                        VortexContext<ModelClass, FieldType, RepositoryType> context,
                        VortexPathToRouteResolver routeResolver,
                        @Nullable DetailRouteSetting detailRouteSetting
    ) {
        this.calendarRoute = calendarRoute;
        this.context = context;
        this.dataStore = calendarRoute.dataStoreInstance();
        this.reflectionService = context.reflectionService();
        this.dataStoreUtil = context.dataStoreUtil();
        this.routeResolver = routeResolver;
        this.toggles = new FilterToggles<>(calendarRoute.filterToggles(),
                routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), null), this::refreshCalendar);

        FullCalendar calendar = new FullCalendar();
        calendar.options().setLocale(getLocale());
        calendar.setSizeFull();
        // The others open through a "+ more" link
        calendar.options().setDayMaxEntries(EntryLimitValue.CELL_HEIGHT);
        calendar.addClassName("vortex-calendar");
        entries = EntryProvider.fromCallbacks(period -> entriesWithin(period.getStart(), period.getEnd()),
                id -> createEntryFromEntity(dataStore.getRecordById(dataStore.parseId(id)), labels()));
        calendar.setEntryProvider(entries);
        Div toolbar = createToolbar(calendar);

        calendar.addEntryClickedListener(event -> {
            ModelClass entity = dataStore.getRecordById(dataStore.parseId(event.getEntry().getId()));
            if (entity != null) {
                openDialog(entity);
            }
        });

        boolean canCreate = calendarRoute.form() != null && calendarRoute.form().dialogFactory() != null
                && context.canWrite(calendarRoute.form());
        if (canCreate) {
            calendar.addTimeslotClickedListener(event -> onAdd(event.getDateTime()));
        }

        calendar.gotoDate(calendarRoute.initialDate().get());

        boolean showHeader = detailRouteSetting == null || !detailRouteSetting.isHeaderHidden();
        var header = new RouteHeaderBarWithSaveDeleteBack(false, false, null,
                showHeader && canCreate ? event -> onAdd(null) : null, null, null,
                showHeader ? new RouteHeader(calendarRoute) : new com.vaadin.flow.component.html.Div(),
                context.iconSet());
        header.addClassName("calendar-heading");
        header.add(toggles);
        if (calendarRoute.searchField() != null) {
            SearchField search = new SearchField(event -> applyFilter(event.getValue()), context.iconSet());
            search.setClearButtonVisible(true);
            search.setAriaLabel(search.getPlaceholder());
            header.add(search);
        }
        if (showHeader || calendarRoute.searchField() != null || toggles.isVisible()) add(header);
        addClassName("vortex-calendar-view");
        add(toolbar, calendar);
        setFlexGrow(1, calendar);
        setSizeFull();
        setPadding(true);
    }

    private Div createToolbar(FullCalendar calendar) {
        var previous = new Button(context.iconSet().create(VortexIcon.PREVIOUS), event -> calendar.previous());
        previous.setAriaLabel(getTranslation("calendar.previous"));
        var next = new Button(context.iconSet().create(VortexIcon.NEXT), event -> calendar.next());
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
        return load(List.of(new PeriodRouteFilter<>(calendarRoute.startDateField(), calendarRoute.endDateField(), from, to)));
    }

    private Stream<Entry> load(List<RouteFilter<FieldType>> period) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>(period);
        filters.addAll(activeFilters());
        List<ModelClass> records = searchText.isBlank()
                ? dataStore.getRecordsFromTableWhereFiltersEqual(filters, 0, MAX_ENTRIES)
                : dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqual(calendarRoute.searchField(), searchText, filters, 0, MAX_ENTRIES);
        var labels = labels();
        for (FieldType field : Arrays.asList(calendarRoute.titleField(), calendarRoute.descriptionField())) {
            if (field != null) {
                labels.load(records, field, calendarRoute.dataStoreConfig().fields().get(field));
            }
        }
        return records.stream().map(entity -> createEntryFromEntity(entity, labels)).filter(Objects::nonNull);
    }

    private List<RouteFilter<FieldType>> activeFilters() {
        List<RouteFilter<FieldType>> filters = new ArrayList<>(toggles.activeFilters());
        if (calendarRoute.filters() != null) {
            filters.addAll(calendarRoute.filters());
        }
        return filters;
    }

    private ReferenceLabels<FieldType> labels() {
        return new ReferenceLabels<>(reflectionService, context.referenceFieldValueStrategy(), dataStoreUtil);
    }

    private Object label(ModelClass entity, FieldType field, ReferenceLabels<FieldType> labels) {
        return labels.of(entity, field, calendarRoute.dataStoreConfig().fields().get(field));
    }

    private Entry createEntryFromEntity(ModelClass entity, ReferenceLabels<FieldType> labels) {
        if (entity == null || calendarRoute.titleField() == null || calendarRoute.startDateField() == null) {
            return null;
        }

        Object titleValue = label(entity, calendarRoute.titleField(), labels);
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
        entry.setAllDay(startValue instanceof LocalDate);

        if (calendarRoute.endDateField() != null) {
            Object endValue = reflectionService.getValue(entity, calendarRoute.endDateField());
            if (endValue != null) {
                LocalDateTime end = calendarEnd(endValue);
                if (end != null) {
                    entry.setEnd(end);
                }
            }
        }

        if (calendarRoute.allDayField() != null) {
            Object allDayValue = reflectionService.getValue(entity, calendarRoute.allDayField());
            if (allDayValue instanceof Boolean) {
                entry.setAllDay((Boolean) allDayValue);
            }
        }

        if (calendarRoute.colorField() != null) {
            Object colorValue = reflectionService.getValue(entity, calendarRoute.colorField());
            if (colorValue != null) {
                entry.setColor(colorValue.toString());
            }
        }

        if (calendarRoute.descriptionField() != null) {
            Object descValue = label(entity, calendarRoute.descriptionField(), labels);
            if (descValue != null) {
                entry.setExtendedProp("description", descValue.toString());
            }
        }

        if (calendarRoute.entryCustomizer() != null) {
            calendarRoute.entryCustomizer().customize(entry, entity, reflectionService);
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

    /** The calendar excludes the end, but a last day belongs to the record. */
    static LocalDateTime calendarEnd(Object value) {
        return value instanceof LocalDate day ? day.plusDays(1).atStartOfDay() : calendarTime(value);
    }

    private void applyFilter(String filterText) {
        searchText = filterText == null ? "" : filterText;
        refreshCalendar();
    }

    private void openDialog(ModelClass entity) {
        if (calendarRoute.form() != null && calendarRoute.form().dialogFactory() != null) {
            Dialog dialog = calendarRoute.form().dialogFactory().create(
                    dataStoreUtil.getId(entity),
                    null,
                    null,
                    calendarRoute.form(),
                    null,
                    dataStore,
                    context,
                    () -> {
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
            ModelClass recordById = dataStore.getRecordById(pathForIndex);
            openDialog(recordById);
        }
    }

    private boolean isDay(FieldType field) {
        return context.fieldTypeValidator() != null
                && context.fieldTypeValidator().getFieldType(dataStore.newInstance(), field) == LocalDate.class;
    }

    private void onAdd(LocalDateTime defaultStart) {
        // A null entity ID signals the dialog factory to create a new instance
        if (calendarRoute.form() != null && calendarRoute.form().dialogFactory() != null) {
            var payloadBuilder = com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogPayload.<FieldType>builder().matching(activeFilters());
            if (defaultStart != null) {
                if (calendarRoute.startDateField() != null) {
                    payloadBuilder.field(calendarRoute.startDateField(), isDay(calendarRoute.startDateField()) ? defaultStart.toLocalDate() : defaultStart);
                }
                if (calendarRoute.endDateField() != null) {
                    payloadBuilder.field(calendarRoute.endDateField(), isDay(calendarRoute.endDateField()) ? defaultStart.toLocalDate() : defaultStart.plusHours(1));
                }
            }
            Dialog dialog = calendarRoute.form().dialogFactory().create(
                    payloadBuilder.build(),
                    calendarRoute.form(),
                    null,
                    dataStore,
                    context,
                    this::refreshCalendar,
                    () -> {
                    });
            dialog.open();
        }
    }
}
