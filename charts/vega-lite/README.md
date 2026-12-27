# Vega-Lite charts

The `:charts:vega-lite` module provides a Vaadin component that embeds [Vega-Lite charts](https://vega.github.io/vega-lite/) and follows the current light or dark theme. The browser bundle includes pinned Vega dependencies.

## Add a chart

In an application module in this repository, add `implementation(project(":charts:vega-lite"))` and keep `vaadin { optimizeBundle = false }` for dynamic routes.

```java
var chart = new VegaLiteChart("Open issues by priority", Map.of(
    "data", Map.of("values", List.of(
        Map.of("priority", "High", "count", 5),
        Map.of("priority", "Normal", "count", 12))),
    "mark", "bar",
    "encoding", Map.of(
        "x", Map.of("field", "priority", "type", "nominal"),
        "y", Map.of("field", "count", "type", "quantitative"))));
add(chart);
```

Specs are supplied by application code. Fetch the data through configured Vortex CRUD data stores and pass only the rows or aggregates the current viewer may see. The renderer accepts standard Vega-Lite specifications and uses a responsive width by default. Give the component a container with a determined width. `Dashboard` supplies optional chart panels, totals and simple bar charts.

- [Mergeyard](../../examples/jooq-dev-platform-demo/README.md) shows how to combine charts with navigable work lists.
- [Slotwell](../../examples/jooq-ressource-planner-demo/README.md) refreshes both charts and totals when the selected week changes.
