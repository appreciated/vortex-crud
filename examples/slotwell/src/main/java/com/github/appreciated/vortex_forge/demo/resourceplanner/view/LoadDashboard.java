package com.github.appreciated.vortex_forge.demo.resourceplanner.view;

import com.github.appreciated.vortex_forge.charts.vegalite.Dashboard;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.core.ui.components.SelectChip;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.tabs.TabsVariant;
import io.github.dr0idbot.vlucide.LucideIcon;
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

import static com.github.appreciated.vortex_forge.charts.vegalite.Dashboard.*;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.*;

public class LoadDashboard extends Div {
    record Appointment(Integer personId, LocalDateTime start, LocalDateTime end, String status) {
        boolean cancelled() { return "CANCELLED".equalsIgnoreCase(status); }
        boolean pending() { return "SCHEDULED".equalsIgnoreCase(status); }
    }

    record UpcomingRow(Integer id, LocalDateTime start, String customer, String service, String specialist, String status) {
    }

    record UtilizationRow(Integer personId, String name, String workingHours, long appointments, double bookedHours, long pending) {
    }

    record AbsenceRow(Integer id, Integer personId, String personName, LocalDate firstDay, LocalDate lastDay, String reason) {
    }

    private final Div report = new Div();
    private final Paragraph subtitle = new Paragraph();
    private final DSLContext dsl;
    private final CurrentCompany company;
    private final Integer specialistId;
    private final boolean canViewTeam;
    private boolean personalScope;
    private LocalDate currentWeek;

    public LoadDashboard(DSLContext dsl, CurrentUser currentUser, CurrentCompany company) {
        this.dsl = dsl;
        this.company = company;
        this.specialistId = resolveSpecialistId(dsl, currentUser);
        this.canViewTeam = hasTeamRole(dsl, currentUser) || specialistId == null;
        this.personalScope = specialistId != null && !canViewTeam;
        addClassName("demo-dashboard");
        addClassName("planner");

        var picker = new DatePicker(getTranslation("dashboard.week-of"));
        var today = monday(LocalDate.now());
        var latest = load(today).isEmpty()
                ? dsl.select(DSL.max(APPOINTMENT.START_TIME)).from(APPOINTMENT).where(scopeCondition()).fetchOne().value1()
                : null;
        currentWeek = latest == null ? today : monday(latest.toLocalDate());
        picker.setValue(currentWeek);
        picker.addValueChangeListener(event -> {
            if (event.getValue() != null) {
                currentWeek = monday(event.getValue());
                display(currentWeek);
            }
        });

        HorizontalLayout controls = new HorizontalLayout();
        controls.setAlignItems(FlexComponent.Alignment.END);
        controls.setSpacing(true);
        controls.getStyle().set("flex-wrap", "wrap");

        if (canViewTeam && specialistId != null) {
            Tab teamTab = new Tab(getTranslation("dashboard.scope.team"));
            Tab myTab = new Tab(getTranslation("dashboard.scope.personal"));
            Tabs scopeTabs = new Tabs(teamTab, myTab);
            scopeTabs.addThemeVariants(TabsVariant.LUMO_SMALL);
            scopeTabs.setSelectedTab(personalScope ? myTab : teamTab);
            scopeTabs.addSelectedChangeListener(e -> {
                personalScope = e.getSelectedTab() == myTab;
                updateSubtitle();
                display(currentWeek);
            });
            controls.add(scopeTabs);
        }

        Button calendarBtn = new Button(getTranslation("dashboard.action.appointments"), LucideIcon.CALENDAR.create(),
                e -> UI.getCurrent().navigate("appointments"));
        calendarBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        Button absencesBtn = new Button(getTranslation("dashboard.action.absences"), LucideIcon.CALENDAR_OFF.create(),
                e -> UI.getCurrent().navigate("absences"));
        absencesBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        controls.add(picker, calendarBtn, absencesBtn);

        updateSubtitle();
        add(row("dashboard-header",
                new Div(new H1(getTranslation("dashboard.title")), subtitle),
                controls), report);
        report.getStyle().set("display", "grid").set("gap", "var(--vaadin-gap-m, 16px)");
        display(currentWeek);
    }

    private void updateSubtitle() {
        subtitle.setText(company.current().getName() + " · " + getTranslation(personalScope ? "dashboard.subtitle.personal" : "dashboard.subtitle.team"));
    }

    /** The specialist whose appointments belong to the user, or null if the user has none. */
    public static Integer resolveSpecialistId(DSLContext dsl, CurrentUser currentUser) {
        if (currentUser == null) {
            return null;
        }
        Integer userId = currentUser.id();
        if (userId == null) {
            return null;
        }
        return dsl.select(PERSON.ID)
                .from(PERSON)
                .where(PERSON.USER_ID.eq(userId))
                .limit(1)
                .fetchOne(PERSON.ID);
    }

