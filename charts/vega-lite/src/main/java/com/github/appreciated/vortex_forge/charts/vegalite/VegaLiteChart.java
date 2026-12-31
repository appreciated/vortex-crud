package com.github.appreciated.vortex_forge.charts.vegalite;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/** Displays a locally bundled Vega-Lite spec using inline data from the demo. */
@Tag("demo-vega-chart")
@JsModule("./demo-vega-chart.js")
@CssImport("./demo-charts.css")
@NpmPackage(value = "vega", version = "5.33.0")
@NpmPackage(value = "vega-lite", version = "5.23.0")
@NpmPackage(value = "vega-embed", version = "6.29.0")
public final class VegaLiteChart extends Component {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    public VegaLiteChart(String description, Map<String, ?> spec) {
        var config = new LinkedHashMap<String, Object>();
        config.put("width", "container");
        config.put("height", 218);
        config.put("autosize", Map.of("type", "fit", "contains", "padding"));
        config.putAll(spec);
        config.put("description", description);
        getElement().setAttribute("spec", JSON.writeValueAsString(config));
    }
}
