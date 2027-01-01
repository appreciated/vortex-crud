package com.github.appreciated.vortex_forge.test.jooq.ui.calendar;

import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.DynamicRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.FilterToggle;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.CalendarEventsRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqDateField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqDateTimePickerField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqNumericIdField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqReferenceField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqTextField;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static com.github.appreciated.vortex_forge.jooq.models.Tables.CALENDAR_DAYS;
import static com.github.appreciated.vortex_forge.jooq.models.Tables.CALENDAR_EVENTS;

@Service
public class JooqCalendarTestVortexConfiguration
        implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqCalendarTestVortexConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    private final AtomicInteger updateCalls = new AtomicInteger();

    @Bean
    public AtomicInteger updateCalls() {
        return updateCalls;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        var hooks = DataStoreHooks.<CalendarEventsRecord>builder()
                .beforeUpdate(entity -> updateCalls.incrementAndGet())
                .build();
        var store = new JooqDataStore<>(CALENDAR_EVENTS.getRecordType(), dsl, hooks);
        var config = JooqDataStoreConfig.of(CALENDAR_EVENTS)
                        .dataStoreInstance(store)
                        .fields(Map.of(
                                CALENDAR_EVENTS.ID, JooqNumericIdField.builder().build(),
                                CALENDAR_EVENTS.TITLE, JooqTextField.builder().build(),
                                CALENDAR_EVENTS.START_DATE, JooqDateTimePickerField.builder().build(),
                                CALENDAR_EVENTS.END_DATE, JooqDateTimePickerField.builder().build()
                        ))
                        .build();

        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> eventForm = JooqFormRoute.builder()
                .titleField(CALENDAR_EVENTS.TITLE)
                .fields(List.of(
                        JooqFormElement.of(CALENDAR_EVENTS.TITLE, "calendar-test.labels.title").build(),
                        JooqFormElement.of(CALENDAR_EVENTS.START_DATE, "calendar-test.labels.start").build(),
                        JooqFormElement.of(CALENDAR_EVENTS.END_DATE, "calendar-test.labels.end").build()
                ))
                .build();

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("calendar", JooqCalendarRoute.builder()
                .dataStoreConfig(config)
                .title("Calendar")
                .titleField(CALENDAR_EVENTS.TITLE)
                .startDateField(CALENDAR_EVENTS.START_DATE)
                .endDateField(CALENDAR_EVENTS.END_DATE)
                .searchField(CALENDAR_EVENTS.TITLE)
                .filterToggle(new FilterToggle<>("calendar-test.toggles.mine", new DynamicRouteFilter<TableField<?, ?>>(CALENDAR_EVENTS.TITLE, () -> "Event A")))
                .filterToggle(new FilterToggle<>("calendar-test.toggles.without-a", new ComparisonRouteFilter<>(CALENDAR_EVENTS.TITLE, ComparisonRouteFilter.Operator.NOT_EQUALS, "Event A")))
                .filterToggle(new FilterToggle<>("calendar-test.toggles.unavailable", new DynamicRouteFilter<TableField<?, ?>>(CALENDAR_EVENTS.TITLE, () -> null)))
                .form(eventForm)
                .build());

        routes.put("last-year", JooqCalendarRoute.builder()
                .dataStoreConfig(config)
                .title("Calendar")
                .titleField(CALENDAR_EVENTS.TITLE)
                .startDateField(CALENDAR_EVENTS.START_DATE)
                .initialDate(() -> LocalDate.now().minusYears(1))
                .build());

        var daysConfig = JooqDataStoreConfig.of(CALENDAR_DAYS)
                .dataStoreInstance(new JooqDataStore<>(CALENDAR_DAYS.getRecordType(), dsl))
                .fields(Map.of(
                        CALENDAR_DAYS.ID, JooqNumericIdField.builder().build(),
                        CALENDAR_DAYS.TITLE, JooqTextField.builder().build(),
                        CALENDAR_DAYS.EVENT_ID, JooqReferenceField.builder().dataStore(store).field(CALENDAR_DAYS.EVENT_ID).searchField(CALENDAR_EVENTS.TITLE).children(List.of(CALENDAR_EVENTS.TITLE)).build(),
                        CALENDAR_DAYS.FIRST_DAY, JooqDateField.builder().build(),
                        CALENDAR_DAYS.LAST_DAY, JooqDateField.builder().build()
                ))
                .build();
        routes.put("days", JooqCalendarRoute.builder()
                .dataStoreConfig(daysConfig)
                .title("Calendar")
                .titleField(CALENDAR_DAYS.TITLE)
                .descriptionField(CALENDAR_DAYS.EVENT_ID)
                .startDateField(CALENDAR_DAYS.FIRST_DAY)
                .endDateField(CALENDAR_DAYS.LAST_DAY)
                .form(JooqFormRoute.builder()
                        .titleField(CALENDAR_DAYS.TITLE)
                        .fields(List.of(
                                JooqFormElement.of(CALENDAR_DAYS.TITLE, "calendar-test.labels.title").build(),
                                JooqFormElement.of(CALENDAR_DAYS.FIRST_DAY, "calendar-test.labels.start").build(),
                                JooqFormElement.of(CALENDAR_DAYS.LAST_DAY, "calendar-test.labels.end").build()))
                        .build())
                .build()
                .entryCustomizer((entry, day, fields) -> entry.setTitle(entry.getTitle() + " of " + entry.getExtendedProp("description"))));

        return JooqApplication.builder()
                .applicationName("application.name.calendar-test")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
