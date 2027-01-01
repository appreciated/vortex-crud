package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService.Slot;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.jooq.impl.DSL.val;

/**
 * Finds the free times of a specialist in the database, which only returns the result instead of all appointments and
 * rooms. It first merges the appointments of the specialist and of each room, and then compares all times with these.
 * Looking for a conflicting appointment for every time and room is more than ten times slower.
 */
@Component
class FreeTimes {
    /*
     * The conditions on tsrange and status are those of the constraints slotwell_person_overlap and
     * slotwell_room_overlap, so that their indexes are used.
     */
    private static final String SQL = """
            WITH offer AS MATERIALIZED (
                SELECT p.id AS person, t.requires_room, t.duration_minutes * interval '1 minute' AS length, s.opening_days,
                    greatest(coalesce(p.working_hours_start, time '09:00'), s.opens_at) AS opens,
                    least(coalesce(p.working_hours_end, time '17:00'), s.closes_at) AS closes,
                    (SELECT range_agg(tsrange(a.start_time, a.end_time)) FROM appointment a
                     WHERE a.person_id = p.id AND a.status IS DISTINCT FROM 'CANCELLED' AND a.id IS DISTINCT FROM {6}
                       AND tsrange(a.start_time, a.end_time) && tsrange({3}, {4})) AS busy
                FROM person p
                JOIN person_appointment_type q ON q.person_id = p.id
                JOIN appointment_type t ON t.id = q.appointment_type_id
                LEFT JOIN settings s ON s.company_id = p.company_id
                WHERE p.id = {2} AND p.company_id = {0} AND p.is_active
                  AND t.id = {1} AND t.company_id = {0} AND t.is_active AND t.duration_minutes BETWEEN 1 AND 1440
            ), rooms AS MATERIALIZED (
                SELECT r.id, r.working_hours_start AS opens, r.working_hours_end AS closes,
                    (SELECT range_agg(tsrange(a.start_time, a.end_time)) FROM appointment a
                     WHERE a.room_id = r.id AND a.status IS DISTINCT FROM 'CANCELLED' AND a.id IS DISTINCT FROM {6}
                       AND tsrange(a.start_time, a.end_time) && tsrange({3}, {4})) AS busy
                FROM room r
                WHERE r.company_id = {0} AND r.is_active AND (SELECT requires_room FROM offer)
            ), times AS MATERIALIZED (
                SELECT time.first, time.first + o.length AS last, o.requires_room
                FROM offer o
                CROSS JOIN generate_series({3}, {4} - interval '1 day', interval '1 day') AS day
                CROSS JOIN LATERAL generate_series(day + o.opens, day + o.closes - o.length, interval '30 minutes') AS time(first)
                WHERE (o.opening_days IS NULL OR trim(to_char(day, 'DAY')) = ANY (string_to_array(o.opening_days, ',')))
                  AND time.first > {5} AND time.first IS DISTINCT FROM {7}
                  AND NOT EXISTS (SELECT 1 FROM absence x WHERE x.company_id = {0} AND (x.person_id IS NULL OR x.person_id = o.person)
                                  AND day::date BETWEEN x.first_day AND x.last_day)
                  AND (o.busy IS NULL OR NOT o.busy && tsrange(time.first, time.first + o.length))
            ), free AS (
                SELECT t.first, t.last, min(r.id) AS room, dense_rank() OVER (ORDER BY t.first::date) AS day
                FROM times t
                LEFT JOIN rooms r ON (r.opens IS NULL OR t.first::time >= r.opens)
                    AND (r.closes IS NULL OR t.last <= t.first::date + r.closes)
                    AND (r.busy IS NULL OR NOT r.busy && tsrange(t.first, t.last))
                GROUP BY t.first, t.last, t.requires_room
                HAVING NOT coalesce(t.requires_room, false) OR min(r.id) IS NOT NULL
            )
            SELECT first, last, room FROM free WHERE day <= {8} ORDER BY first
            """;

    private final DSLContext dsl;

    FreeTimes(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * @param until the day after the last one
     * @param days  the number of days with free times after which it stops
     * @param moved an appointment that gets another time and doesn't block any, or null
     */
    List<Slot> find(int company, int type, int person, LocalDate from, LocalDate until, int days, AppointmentRecord moved) {
        return dsl.resultQuery(SQL, val(company), val(type), val(person), val(from.atStartOfDay()), val(until.atStartOfDay()),
                        val(LocalDateTime.now()), val(moved == null ? null : moved.getId(), Integer.class),
                        val(moved == null ? null : moved.getStartTime(), LocalDateTime.class), val(days))
                .fetch(row -> new Slot(row.get(0, LocalDateTime.class), row.get(1, LocalDateTime.class), row.get(2, Integer.class)));
    }
}