    private static boolean hasTeamRole(DSLContext dsl, CurrentUser currentUser) {
        if (currentUser == null) {
            return true;
        }
        Integer userId = currentUser.id();
        if (userId == null) {
            return true;
        }
        return dsl.fetchExists(
                dsl.selectOne()
                        .from(USER_ROLES)
                        .join(ROLES).on(ROLES.ID.eq(USER_ROLES.ROLE_ID))
                        .where(USER_ROLES.USER_ID.eq(userId),
                                DSL.lower(ROLES.NAME).in("admin", "manager"))
        );
    }

    private Condition scopeCondition() {
        Condition own = APPOINTMENT.COMPANY_ID.eq(company.id());
        return personalScope && specialistId != null ? own.and(APPOINTMENT.PERSON_ID.eq(specialistId)) : own;
    }

    private List<Appointment> load(LocalDate first) {
        return dsl.select(APPOINTMENT.PERSON_ID, APPOINTMENT.START_TIME, APPOINTMENT.END_TIME, APPOINTMENT.STATUS)
                .from(APPOINTMENT)
                .where(scopeCondition(),
                        APPOINTMENT.START_TIME.ge(first.atStartOfDay()),
                        APPOINTMENT.START_TIME.lt(first.plusWeeks(1).atStartOfDay()))
                .fetch(Records.mapping(Appointment::new));
    }

    private List<AbsenceRow> loadAbsences(LocalDate first) {
        LocalDate last = first.plusDays(6);
        Condition personScope = personalScope && specialistId != null
                ? ABSENCE.PERSON_ID.isNull().or(ABSENCE.PERSON_ID.eq(specialistId))
                : DSL.noCondition();
        return dsl.select(ABSENCE.ID, ABSENCE.PERSON_ID, PERSON.NAME, ABSENCE.FIRST_DAY, ABSENCE.LAST_DAY, ABSENCE.REASON)
                .from(ABSENCE)
                .leftJoin(PERSON).on(PERSON.ID.eq(ABSENCE.PERSON_ID))
                .where(ABSENCE.COMPANY_ID.eq(company.id()), personScope,
                        ABSENCE.FIRST_DAY.le(last),
                        ABSENCE.LAST_DAY.ge(first))
                .orderBy(ABSENCE.FIRST_DAY.asc())
                .limit(20)
                .fetch(Records.mapping(AbsenceRow::new));
    }

    private List<UtilizationRow> loadUtilization(List<Appointment> week) {
        var people = dsl.select(PERSON.ID, PERSON.NAME, PERSON.WORKING_HOURS_START, PERSON.WORKING_HOURS_END)
                .from(PERSON)
                .where(PERSON.COMPANY_ID.eq(company.id()), PERSON.IS_ACTIVE.isTrue())
                .orderBy(PERSON.NAME.asc())
                .fetch();
        List<UtilizationRow> rows = new ArrayList<>();
        for (var p : people) {
            Integer pid = p.get(PERSON.ID);
            var theirs = week.stream().filter(a -> Objects.equals(a.personId(), pid) && !a.cancelled()).toList();
            long minutes = theirs.stream()
                    .filter(a -> Objects.nonNull(a.end()))
                    .mapToLong(a -> Math.max(0, Duration.between(a.start(), a.end()).toMinutes()))
                    .sum();
            long pending = theirs.stream().filter(Appointment::pending).count();
            String start = Objects.toString(p.get(PERSON.WORKING_HOURS_START), "");
            String end = Objects.toString(p.get(PERSON.WORKING_HOURS_END), "");
            String hours = (!start.isBlank() && !end.isBlank()) ? start + " - " + end : "";
            rows.add(new UtilizationRow(pid, p.get(PERSON.NAME), hours, theirs.size(), minutes / 60.0, pending));
        }
        rows.sort((a, b) -> Double.compare(b.bookedHours(), a.bookedHours()));
        return rows;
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
        long pending = week.stream().filter(Appointment::pending).count();

        report.removeAll();
        report.add(row("dashboard-summary",
                metric(getTranslation("dashboard.metric.appointments"), week.size() - cancelled, getTranslation("dashboard.metric.appointments.hint")),
                metric(getTranslation("dashboard.metric.booked-hours"), String.format(Locale.ROOT, "%.1f", bookedMinutes / 60.0), getTranslation("dashboard.metric.booked-hours.hint")),
                metric(getTranslation("dashboard.metric.pending"), pending, getTranslation("dashboard.metric.pending.hint")),
                metric(getTranslation("dashboard.metric.cancellations"), cancelled, getTranslation("dashboard.metric.cancellations.hint"))));

        List<AbsenceRow> absences = loadAbsences(first);
        if (!absences.isEmpty()) {
            long conflicts = countAbsenceConflicts(week, absences);
            Div list = new Div();
            list.getStyle().set("display", "grid").set("gap", "var(--vaadin-gap-xs, 6px)");
            if (conflicts > 0) {
                Span alert = new Span(getTranslation("dashboard.absences.conflicts", conflicts));
                alert.getElement().getThemeList().addAll(List.of("badge", "error", "pill"));
                alert.getStyle().set("width", "fit-content");
                list.add(alert);
            }
            DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("MMM d", getLocale());
            for (AbsenceRow absence : absences) {
                String who = absence.personName() != null ? absence.personName() : getTranslation("dashboard.absences.everyone");
                String dates = absence.firstDay().equals(absence.lastDay())
                        ? dayFmt.format(absence.firstDay())
                        : dayFmt.format(absence.firstDay()) + " - " + dayFmt.format(absence.lastDay());
                Span line = new Span(who + " · " + dates + " · " + absence.reason());
                line.getStyle().set("font-size", "var(--aura-font-size-s, 0.875rem)");
                list.add(line);
            }
            report.add(panel(getTranslation("dashboard.absences.title"), getTranslation("dashboard.absences.hint"), list));
        }

        if (week.isEmpty()) {
            report.add(panel(getTranslation("dashboard.empty.title"), getTranslation("dashboard.empty.hint"), new Div()));
        } else {
            report.add(row("dashboard-panels",
                    panel(getTranslation("dashboard.chart.bookings.title"), getTranslation("dashboard.chart.bookings.hint"),
                            Dashboard.bar("Day", "Appointments", counts, "#43c7a6", false)),
                    panel(getTranslation("dashboard.chart.hours.title"), getTranslation("dashboard.chart.hours.hint"),
                            Dashboard.bar("Day", "Hours", hours, "#86a2fa", false))));
        }

        if (!personalScope) {
            List<UtilizationRow> utilization = loadUtilization(week);
            if (!utilization.isEmpty()) {
                Grid<UtilizationRow> utilGrid = new Grid<>();
                utilGrid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER);
                if (utilization.size() <= 20) {
                    utilGrid.setAllRowsVisible(true);
                } else {
                    utilGrid.setHeight("600px");
                }
                utilGrid.addColumn(UtilizationRow::name).setHeader(getTranslation("dashboard.utilization.specialist")).setFlexGrow(1);
                utilGrid.addColumn(UtilizationRow::workingHours).setHeader(getTranslation("dashboard.utilization.hours")).setAutoWidth(true);
                utilGrid.addColumn(UtilizationRow::appointments).setHeader(getTranslation("dashboard.utilization.appointments")).setTextAlign(ColumnTextAlign.END).setAutoWidth(true);
                utilGrid.addColumn(r -> String.format(Locale.ROOT, "%.1f", r.bookedHours())).setHeader(getTranslation("dashboard.utilization.booked")).setTextAlign(ColumnTextAlign.END).setAutoWidth(true);
                utilGrid.addColumn(UtilizationRow::pending).setHeader(getTranslation("dashboard.utilization.pending")).setTextAlign(ColumnTextAlign.END).setAutoWidth(true);
                utilGrid.setItems(utilization);
                utilGrid.addItemClickListener(e -> UI.getCurrent().navigate("persons/" + e.getItem().personId()));
                report.add(panel(getTranslation("dashboard.utilization.title"), getTranslation("dashboard.utilization.hint"), utilGrid));
            }
        }

