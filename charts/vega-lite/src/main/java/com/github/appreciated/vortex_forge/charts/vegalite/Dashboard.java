package com.github.appreciated.vortex_forge.charts.vegalite;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

import java.util.List;
import java.util.Map;

public final class Dashboard {
    private Dashboard() {}

    public static Div row(String className, Component... components) {
        var row = new Div(components);
        row.addClassName(className);
        return row;
    }

    public static Div metric(String label, Object value, String detail) {
        return row("dashboard-metric", new Span(label), new H2(value.toString()), new Paragraph(detail));
    }

    public static Div panel(String title, String subtitle, Component content) {
        return row("dashboard-panel", new H2(title), new Paragraph(subtitle), content);
    }

    public static Component bar(String label, String units, List<Map<String, Object>> rows,
                                String color, boolean horizontal) {
        double maximum = rows.stream().mapToDouble(point -> ((Number) point.get("value")).doubleValue()).max().orElse(0);
        if (maximum == 0) {
            var empty = new Paragraph();
            empty.setText(empty.getTranslation("charts.no-data"));
            return row("dashboard-empty", empty);
        }
        var axis = units.equals("Hours")
                ? Map.of("format", "~f")
                : Map.of("format", "d", "tickMinStep", 1, "tickCount", Math.min(5, (int) maximum + 1));
        var category = Map.of("field", "label", "type", "nominal", "title", "", "sort",
                horizontal ? "-x" : Map.of("field", "order"), "axis", Map.of("labelAngle", 0));
        var value = Map.of("field", "value", "type", "quantitative", "title", "",
                "axis", axis);
        int height = horizontal ? Math.max(96, rows.size() * 32 + 28) : 185;
        return new VegaLiteChart(label, Map.of(
                "height", height,
                "data", Map.of("values", rows),
                "mark", Map.of("type", "bar", "cornerRadiusEnd", 5, "color", color, "size", 20),
                "encoding", Map.of("x", horizontal ? value : category, "y", horizontal ? category : value,
                        "tooltip", List.of(Map.of("field", "label", "type", "nominal", "title", label),
                                Map.of("field", "value", "type", "quantitative", "title", units, "format", "~g")))));
    }
}
