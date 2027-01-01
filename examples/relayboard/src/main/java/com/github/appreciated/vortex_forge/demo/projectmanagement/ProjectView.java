package com.github.appreciated.vortex_forge.demo.projectmanagement;

import com.github.appreciated.vortex_forge.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_forge.core.ui.components.SelectChip;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.MilestoneRecord;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.ProjectRecord;
import com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.tables.records.SprintRecord;
import com.github.appreciated.vortex_forge.demo.projectmanagement.enums.SprintStatus;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.router.QueryParameters;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.jooq.impl.DSL;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.Tables.*;

/** Project overview with live KPIs, active sprint progress, upcoming milestones, and tasks needing attention. */
@CssImport("./vortex-route-header.css")
final class ProjectView extends VerticalLayout {
    record AttentionTask(Integer id, String title, String status, LocalDate dueDate, String assignee) {
    }

    private static final String OPEN = "status:in:todo,in_progress,in_review,blocked";

    private final int projectId;

    ProjectView(ProjectRecord project, DSLContext dsl, boolean canEdit) {
        this.projectId = project.getId();
        setSpacing(true);
        setMaxWidth("1200px");
        setWidthFull();

        // Header row: title + status/priority chips + edit shortcut
        H1 heading = new H1(project.getName());
        heading.addClassName("vortex-route-title");
        HorizontalLayout titleRow = new HorizontalLayout(heading);
        titleRow.setAlignItems(FlexComponent.Alignment.CENTER);
        titleRow.setWidthFull();
        titleRow.getStyle().set("flex-wrap", "wrap");
        if (project.getStatus() != null) {
            titleRow.add(SelectChip.create(this, project.getStatus(), "selects.project-status." + key(project.getStatus())));
        }
        if (project.getPriority() != null) {
            titleRow.add(SelectChip.create(this, project.getPriority(), "selects.priority." + key(project.getPriority())));
        }
        if (canEdit) {
            titleRow.add(editButton());
        }

        add(titleRow);

        String description = project.getDescription();
        if (description != null && !description.isBlank()) {
            Paragraph desc = new Paragraph(description);
            desc.getStyle()
                    .set("margin", "0")
                    .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            add(desc);
        }

        // Single aggregate query for the progress and the KPIs
        LocalDate today = LocalDate.now();
        var counts = dsl.select(
                        DSL.count().as("total"),
                        DSL.count().filterWhere(TASK.STATUS.ne("done")).as("open_tasks"),
                        DSL.count().filterWhere(TASK.STATUS.eq("in_progress")).as("in_progress"),
                        DSL.count().filterWhere(TASK.STATUS.eq("blocked")).as("blocked"),
                        DSL.count().filterWhere(TASK.STATUS.ne("done").and(TASK.DUE_DATE.lt(today))).as("overdue"))
                .from(TASK)
                .where(TASK.PROJECT_ID.eq(projectId))
                .fetchSingle();
        int total = counts.get("total", Integer.class);
        int openTasks = counts.get("open_tasks", Integer.class);
        int inProgress = counts.get("in_progress", Integer.class);
        int blocked = counts.get("blocked", Integer.class);
        int overdue = counts.get("overdue", Integer.class);

        ProgressBar progress = new ProgressBar(0, Math.max(1, total), total - openTasks);
        progress.setMaxWidth("420px");
        progress.getElement().setAttribute("aria-label", getTranslation("route.projects.labels.progress"));
        Span progressLabel = new Span(getTranslation("project.overview.sprint-progress", total - openTasks, total));
        progressLabel.getStyle().set("font-size", "var(--aura-font-size-s, 0.875rem)")
                .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
        VerticalLayout progressBox = new VerticalLayout(progressLabel, progress);
        progressBox.setPadding(false);
        progressBox.setSpacing(false);
        progressBox.getStyle().set("gap", "var(--vaadin-gap-xs, 4px)");
        add(progressBox);

        Div kpiRow = new Div(
                kpiCard(getTranslation("project.overview.open-tasks"), openTasks, LucideIcon.SQUARE_KANBAN, false, OPEN),
                kpiCard(getTranslation("project.overview.in-progress"), inProgress, LucideIcon.PLAY, false, "status:in:in_progress"),
                kpiCard(getTranslation("project.overview.blocked"), blocked, LucideIcon.OCTAGON_ALERT, true, "status:in:blocked"),
                kpiCard(getTranslation("project.overview.overdue"), overdue, LucideIcon.CLOCK_ALERT, true, OPEN, "due_date:when:past")
        );
        kpiRow.setWidthFull();
        kpiRow.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(auto-fit, minmax(180px, 1fr))")
                .set("gap", "var(--vaadin-gap-m, 16px)");
        add(kpiRow);

        // Active (or next planned) sprint card
        add(sprintCard(dsl, today));

        // Two-column detail grid: Upcoming Milestones + Needs Attention
        Div details = new Div(milestonesCard(dsl, today), attentionCard(dsl, today));
        details.setWidthFull();
        details.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(auto-fit, minmax(340px, 1fr))")
                .set("gap", "var(--vaadin-gap-m, 16px)");
        add(details);
    }

