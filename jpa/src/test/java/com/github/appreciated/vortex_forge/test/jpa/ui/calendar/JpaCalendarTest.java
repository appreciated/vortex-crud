package com.github.appreciated.vortex_forge.test.jpa.ui.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.List;
import java.time.LocalDateTime;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.Test;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import com.github.appreciated.vortex_forge.jpa.service.JpaFieldAnnotationRegistryService;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractCalendarTest;
import org.springframework.test.context.jdbc.Sql;

@Sql( "calendar_test.sql")
public class JpaCalendarTest extends AbstractCalendarTest {

    @Autowired
    private JpaEventRepository repository;

    @Autowired
    private JpaFieldAnnotationRegistryService annotations;

    @Test
    void periodMatchesRecordsThatTakePlacePartlyWithin() {
        insertEvent("before", 1, 3);
        insertEvent("ends within", 9, 11);
        insertEvent("within", 12, 13);
        insertEvent("throughout", 5, 25);
        insertEvent("without end", 14, null);
        insertEvent("earlier without end", 5, null);
        insertEvent("after", 21, 22);
        var events = new JpaRepositoryDataStore<>(repository, annotations);

        List<RouteFilter<String>> withEnd = List.of(new PeriodRouteFilter<>("startDate", "endDate", day(10), day(20)));
        assertEquals(List.of("ends within", "within", "throughout", "without end"),
                events.getRecordsFromTableWhereFiltersEqual(withEnd, 0, 10).stream().map(JpaEventEntity::getTitle).toList());
        assertEquals(4, events.countWhereFiltersEqual(withEnd));

        List<RouteFilter<String>> startOnly = List.of(new PeriodRouteFilter<>("startDate", null, day(10), day(20)));
        assertEquals(List.of("within", "without end"),
                events.getRecordsFromTableWhereFiltersEqual(startOnly, 0, 10).stream().map(JpaEventEntity::getTitle).toList());
    }

    private void insertEvent(String title, int start, Integer end) {
        JpaEventEntity event = new JpaEventEntity();
        event.setTitle(title);
        event.setStartDate(day(start));
        event.setEndDate(end == null ? null : day(end));
        repository.save(event);
    }

    private static LocalDateTime day(int day) {
        return LocalDate.of(2001, 5, day).atTime(9, 0);
    }
}
