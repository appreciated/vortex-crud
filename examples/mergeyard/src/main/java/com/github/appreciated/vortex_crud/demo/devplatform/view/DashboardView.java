package com.github.appreciated.vortex_crud.demo.devplatform.view;

import com.github.appreciated.vortex_crud.charts.vegalite.Dashboard;
import com.github.appreciated.vortex_crud.demo.devplatform.security.RepositoryAccess;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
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

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;
import static com.github.appreciated.vortex_crud.charts.vegalite.Dashboard.*;

public class DashboardView extends Div {
    private static final int RECENT = 10;

    public DashboardView(Integer userId,
                         DSLContext dsl,
                         ReflectionService<TableField<?, ?>> fields) {
        addClassName("demo-dashboard");
        add(row("dashboard-header", new Div(new H1("Work overview"),
                new Paragraph("Issues you reported or were assigned, and pull requests you opened."))));
        if (userId == null) {
            add(new Paragraph("Your account has no local work yet."));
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
        add(row("dashboard-summary", metric("Active issues", openIssues + underway, assigned + " assigned to you"),
                metric("Open pull requests", openRequests, requests.values().stream().mapToInt(Integer::intValue).sum() + " opened by you"),
                metric("Merged pull requests", mergedRequests, "All repositories")));
        add(row("dashboard-panels",
                panel("My issues", "By state", Dashboard.bar("Issue state", "Issues", List.of(
                        point("Open", openIssues, 0), point("In progress", underway, 1),
                        point("Closed", issues.getOrDefault("CLOSED", 0), 2)),
                        "#609eff", true)),
                panel("My pull requests", "By review outcome", Dashboard.bar("Pull request state", "Pull requests", List.of(
                        point("Open", openRequests, 0), point("Merged", mergedRequests, 1),
                        point("Closed", requests.getOrDefault("CLOSED", 0), 2)),
                        "#44c6e4", true))));
        add(row("dashboard-panels",
                panel("Recent issues", "Open a row to view the issue", grid(dsl.selectFrom(ISSUE).where(myIssues).orderBy(ISSUE.ID.desc()).limit(RECENT).fetch(), fields, ISSUE.TITLE, ISSUE.STATE, ISSUE.REPOSITORY_ID, "issues")),
                panel("Pull requests", "Open a row to view the request", grid(dsl.selectFrom(PULL_REQUEST).where(myRequests).orderBy(PULL_REQUEST.ID.desc()).limit(RECENT).fetch(), fields, PULL_REQUEST.TITLE,
                        PULL_REQUEST.STATE, PULL_REQUEST.REPOSITORY_ID, "pull-requests"))));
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

    private static Grid<TableRecord<?>> grid(List<? extends TableRecord<?>> rows, ReflectionService<TableField<?, ?>> fields,
                                             TableField<?, ?> title, TableField<?, ?> state,
                                             TableField<?, ?> repository, String route) {
        var grid = new Grid<TableRecord<?>>();
        grid.addColumn(row -> fields.getString(row, title)).setHeader("Title").setFlexGrow(1);
        grid.addColumn(row -> stateLabel(fields.getString(row, state))).setHeader("State").setWidth("110px").setFlexGrow(0);
        grid.setItems(List.copyOf(rows));
        grid.setAllRowsVisible(true);
        grid.addItemClickListener(event -> {
            var record = event.getItem();
            var repositoryId = Objects.toString(fields.getValue(record, repository));
            UI.getCurrent().navigate("repositories/" + repositoryId + "/" + route + "/" + fields.getId(record) + "/edit");
        });
        return grid;
    }

    private static String stateLabel(String state) {
        if (state == null || state.isBlank()) return "Unknown";
        String label = state.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(label.charAt(0)) + label.substring(1);
    }
}
