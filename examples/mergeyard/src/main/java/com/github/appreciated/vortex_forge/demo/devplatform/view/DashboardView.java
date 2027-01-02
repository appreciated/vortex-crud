package com.github.appreciated.vortex_forge.demo.devplatform.view;

import com.github.appreciated.vortex_forge.charts.vegalite.Dashboard;
import com.github.appreciated.vortex_forge.demo.devplatform.security.RepositoryAccess;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.DSL;

import java.util.List;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.*;
import static com.github.appreciated.vortex_forge.charts.vegalite.Dashboard.*;

public class DashboardView extends Div {
    private static final int RECENT = 10;

    public DashboardView(Integer userId,
                         DSLContext dsl,
                         ReflectionService<TableField<?, ?>> fields) {
        addClassName("demo-dashboard");
        add(row("dashboard-header", new Div(new H1(getTranslation("dashboard.overview")),
                new Paragraph(getTranslation("dashboard.overview-hint")))));
        if (userId == null) {
            add(new Paragraph(getTranslation("dashboard.no-account")));
            return;
        }
        var visibleIssue = RepositoryAccess.inVisibleRepository(ISSUE.REPOSITORY_ID);
        var myIssues = ISSUE.ASSIGNEE_ID.eq(userId).or(ISSUE.AUTHOR_ID.eq(userId)).and(visibleIssue);
        var myRequests = PULL_REQUEST.AUTHOR_ID.eq(userId).and(RepositoryAccess.inVisibleRepository(PULL_REQUEST.REPOSITORY_ID));
        int assigned = dsl.fetchCount(ISSUE, ISSUE.ASSIGNEE_ID.eq(userId).and(visibleIssue));
        var issues = countByState(dsl, ISSUE.STATE, myIssues);
        var requests = countByState(dsl, PULL_REQUEST.STATE, myRequests);
        int openIssues = issues.getOrDefault("OPEN", 0);
        int underway = issues.getOrDefault("IN_PROGRESS", 0);
        int openRequests = requests.getOrDefault("OPEN", 0);
        int mergedRequests = requests.getOrDefault("MERGED", 0);
        add(row("dashboard-summary", metric(getTranslation("dashboard.active-issues"), openIssues + underway, getTranslation("dashboard.assigned", assigned)),
                metric(getTranslation("dashboard.open-pull-requests"), openRequests, getTranslation("dashboard.opened", requests.values().stream().mapToInt(Integer::intValue).sum())),
                metric(getTranslation("dashboard.merged-pull-requests"), mergedRequests, getTranslation("dashboard.all-repositories"))));
        add(row("dashboard-panels",
                panel(getTranslation("route.my-issues.title"), getTranslation("dashboard.by-state"), Dashboard.bar(getTranslation("route.issues.labels.state"), getTranslation("route.issues.title"), List.of(
                        point(getTranslation("selects.issue-state.open"), openIssues, 0), point(getTranslation("selects.issue-state.in_progress"), underway, 1),
                        point(getTranslation("selects.issue-state.closed"), issues.getOrDefault("CLOSED", 0), 2)),
                        "#609eff", true)),
                panel(getTranslation("route.my-pull-requests.title"), getTranslation("dashboard.by-outcome"), Dashboard.bar(getTranslation("route.pull-requests.labels.state"), getTranslation("route.pull-requests.title"), List.of(
                        point(getTranslation("selects.pull-request-state.open"), openRequests, 0), point(getTranslation("selects.pull-request-state.merged"), mergedRequests, 1),
                        point(getTranslation("selects.pull-request-state.closed"), requests.getOrDefault("CLOSED", 0), 2)),
                        "#44c6e4", true))));
        var visibleRequests = RepositoryAccess.inVisibleRepository(PULL_REQUEST.REPOSITORY_ID);
        var waitingForReview = PULL_REQUEST.STATE.eq(com.github.appreciated.vortex_forge.demo.devplatform.enums.PullRequestState.OPEN)
                .and(PULL_REQUEST.AUTHOR_ID.ne(userId))
                .and(PULL_REQUEST.IS_DRAFT.isNull().or(PULL_REQUEST.IS_DRAFT.eq(0)))
                .and(visibleRequests);
        add(row("dashboard-panels",
                panel(getTranslation("dashboard.recent-issues"), getTranslation("dashboard.open-row"), grid(dsl.selectFrom(ISSUE).where(myIssues).orderBy(ISSUE.ID.desc()).limit(RECENT).fetch(), fields, ISSUE.TITLE, ISSUE.STATE, ISSUE.REPOSITORY_ID, "issues", "issue-state")),
                panel(getTranslation("route.pull-requests.title"), getTranslation("dashboard.open-row"), grid(dsl.selectFrom(PULL_REQUEST).where(myRequests).orderBy(PULL_REQUEST.ID.desc()).limit(RECENT).fetch(), fields, PULL_REQUEST.TITLE,
                        PULL_REQUEST.STATE, PULL_REQUEST.REPOSITORY_ID, "pull-requests", "pull-request-state"))));
        var toReview = dsl.selectFrom(PULL_REQUEST).where(waitingForReview).orderBy(PULL_REQUEST.ID.desc()).limit(RECENT).fetch();
        if (!toReview.isEmpty()) {
            add(row("dashboard-panels",
                    panel(getTranslation("dashboard.waiting-for-review"), getTranslation("dashboard.open-row"),
                            grid(toReview, fields, PULL_REQUEST.TITLE, PULL_REQUEST.STATE, PULL_REQUEST.REPOSITORY_ID, "pull-requests", "pull-request-state"))));
        }
    }

    private static Map<String, Integer> countByState(DSLContext dsl, TableField<?, ?> state, Condition condition) {
        var counts = new HashMap<String, Integer>();
        dsl.select(state, DSL.count()).from(state.getTable()).where(condition).groupBy(state)
                .forEach(row -> counts.merge(String.valueOf(row.value1()).toUpperCase(Locale.ROOT), row.value2(), Integer::sum));
        return counts;
    }

    private static Map<String, Object> point(String label, long value, int order) {
        return Map.of("label", label, "value", value, "order", order);
    }

    private Grid<TableRecord<?>> grid(List<? extends TableRecord<?>> rows, ReflectionService<TableField<?, ?>> fields,
                                             TableField<?, ?> title, TableField<?, ?> state,
                                             TableField<?, ?> repository, String route, String states) {
        var grid = new Grid<TableRecord<?>>();
        grid.addColumn(row -> fields.getString(row, title)).setHeader(getTranslation("route.issues.labels.title")).setFlexGrow(1);
        grid.addColumn(row -> getTranslation("selects." + states + "." + fields.getString(row, state).toLowerCase(Locale.ROOT))).setHeader(getTranslation("route.issues.labels.state")).setWidth("110px").setFlexGrow(0);
        grid.setItems(List.copyOf(rows));
        grid.setAllRowsVisible(true);
        grid.addItemClickListener(event -> {
            var record = event.getItem();
            var repositoryId = Objects.toString(fields.getValue(record, repository));
            UI.getCurrent().navigate("repositories/" + repositoryId + "/" + route + "/" + fields.getId(record));
        });
        return grid;
    }
}
