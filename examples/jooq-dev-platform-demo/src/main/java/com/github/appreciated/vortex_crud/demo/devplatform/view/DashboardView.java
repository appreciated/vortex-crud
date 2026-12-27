package com.github.appreciated.vortex_crud.demo.devplatform.view;

import com.github.appreciated.vortex_crud.charts.vegalite.Dashboard;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;
import static com.github.appreciated.vortex_crud.charts.vegalite.Dashboard.*;

public class DashboardView extends Div {
    public DashboardView(VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> users,
                         VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> issueStore,
                         VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> prStore,
                         ReflectionService<TableField<?, ?>> fields) {
        addClassName("demo-dashboard");
        add(row("dashboard-header", new Div(new H1("Work overview"),
                new Paragraph("Issues you reported or were assigned, and pull requests you opened."))));
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return;
        var profiles = users.getRecordsFromTableWhereColumnEquals(USERS.USERNAME, auth.getName(), 0, 1);
        if (profiles.isEmpty()) {
            add(new Paragraph("Your account has no local work yet."));
            return;
        }
        var userId = fields.getId(profiles.getFirst());
        var assigned = issueStore.getRecordsFromTableWhereColumnEquals(ISSUE.ASSIGNEE_ID, userId, 0, Integer.MAX_VALUE);
        var authored = issueStore.getRecordsFromTableWhereColumnEquals(ISSUE.AUTHOR_ID, userId, 0, Integer.MAX_VALUE);
        var visibleIssues = new LinkedHashMap<Object, TableRecord<?>>();
        assigned.forEach(row -> visibleIssues.put(fields.getId(row), row));
        authored.forEach(row -> visibleIssues.put(fields.getId(row), row));
        var issues = List.copyOf(visibleIssues.values());
        var requests = prStore.getRecordsFromTableWhereColumnEquals(PULL_REQUEST.AUTHOR_ID, userId, 0, Integer.MAX_VALUE);
        long openIssues = count(issues, fields, ISSUE.STATE, "OPEN");
        long openRequests = count(requests, fields, PULL_REQUEST.STATE, "OPEN");
        long mergedRequests = count(requests, fields, PULL_REQUEST.STATE, "MERGED");

        long underway = count(issues, fields, ISSUE.STATE, "IN_PROGRESS");
        add(row("dashboard-summary", metric("Active issues", openIssues + underway, assigned.size() + " assigned to you"),
                metric("Open pull requests", openRequests, requests.size() + " opened by you"),
                metric("Merged pull requests", mergedRequests, "All repositories")));
        add(row("dashboard-panels",
                panel("My issues", "By state", Dashboard.bar("Issue state", "Issues", List.of(
                        point("Open", openIssues, 0), point("In progress", underway, 1),
                        point("Closed", count(issues, fields, ISSUE.STATE, "CLOSED"), 2)),
                        "#609eff", true)),
                panel("My pull requests", "By review outcome", Dashboard.bar("Pull request state", "Pull requests", List.of(
                        point("Open", openRequests, 0), point("Merged", mergedRequests, 1),
                        point("Closed", count(requests, fields, PULL_REQUEST.STATE, "CLOSED"), 2)),
                        "#44c6e4", true))));
        add(row("dashboard-panels",
                panel("Recent issues", "Open a row to view the issue", grid(issues, fields, ISSUE.TITLE, ISSUE.STATE, ISSUE.REPOSITORY_ID, "issues")),
                panel("Pull requests", "Open a row to view the request", grid(requests, fields, PULL_REQUEST.TITLE,
                        PULL_REQUEST.STATE, PULL_REQUEST.REPOSITORY_ID, "pull-requests"))));
    }

    private static long count(List<TableRecord<?>> rows, ReflectionService<TableField<?, ?>> fields,
                              TableField<?, ?> state, String value) {
        return rows.stream().filter(record -> value.equalsIgnoreCase(fields.getString(record, state))).count();
    }

    private static Map<String, Object> point(String label, long value, int order) {
        return Map.of("label", label, "value", value, "order", order);
    }

    private static Grid<TableRecord<?>> grid(List<TableRecord<?>> rows, ReflectionService<TableField<?, ?>> fields,
                                             TableField<?, ?> title, TableField<?, ?> state,
                                             TableField<?, ?> repository, String route) {
        var grid = new Grid<TableRecord<?>>();
        grid.addColumn(row -> fields.getString(row, title)).setHeader("Title").setFlexGrow(1);
        grid.addColumn(row -> stateLabel(fields.getString(row, state))).setHeader("State").setWidth("110px").setFlexGrow(0);
        grid.setItems(rows.stream().sorted(java.util.Comparator.comparingInt(
                (TableRecord<?> row) -> ((Number) fields.getId(row)).intValue()).reversed()).limit(10).toList());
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