        List<UpcomingRow> upcoming = loadUpcoming(first);
        String upcomingTitle = getTranslation(personalScope ? "dashboard.upcoming.title.personal" : "dashboard.upcoming.title.team");
        if (upcoming.isEmpty()) {
            report.add(panel(upcomingTitle, getTranslation("dashboard.upcoming.empty"), new Div()));
        } else {
            DateTimeFormatter dt = DateTimeFormatter.ofPattern("EEE, MMM d · HH:mm", getLocale());
            Grid<UpcomingRow> grid = new Grid<>();
            grid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER);
            grid.setAllRowsVisible(true);
            grid.addColumn(r -> r.start() != null ? dt.format(r.start()) : "").setHeader(getTranslation("dashboard.upcoming.time")).setAutoWidth(true);
            grid.addColumn(r -> Objects.toString(r.customer(), "")).setHeader(getTranslation("dashboard.upcoming.customer")).setFlexGrow(1);
            grid.addColumn(r -> Objects.toString(r.service(), "")).setHeader(getTranslation("dashboard.upcoming.service")).setAutoWidth(true);
            if (!personalScope) {
                grid.addColumn(r -> Objects.toString(r.specialist(), "")).setHeader(getTranslation("dashboard.upcoming.specialist")).setAutoWidth(true);
            }
            grid.addComponentColumn(r -> SelectChip.create(this, r.status(), null, null)).setHeader(getTranslation("dashboard.upcoming.status")).setAutoWidth(true);
            grid.setItems(upcoming);
            grid.addItemClickListener(e -> UI.getCurrent().navigate("appointments/" + e.getItem().id()));
            report.add(panel(upcomingTitle, getTranslation("dashboard.upcoming.hint"), grid));
        }
    }

    private static long countAbsenceConflicts(List<Appointment> week, List<AbsenceRow> absences) {
        return week.stream()
                .filter(a -> !a.cancelled() && a.start() != null)
                .filter(a -> {
                    LocalDate day = a.start().toLocalDate();
                    return absences.stream().anyMatch(ab ->
                            !day.isBefore(ab.firstDay()) && !day.isAfter(ab.lastDay())
                                    && (ab.personId() == null || Objects.equals(ab.personId(), a.personId())));
                })
                .count();
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
