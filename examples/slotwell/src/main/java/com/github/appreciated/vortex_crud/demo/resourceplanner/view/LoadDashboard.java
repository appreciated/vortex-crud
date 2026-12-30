package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.github.appreciated.vortex_crud.charts.vegalite.Dashboard;
import com.github.appreciated.vortex_crud.core.security.CurrentUser;
import com.github.appreciated.vortex_crud.core.ui.components.SelectChip;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.jooq.impl.DSL;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static com.github.appreciated.vortex_crud.charts.vegalite.Dashboard.*;
import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.*;

public class LoadDashboard extends Div {
    record Appointment(LocalDateTime start, LocalDateTime end, String status) {
        boolean cancelled() { return "CANCELLED".equalsIgnoreCase(status); }
    }

    record UpcomingRow(Integer id, LocalDateTime start, String customer, String service, String specialist, String status) {
    }

    private final Div report = new Div();
    private final DSLContext dsl;
    private final Integer specialistId;

    public LoadDashboard(DSLContext dsl, CurrentUser currentUser) {
        this.dsl = dsl;
        this.specialistId = resolveSpecialistId(dsl, currentUser);
        addClassName("demo-dashboard");
        addClassName("planner");

        var picker = new DatePicker("Week of");
        var today = monday(LocalDate.now());
        var latest = load(today).isEmpty()
                ? dsl.select(DSL.max(APPOINTMENT.START_TIME)).from(APPOINTMENT).where(scopeCondition()).fetchOne().value1()
                : null;
        LocalDate initial = latest == null ? today : monday(latest.toLocalDate());
        picker.setValue(initial);
        picker.addValueChangeListener(event -> {
            if (event.getValue() != null) display(monday(event.getValue()));
        });

        String subtitle = specialistId != null
                ? "Your upcoming appointments and weekly booking load."
                : "Upcoming appointments and weekly booking load across all specialists.";
        add(row("dashboard-header",
                new Div(new H1("Dashboard"), new Paragraph(subtitle)),
                picker), report);
        report.getStyle().set("display", "grid").set("gap", "var(--vaadin-gap-m, 16px)");
        display(initial);
    }

    private static Integer resolveSpecialistId(DSLContext dsl, CurrentUser currentUser) {
        if (currentUser == null) {
            return null;
        }
        Integer userId = currentUser.id();
        if (userId == null) {
            return null;
        }
        String username = dsl.select(USERS.USERNAME).from(USERS).where(USERS.ID.eq(userId)).fetchOne(USERS.USERNAME);
        if (username == null || username.isBlank()) {
            return null;
        }
        return dsl.select(PERSON.ID)
                .from(PERSON)
                .where(DSL.lower(PERSON.EMAIL).eq(username.toLowerCase(Locale.ROOT))
                        .or(DSL.lower(PERSON.NAME).eq(username.toLowerCase(Locale.ROOT))))
                .limit(1)
                .fetchOne(PERSON.ID);
    }

    private Condition scopeCondition() {
        return specialistId != null ? APPOINTMENT.PERSON_ID.eq(specialistId) : DSL.noCondition();
    }

    private List<Appointment> load(LocalDate first) {
        return dsl.select(APPOINTMENT.START_TIME, APPOINTMENT.END_TIME, APPOINTMENT.STATUS).from(APPOINTMENT)
                .where(scopeCondition(),
                        APPOINTMENT.START_TIME.ge(first.atStartOfDay()),
                        APPOINTMENT.START_TIME.lt(first.plusWeeks(1).atStartOfDay()))
                .fetch(Records.mapping(Appointment::new));
    }

