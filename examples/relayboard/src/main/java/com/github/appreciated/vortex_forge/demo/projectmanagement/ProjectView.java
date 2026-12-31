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
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.jooq.impl.DSL;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

import static com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.Tables.*;

/** Project overview with live KPIs, active sprint progress, upcoming milestones, and tasks needing attention. */
@CssImport("./vortex-route-header.css")
final class ProjectView extends VerticalLayout {
    record AttentionTask(Integer id, String title, String status, String priority, LocalDate dueDate) {
    }

    private final int projectId;

    ProjectView(ProjectRecord project, DSLContext dsl) {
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
            titleRow.add(SelectChip.create(this, project.getStatus(), null, null));
        }
        if (project.getPriority() != null) {
            titleRow.add(SelectChip.create(this, project.getPriority(), null, null));
        }
        Button editBtn = new Button(getTranslation("route.projects.edit"), LucideIcon.PENCIL.create(),
                e -> UI.getCurrent().navigate("projects/" + projectId + "/edit"));
        editBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        editBtn.getStyle().set("margin-inline-start", "auto");
        titleRow.add(editBtn);

        add(titleRow);

        String description = project.getDescription();
        if (description != null && !description.isBlank()) {
            Paragraph desc = new Paragraph(description);
            desc.getStyle()
                    .set("margin", "0")
                    .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            add(desc);
        }

        int percent = Objects.requireNonNullElse(project.getProgressPercentage(), 0);
        ProgressBar progress = new ProgressBar(0, 100, Math.clamp(percent, 0, 100));
        progress.setMaxWidth("420px");
        progress.getElement().setAttribute("aria-label", getTranslation("route.projects.labels.progress"));
        Span progressLabel = new Span(getTranslation("route.projects.labels.progress") + ": " + percent + "%");
        progressLabel.getStyle().set("font-size", "var(--aura-font-size-s, 0.875rem)")
                .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
        VerticalLayout progressBox = new VerticalLayout(progressLabel, progress);
        progressBox.setPadding(false);
        progressBox.setSpacing(false);
        progressBox.getStyle().set("gap", "var(--vaadin-gap-xs, 4px)");
        add(progressBox);

        // Single aggregate query for task KPIs
        LocalDate today = LocalDate.now();
        var kpis = dsl.select(
                        DSL.count().filterWhere(TASK.STATUS.ne("done")).as("open_tasks"),
                        DSL.count().filterWhere(TASK.STATUS.eq("in_progress")).as("in_progress"),
                        DSL.count().filterWhere(TASK.STATUS.eq("blocked")).as("blocked"),
                        DSL.count().filterWhere(TASK.STATUS.ne("done").and(TASK.DUE_DATE.lt(today))).as("overdue"))
                .from(TASK)
                .where(TASK.PROJECT_ID.eq(projectId))
                .fetchOne();

        int openTasks = kpis != null ? kpis.get("open_tasks", Integer.class) : 0;
        int inProgress = kpis != null ? kpis.get("in_progress", Integer.class) : 0;
        int blocked = kpis != null ? kpis.get("blocked", Integer.class) : 0;
        int overdue = kpis != null ? kpis.get("overdue", Integer.class) : 0;

        Div kpiRow = new Div(
                kpiCard(getTranslation("project.overview.open-tasks"), openTasks, LucideIcon.SQUARE_KANBAN, "projects/" + projectId + "/tasks", null),
                kpiCard(getTranslation("project.overview.in-progress"), inProgress, LucideIcon.PLAY, "projects/" + projectId + "/tasks", null),
                kpiCard(getTranslation("project.overview.blocked"), blocked, LucideIcon.OCTAGON_ALERT, "projects/" + projectId + "/tasks", blocked > 0 ? "error" : null),
                kpiCard(getTranslation("project.overview.overdue"), overdue, LucideIcon.CLOCK_ALERT, "projects/" + projectId + "/tasks", overdue > 0 ? "error" : null)
        );
        kpiRow.setWidthFull();
        kpiRow.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(auto-fit, minmax(180px, 1fr))")
                .set("gap", "var(--vaadin-gap-m, 16px)");
        add(kpiRow);

