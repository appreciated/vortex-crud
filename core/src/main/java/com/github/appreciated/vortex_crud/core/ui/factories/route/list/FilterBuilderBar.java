package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.ComparisonRouteFilter.Operator;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Visual filter builder bar for {@link List} views supporting field-specific operators
 * ({@code =}, {@code !=}, {@code contains}, {@code >}, {@code <}), removable filter chips,
 * and URL query-parameter sync for shareable filtered views.
 */
final class FilterBuilderBar<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private record Rule<FieldType>(FieldType field, String label, String techName, Operator operator, String value) {
        ComparisonRouteFilter<FieldType> toFilter() {
            return new ComparisonRouteFilter<>(field, operator, value);
        }
    }

    private final List<Rule<FieldType>> rules = new ArrayList<>();
    private final Div chips = new Div();
    private final Button clearAll;
    private final Consumer<List<RouteFilter<FieldType>>> onChange;

    FilterBuilderBar(ListRoute<ModelClass, FieldType, RepositoryType> route,
                     VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                     Consumer<List<RouteFilter<FieldType>>> onChange) {
        this.onChange = onChange;
        setPadding(false);
        setSpacing(false);
        setWidthFull();
        getStyle().set("gap", "var(--vaadin-gap-xs, 8px)");

        Map<FieldType, String> labels = new LinkedHashMap<>();
        Map<FieldType, String> techNames = new LinkedHashMap<>();
        for (InternalFormElement<FieldType> col : route.columns()) {
            labels.put(col.field(), getTranslation(col.label()));
            techNames.put(col.field(), context.fieldNameResolver().getKeyForFieldType(col.field()));
        }

        ComboBox<FieldType> fieldBox = new ComboBox<>();
        fieldBox.setPlaceholder(getTranslation("list.filter.field"));
        fieldBox.setItems(labels.keySet());
        fieldBox.setItemLabelGenerator(f -> labels.getOrDefault(f, ""));
        fieldBox.addThemeName("small");
        fieldBox.setWidth("180px");
        if (!labels.isEmpty()) {
            fieldBox.setValue(labels.keySet().iterator().next());
        }

        ComboBox<Operator> opBox = new ComboBox<>();
        opBox.setPlaceholder(getTranslation("list.filter.operator"));
        opBox.setItems(Operator.values());
        opBox.setItemLabelGenerator(FilterBuilderBar::operatorSymbol);
        opBox.setValue(Operator.CONTAINS);
        opBox.addThemeName("small");
        opBox.setWidth("120px");

        TextField valueField = new TextField();
        valueField.setPlaceholder(getTranslation("list.filter.value"));
        valueField.addThemeName("small");
        valueField.setWidth("200px");

        Runnable addRule = () -> {
            FieldType f = fieldBox.getValue();
            Operator op = opBox.getValue();
            String val = valueField.getValue() != null ? valueField.getValue().trim() : "";
            if (f == null || op == null || val.isEmpty()) {
                return;
            }
            rules.add(new Rule<>(f, labels.getOrDefault(f, ""), techNames.getOrDefault(f, ""), op, val));
            valueField.clear();
            sync();
        };

        valueField.addKeyDownListener(Key.ENTER, e -> addRule.run());

        Button addBtn = new Button(getTranslation("list.filter.add"), e -> addRule.run());
        addBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);

        clearAll = new Button(getTranslation("list.clear-filters"), e -> {
            rules.clear();
            sync();
        });
        clearAll.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        clearAll.setVisible(false);

        HorizontalLayout controls = new HorizontalLayout(fieldBox, opBox, valueField, addBtn, clearAll);
        controls.setAlignItems(FlexComponent.Alignment.CENTER);
        controls.getStyle().set("flex-wrap", "wrap");

        chips.getStyle()
                .set("display", "flex")
                .set("flex-wrap", "wrap")
                .set("gap", "6px");

        add(controls, chips);
    }

    private void sync() {
        chips.removeAll();
        for (int i = 0; i < rules.size(); i++) {
            Rule<FieldType> rule = rules.get(i);
            int idx = i;
            Span text = new Span(rule.label() + " " + operatorSymbol(rule.operator()) + " " + rule.value());
            Button remove = new Button("×", e -> {
                rules.remove(idx);
                sync();
            });
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
            remove.getStyle().set("min-width", "18px").set("padding", "0 2px");
            HorizontalLayout chip = new HorizontalLayout(text, remove);
            chip.setAlignItems(FlexComponent.Alignment.CENTER);
            chip.setSpacing(false);
            chip.getStyle()
                    .set("gap", "4px")
                    .set("padding", "2px 10px")
                    .set("border-radius", "999px")
                    .set("font-size", "var(--aura-font-size-xs, 0.75rem)")
                    .set("border", "1px solid var(--vaadin-border-color-secondary, var(--lumo-contrast-20pct))")
                    .set("background", "var(--vaadin-background-container, var(--lumo-contrast-10pct))");
            chips.add(chip);
        }
        clearAll.setVisible(!rules.isEmpty());
        syncUrl();
        onChange.accept(rules.stream().map(r -> (RouteFilter<FieldType>) r.toFilter()).toList());
    }

    private void syncUrl() {
        UI ui = UI.getCurrent();
        if (ui == null) {
            return;
        }
        String query = rules.stream()
                .map(r -> "f=" + URLEncoder.encode(r.techName() + ":" + r.operator().name() + ":" + r.value(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        ui.getPage().executeJs(
                "const u = new URL(window.location.href); u.search = $0 ? '?' + $0 : ''; window.history.replaceState(null, '', u.toString());",
                query);
    }

    private static String operatorSymbol(Operator op) {
        return switch (op) {
            case EQUALS -> "=";
            case NOT_EQUALS -> "!=";
            case CONTAINS -> "~";
            case GREATER_THAN -> ">";
            case LESS_THAN -> "<";
        };
    }
}