    private List<UpcomingRow> loadUpcoming(LocalDate first) {
        List<UpcomingRow> future = dsl.select(
                        APPOINTMENT.ID,
                        APPOINTMENT.START_TIME,
                        APPOINTMENT.CUSTOMER_NAME,
                        APPOINTMENT_TYPE.NAME,
                        PERSON.NAME,
                        APPOINTMENT.STATUS)
                .from(APPOINTMENT)
                .leftJoin(APPOINTMENT_TYPE).on(APPOINTMENT_TYPE.ID.eq(APPOINTMENT.APPOINTMENT_TYPE_ID))
                .leftJoin(PERSON).on(PERSON.ID.eq(APPOINTMENT.PERSON_ID))
                .where(scopeCondition(),
                        APPOINTMENT.STATUS.ne("CANCELLED"),
                        APPOINTMENT.START_TIME.ge(LocalDateTime.now()))
                .orderBy(APPOINTMENT.START_TIME.asc())
                .limit(8)
                .fetch(Records.mapping(UpcomingRow::new));
        if (!future.isEmpty()) {
            return future;
        }
        return dsl.select(
                        APPOINTMENT.ID,
                        APPOINTMENT.START_TIME,
                        APPOINTMENT.CUSTOMER_NAME,
                        APPOINTMENT_TYPE.NAME,
                        PERSON.NAME,
                        APPOINTMENT.STATUS)
                .from(APPOINTMENT)
                .leftJoin(APPOINTMENT_TYPE).on(APPOINTMENT_TYPE.ID.eq(APPOINTMENT.APPOINTMENT_TYPE_ID))
                .leftJoin(PERSON).on(PERSON.ID.eq(APPOINTMENT.PERSON_ID))
                .where(scopeCondition(),
                        APPOINTMENT.STATUS.ne("CANCELLED"),
                        APPOINTMENT.START_TIME.ge(first.atStartOfDay()),
                        APPOINTMENT.START_TIME.lt(first.plusWeeks(1).atStartOfDay()))
                .orderBy(APPOINTMENT.START_TIME.asc())
                .limit(8)
                .fetch(Records.mapping(UpcomingRow::new));
    }

    private void display(LocalDate first) {
        var week = load(first);
        var counts = new ArrayList<Map<String, Object>>();
        var hours = new ArrayList<Map<String, Object>>();
        long bookedMinutes = 0;
        var format = DateTimeFormatter.ofPattern("EEE d", getLocale());
        for (int i = 0; i < 7; i++) {
            var date = first.plusDays(i);
            var active = week.stream().filter(a -> a.start().toLocalDate().equals(date) && !a.cancelled()).toList();
            long minutes = active.stream().filter(a -> Objects.nonNull(a.end()))
                    .mapToLong(a -> Math.max(0, Duration.between(a.start(), a.end()).toMinutes())).sum();
            bookedMinutes += minutes;
            counts.add(Map.of("label", format.format(date), "value", active.size(), "order", i));
            hours.add(Map.of("label", format.format(date), "value", minutes / 60.0, "order", i));
        }
        long cancelled = week.stream().filter(Appointment::cancelled).count();
        report.removeAll();
        report.add(row("dashboard-summary",
                metric("Appointments", week.size() - cancelled, "Scheduled, confirmed or completed"),
                metric("Booked hours", String.format(Locale.ROOT, "%.1f", bookedMinutes / 60.0), "Sum of appointment durations"),
                metric("Cancellations", cancelled, "Excluded from booked hours")));
        if (week.isEmpty()) {
            report.add(panel("No appointments", "Choose another week to see its schedule.", new Div()));
        } else {
            report.add(row("dashboard-panels",
                    panel("Bookings by day", "Appointment count, excluding cancellations",
                            Dashboard.bar("Day", "Appointments", counts, "#43c7a6", false)),
                    panel("Scheduled time", "Total hours by appointment start date",
                            Dashboard.bar("Day", "Hours", hours, "#86a2fa", false))));
        }

        List<UpcomingRow> upcoming = loadUpcoming(first);
        String upcomingTitle = specialistId != null ? "My upcoming appointments" : "Upcoming appointments";
        if (upcoming.isEmpty()) {
            report.add(panel(upcomingTitle, "No upcoming appointments scheduled.", new Div()));
        } else {
            DateTimeFormatter dt = DateTimeFormatter.ofPattern("EEE, MMM d · HH:mm", getLocale());
            Grid<UpcomingRow> grid = new Grid<>();
            grid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER);
            grid.setAllRowsVisible(true);
            grid.addColumn(r -> r.start() != null ? dt.format(r.start()) : "").setHeader("Time").setAutoWidth(true);
            grid.addColumn(r -> Objects.toString(r.customer(), "")).setHeader("Customer").setFlexGrow(1);
            grid.addColumn(r -> Objects.toString(r.service(), "")).setHeader("Service").setAutoWidth(true);
            if (specialistId == null) {
                grid.addColumn(r -> Objects.toString(r.specialist(), "")).setHeader("Specialist").setAutoWidth(true);
            }
            grid.addComponentColumn(r -> SelectChip.create(this, r.status(), null, null)).setHeader("Status").setAutoWidth(true);
            grid.setItems(upcoming);
            grid.addItemClickListener(e -> UI.getCurrent().navigate("appointments/" + e.getItem().id()));
            report.add(panel(upcomingTitle, "Click a row to open the appointment", grid));
        }
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