        // Active (or next planned) sprint card
        add(sprintCard(dsl));

        // Two-column detail grid: Upcoming Milestones + Needs Attention
        Div details = new Div(milestonesCard(dsl), attentionCard(dsl, today));
        details.setWidthFull();
        details.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(auto-fit, minmax(340px, 1fr))")
                .set("gap", "var(--vaadin-gap-m, 16px)");
        add(details);
    }

    private Card kpiCard(String label, int value, LucideIcon icon, String targetRoute, String tone) {
        Card card = new Card();
        card.setHeaderPrefix(icon.create());
        card.setTitle(label);
        Span number = new Span(String.valueOf(value));
        number.getStyle()
                .set("font-size", "var(--aura-font-size-xxl, 1.75rem)")
                .set("font-weight", "700")
                .set("font-variant-numeric", "tabular-nums");
        if ("error".equals(tone)) {
            number.getStyle().set("color", "var(--aura-red, var(--lumo-error-text-color))");
        }
        card.add(number);
        AccessibleClick.makeClickable(card, () -> UI.getCurrent().navigate(targetRoute));
        return card;
    }

    private Card sprintCard(DSLContext dsl) {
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
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM d", getLocale());
            card.setSubtitle(new Span(fmt.format(sprint.getStartDate()) + " - " + fmt.format(sprint.getEndDate())));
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

    private Card milestonesCard(DSLContext dsl) {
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

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM d, yyyy", getLocale());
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
                Span due = new Span(getTranslation("project.overview.due", fmt.format(m.getDueDate())));
                due.getStyle()
                        .set("margin-inline-start", "auto")
                        .set("font-size", "var(--aura-font-size-xs, 0.75rem)")
                        .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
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

        List<AttentionTask> tasks = dsl.select(TASK.ID, TASK.TITLE, TASK.STATUS, TASK.PRIORITY, TASK.DUE_DATE)
                .from(TASK)
                .where(TASK.PROJECT_ID.eq(projectId),
                        TASK.STATUS.ne("done"),
                        TASK.STATUS.eq("blocked").or(TASK.DUE_DATE.lt(today)))
                .orderBy(DSL.when(TASK.STATUS.eq("blocked"), 0).otherwise(1).asc(),
                        TASK.DUE_DATE.asc().nullsLast())
                .limit(6)
                .fetch(r -> new AttentionTask(
                        r.get(TASK.ID),
                        r.get(TASK.TITLE),
                        r.get(TASK.STATUS),
                        r.get(TASK.PRIORITY) != null ? r.get(TASK.PRIORITY).toString() : null,
                        r.get(TASK.DUE_DATE)));

        if (tasks.isEmpty()) {
            Span empty = new Span(getTranslation("project.overview.attention.empty"));
            empty.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            card.add(empty);
            return card;
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM d", getLocale());
        Grid<AttentionTask> grid = new Grid<>();
        grid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER);
        grid.setAllRowsVisible(true);
        grid.addColumn(AttentionTask::title).setHeader(getTranslation("project.overview.task-title")).setFlexGrow(1);
        grid.addComponentColumn(t -> SelectChip.create(this, t.status(), null, null))
                .setHeader(getTranslation("project.overview.task-status")).setAutoWidth(true);
        grid.addColumn(t -> t.dueDate() != null ? fmt.format(t.dueDate()) : "")
                .setHeader(getTranslation("project.overview.task-due")).setAutoWidth(true);
        grid.setItems(tasks);
        grid.addItemClickListener(e -> UI.getCurrent().navigate("projects/" + projectId + "/tasks/" + e.getItem().id()));
        card.add(grid);
        return card;
    }
}