    private Button editButton() {
        Button button = new Button(getTranslation("route.projects.edit"), LucideIcon.PENCIL.create(),
                e -> UI.getCurrent().navigate("projects/" + projectId + "/edit"));
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        button.getStyle().set("margin-inline-start", "auto");
        return button;
    }

    private static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private DateTimeFormatter dates() {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(getLocale());
    }

    /** When something should have been finished, in red if that is over. */
    private Span due(LocalDate date, LocalDate today) {
        boolean late = date.isBefore(today);
        Span due = new Span(getTranslation(late ? "project.overview.late" : "project.overview.due", dates().format(date)));
        due.getStyle()
                .set("font-size", "var(--aura-font-size-xs, 0.75rem)")
                .set("color", late ? "var(--aura-red, var(--lumo-error-text-color))"
                        : "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
        return due;
    }

    /** @param filters what the list of tasks shows, in the form its filter bar writes to the URL */
    private Card kpiCard(String label, int value, LucideIcon icon, boolean problem, String... filters) {
        Card card = new Card();
        card.setHeaderPrefix(icon.create());
        card.setTitle(label);
        Span number = new Span(String.valueOf(value));
        number.getStyle()
                .set("font-size", "var(--aura-font-size-xxl, 1.75rem)")
                .set("font-weight", "700")
                .set("font-variant-numeric", "tabular-nums");
        if (problem && value > 0) {
            number.getStyle().set("color", "var(--aura-red, var(--lumo-error-text-color))");
        }
        card.add(number);
        AccessibleClick.makeClickable(card, () -> UI.getCurrent().navigate("projects/" + projectId + "/task-list",
                new QueryParameters(Map.of("f", List.of(filters)))));
        return card;
    }

    private Card sprintCard(DSLContext dsl, LocalDate today) {
        SprintRecord sprint = dsl.selectFrom(SPRINT)
                .where(SPRINT.PROJECT_ID.eq(projectId), SPRINT.STATUS.eq(SprintStatus.ACTIVE))
                .orderBy(SPRINT.START_DATE.asc().nullsLast())
                .limit(1)
                .fetchOne();
        boolean active = sprint != null;
        if (sprint == null) {
            sprint = dsl.selectFrom(SPRINT)
                    .where(SPRINT.PROJECT_ID.eq(projectId), SPRINT.STATUS.eq(SprintStatus.PLANNED))
                    .orderBy(SPRINT.START_DATE.asc().nullsLast())
                    .limit(1)
                    .fetchOne();
        }

        Card card = new Card();
        card.setWidthFull();
        card.setHeaderPrefix(LucideIcon.REPEAT.create());
        if (sprint == null) {
            card.setTitle(getTranslation("project.overview.no-sprint"));
            return card;
        }

        card.setTitle(getTranslation(active ? "project.overview.active-sprint" : "project.overview.next-sprint") + ": " + sprint.getName());
        if (sprint.getStartDate() != null && sprint.getEndDate() != null) {
            card.setSubtitle(new Span(dates().format(sprint.getStartDate()) + " – " + dates().format(sprint.getEndDate())));
            if (sprint.getEndDate().isBefore(today)) {
                card.setHeaderSuffix(due(sprint.getEndDate(), today));
            }
        }

        var counts = dsl.select(
                        DSL.count().as("total"),
                        DSL.count().filterWhere(TASK.STATUS.eq("done")).as("done"))
                .from(TASK)
                .where(TASK.SPRINT_ID.eq(sprint.getId()))
                .fetchOne();
        int total = counts != null ? counts.get("total", Integer.class) : 0;
        int done = counts != null ? counts.get("done", Integer.class) : 0;

        VerticalLayout body = new VerticalLayout();
        body.setPadding(false);
        body.setSpacing(false);
        body.getStyle().set("gap", "var(--vaadin-gap-xs, 6px)");
        if (sprint.getGoal() != null && !sprint.getGoal().isBlank()) {
            Span goal = new Span(sprint.getGoal());
            goal.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            body.add(goal);
        }
        Span summary = new Span(getTranslation("project.overview.sprint-progress", done, total));
        summary.getStyle().set("font-size", "var(--aura-font-size-s, 0.875rem)");
        ProgressBar bar = new ProgressBar(0, Math.max(1, total), done);
        bar.setWidthFull();
        body.add(summary, bar);
        card.add(body);

        Integer sprintId = sprint.getId();
        AccessibleClick.makeClickable(card, () -> UI.getCurrent().navigate("projects/" + projectId + "/sprints/" + sprintId));
        return card;
    }

    private Card milestonesCard(DSLContext dsl, LocalDate today) {
        Card card = new Card();
        card.setHeaderPrefix(LucideIcon.FLAG.create());
        card.setTitle(getTranslation("project.overview.milestones"));

        List<MilestoneRecord> milestones = dsl.selectFrom(MILESTONE)
                .where(MILESTONE.PROJECT_ID.eq(projectId), MILESTONE.STATUS.ne("completed"))
                .orderBy(MILESTONE.DUE_DATE.asc().nullsLast())
                .limit(5)
                .fetch();

        if (milestones.isEmpty()) {
            Span empty = new Span(getTranslation("project.overview.milestones.empty"));
            empty.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            card.add(empty);
            return card;
        }

        VerticalLayout list = new VerticalLayout();
        list.setPadding(false);
        list.setSpacing(false);
        list.getStyle().set("gap", "var(--vaadin-gap-s, 10px)");
        for (MilestoneRecord m : milestones) {
            int pct = Objects.requireNonNullElse(m.getCompletionPercentage(), 0);
            HorizontalLayout header = new HorizontalLayout();
            header.setWidthFull();
            header.setAlignItems(FlexComponent.Alignment.CENTER);
            Span title = new Span(m.getTitle());
            title.getStyle().set("font-weight", "600");
            header.add(title);
            if (m.getDueDate() != null) {
                Span due = due(m.getDueDate(), today);
                due.getStyle().set("margin-inline-start", "auto");
                header.add(due);
            }
            ProgressBar bar = new ProgressBar(0, 100, Math.clamp(pct, 0, 100));
            bar.setWidthFull();
            Div item = new Div(header, bar);
            item.setWidthFull();
            Integer milestoneId = m.getId();
            AccessibleClick.makeClickable(item, () -> UI.getCurrent().navigate("projects/" + projectId + "/milestones/" + milestoneId));
            list.add(item);
        }
        card.add(list);
        return card;
    }

    private Card attentionCard(DSLContext dsl, LocalDate today) {
        Card card = new Card();
        card.setHeaderPrefix(LucideIcon.ALERT_TRIANGLE.create());
        card.setTitle(getTranslation("project.overview.attention"));

        List<AttentionTask> tasks = dsl.select(TASK.ID, TASK.TITLE, TASK.STATUS, TASK.DUE_DATE, USERS.USERNAME)
                .from(TASK)
                .leftJoin(USERS).on(USERS.ID.eq(TASK.ASSIGNEE_ID))
                .where(TASK.PROJECT_ID.eq(projectId),
                        TASK.STATUS.ne("done"),
                        TASK.STATUS.eq("blocked").or(TASK.DUE_DATE.lt(today)))
                .orderBy(TASK.DUE_DATE.asc().nullsLast(), TASK.ID)
                .limit(6)
                .fetch(r -> new AttentionTask(
                        r.get(TASK.ID),
                        r.get(TASK.TITLE),
                        r.get(TASK.STATUS),
                        r.get(TASK.DUE_DATE),
                        r.get(USERS.USERNAME)));

        if (tasks.isEmpty()) {
            Span empty = new Span(getTranslation("project.overview.attention.empty"));
            empty.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            card.add(empty);
            return card;
        }

        DateTimeFormatter fmt = dates();
        Grid<AttentionTask> grid = new Grid<>();
        grid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_WRAP_CELL_CONTENT);
        grid.setAllRowsVisible(true);
        grid.addColumn(AttentionTask::title).setHeader(getTranslation("project.overview.task-title")).setWidth("180px").setFlexGrow(1);
        grid.addColumn(AttentionTask::assignee).setHeader(getTranslation("project.overview.task-assignee")).setAutoWidth(true);
        grid.addComponentColumn(t -> SelectChip.create(this, t.status(), "selects.task-status." + t.status()))
                .setHeader(getTranslation("project.overview.task-status")).setAutoWidth(true);
        grid.addColumn(t -> t.dueDate() != null ? fmt.format(t.dueDate()) : "")
                .setHeader(getTranslation("project.overview.task-due")).setAutoWidth(true);
        grid.setItems(tasks);
        grid.addItemClickListener(e -> UI.getCurrent().navigate("projects/" + projectId + "/tasks/" + e.getItem().id()));
        card.add(grid);
        return card;
    }
}
