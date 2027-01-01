package com.github.appreciated.vortex_forge.core.ui.factories.route.calendar.component;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CalendarViewTest {
    @Test
    void localAppointmentsRetainTheirTimeAndDate() {
        for (int month : new int[]{1, 7}) {
            LocalDate day = LocalDate.of(2026, month, 20);
            assertEquals(day.atStartOfDay(), CalendarView.calendarTime(day));
            assertEquals(day.atTime(9, 0), CalendarView.calendarTime(day.atTime(9, 0)));
        }
    }

    @Test
    void theLastDayBelongsToTheRecord() {
        LocalDate day = LocalDate.of(2026, 12, 31);
        assertEquals(LocalDate.of(2027, 1, 1).atStartOfDay(), CalendarView.calendarEnd(day));
        assertEquals(day.atTime(9, 0), CalendarView.calendarEnd(day.atTime(9, 0)));
    }

    @Test
    void absoluteTimesKeepFullCalendarUtcSemantics() {
        Instant instant = Instant.parse("2026-07-20T23:30:00Z");
        LocalDateTime utc = LocalDateTime.of(2026, 7, 20, 23, 30);
        assertEquals(utc, CalendarView.calendarTime(instant));
        assertEquals(utc, CalendarView.calendarTime(Date.from(instant)));
    }
}
