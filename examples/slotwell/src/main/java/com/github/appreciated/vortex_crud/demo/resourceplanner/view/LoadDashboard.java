package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import org.jooq.impl.DSL;
import org.jooq.Records;
import org.jooq.DSLContext;
import com.github.appreciated.vortex_crud.charts.vegalite.Dashboard;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;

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

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static com.github.appreciated.vortex_crud.charts.vegalite.Dashboard.*;

public class LoadDashboard extends Div {
    record Appointment(LocalDateTime start, LocalDateTime end, String status) {
        boolean cancelled() { return "CANCELLED".equalsIgnoreCase(status); }
    }

    private final Div report = new Div();
    private final DSLContext dsl;

    public LoadDashboard(DSLContext dsl) {
        this.dsl = dsl;
        addClassName("demo-dashboard");
        addClassName("planner");
        var picker = new DatePicker("Week of");
        var today = monday(LocalDate.now());
        var latest = load(today).isEmpty() ? dsl.select(DSL.max(APPOINTMENT.START_TIME)).from(APPOINTMENT).fetchOne().value1() : null;
        LocalDate initial = latest == null ? today : monday(latest.toLocalDate());
        picker.setValue(initial);
        picker.addValueChangeListener(event -> {
            if (event.getValue() != null) display(monday(event.getValue()));
        });
        add(row("dashboard-header",
                new Div(new H1("Appointment load"), new Paragraph("Weekly bookings and scheduled hours across all specialists.")),
                picker), report);
        report.getStyle().set("display", "grid").set("gap", "14px");
        display(initial);
    }

    private List<Appointment> load(LocalDate first) {
        return dsl.select(APPOINTMENT.START_TIME, APPOINTMENT.END_TIME, APPOINTMENT.STATUS).from(APPOINTMENT)
                .where(APPOINTMENT.START_TIME.ge(first.atStartOfDay()), APPOINTMENT.START_TIME.lt(first.plusWeeks(1).atStartOfDay()))
                .fetch(Records.mapping(Appointment::new));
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
        report.add(row("dashboard-summary", metric("Appointments", week.size() - cancelled, "Scheduled, confirmed or completed"),
                metric("Booked hours", String.format(Locale.ROOT, "%.1f", bookedMinutes / 60.0), "Sum of appointment durations"),
                metric("Cancellations", cancelled, "Excluded from booked hours")));
        if (week.isEmpty()) {
            report.add(panel("No appointments", "Choose another week to see its schedule.", new Div()));
            return;
        }
        report.add(row("dashboard-panels",
                panel("Bookings by day", "Appointment count, excluding cancellations",
                        Dashboard.bar("Day", "Appointments", counts, "#43c7a6", false)),
                panel("Scheduled time", "Total hours by appointment start date",
                        Dashboard.bar("Day", "Hours", hours, "#86a2fa", false))));
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

}
