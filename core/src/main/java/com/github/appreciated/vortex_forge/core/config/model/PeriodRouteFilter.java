package com.github.appreciated.vortex_forge.core.config.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;

/**
 * Matches records that take place at least partly within a period.
 *
 * @param field    the start of the record
 * @param endField the end of the record, or null if it has none. Records without a value there end when they start
 */
public record PeriodRouteFilter<FieldType>(FieldType field, FieldType endField, LocalDateTime from,
                                           LocalDateTime to) implements RouteFilter<FieldType> {

    @Override
    public LocalDateTime value() {
        return from;
    }

    /** The given time as a value of a date or time field. Instants are in UTC, as in the calendar. */
    public static <T> T as(Class<T> type, LocalDateTime time) {
        Instant instant = time.toInstant(ZoneOffset.UTC);
        return type.cast(type == LocalDate.class ? time.toLocalDate()
                : type == Instant.class ? instant
                : type == java.sql.Timestamp.class ? java.sql.Timestamp.from(instant)
                : type == Date.class ? Date.from(instant)
                : time);
    }
}
