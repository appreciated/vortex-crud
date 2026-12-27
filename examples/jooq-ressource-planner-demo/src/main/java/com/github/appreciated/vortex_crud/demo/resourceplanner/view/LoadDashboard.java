package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.github.appreciated.vortex_crud.charts.vegalite.Dashboard;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import org.jooq.TableField;
import org.jooq.TableRecord;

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
import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.APPOINTMENT;

public class LoadDashboard extends Div {
    record Appointment(LocalDateTime start, LocalDateTime end, String status) {
        boolean cancelled() { return "CANCELLED".equalsIgnoreCase(status); }
    }

    private final Div report = new Div();
    private final VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> appointments;
    private final ReflectionService<TableField<?, ?>> fields;

    public LoadDashboard(VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> appointments,
                         ReflectionService<TableField<?, ?>> fields) {
        this.appointments = appointments;
        this.fields = fields;
        addClassName("demo-dashboard");
        addClassName("planner");
        var picker = new DatePicker("Week of");
        var today = monday(LocalDate.now());
        var data = load();
        LocalDate initial = data.stream().anyMatch(a -> inWeek(a, today)) ? today :
                data.stream().map(a -> a.start().toLocalDate()).max(LocalDate::compareTo).map(LoadDashboard::monday).orElse(today);
        picker.setValue(initial);
        picker.addValueChangeListener(event -> {
            if (event.getValue() != null) display(monday(event.getValue()), load());
        });
        add(row("dashboard-header",
                new Div(new H1("Appointment load"), new Paragraph("Weekly bookings and scheduled hours across all specialists.")),
                picker), report);
        report.getStyle().set("display", "grid").set("gap", "14px");
        display(initial, data);
    }

    private List<Appointment> load() {
        return appointments.getRecordsFromTable(0, Integer.MAX_VALUE).stream().map(record -> new Appointment(
                (LocalDateTime) fields.getValue(record, APPOINTMENT.START_TIME),
                (LocalDateTime) fields.getValue(record, APPOINTMENT.END_TIME),
                fields.getString(record, APPOINTMENT.STATUS))).filter(a -> a.start() != null).toList();
    }

    private void display(LocalDate first, List<Appointment> data) {
        var week = data.stream().filter(a -> inWeek(a, first)).toList();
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

    private static boolean inWeek(Appointment appointment, LocalDate first) {
        var day = appointment.start().toLocalDate();
        return !day.isBefore(first) && day.isBefore(first.plusDays(7));
    }
}
