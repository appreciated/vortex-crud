package com.github.appreciated.vortex_crud.demo.projectmanagement;

import com.github.appreciated.vortex_crud.demo.projectmanagement.jooq.tables.records.ProjectRecord;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import io.github.dr0idbot.vlucide.LucideIcon;

import java.util.Objects;

import static io.github.dr0idbot.vlucide.LucideIcon.*;

/** Leads to everything that belongs to a project. */
final class ProjectView extends VerticalLayout {
    private final int projectId;

    ProjectView(ProjectRecord project) {
        projectId = project.getId();
        int percent = Objects.requireNonNullElse(project.getProgressPercentage(), 0);
        var progress = new ProgressBar(0, 100, Math.clamp(percent, 0, 100));
        progress.setMaxWidth("400px");
        progress.getElement().setAttribute("aria-label", getTranslation("route.projects.labels.progress"));
        var pages = new FlexLayout(
                page("tasks", "route.tasks.title", SQUARE_KANBAN),
                page("story-map", "route.story-map.title", LAYOUT_GRID),
                page("task-tree", "route.task-tree.title", LIST_TREE),
                page("sprints", "route.sprints.title", REPEAT),
                page("milestones", "route.milestones.title", FLAG),
                page("edit", "route.projects.edit", PENCIL));
        pages.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        pages.getStyle().setGap("var(--vaadin-gap-m)");
        add(new H2(project.getName()), new Paragraph(Objects.requireNonNullElse(project.getDescription(), "")),
                new Span(getTranslation("route.projects.labels.progress") + ": " + percent), progress, pages);
    }

    private Anchor page(String path, String title, LucideIcon icon) {
        var card = new Card();
        card.setHeaderPrefix(icon.create());
        card.setTitle(getTranslation(title));
        card.setWidth("220px");
        return new Anchor("projects/" + projectId + "/" + path, card);
    }
}
