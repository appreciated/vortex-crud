package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Input for the filter of one field. It starts with what most users need and applies every change right away. Rarer
 * options stay behind "More options" and long lists of values behind "Show all", unless they are already in use.
 */
final class FilterEditor<ModelClass, FieldType, RepositoryType> extends Div {

    private static final int FIRST_VALUES = 7;
    private static final int MAX_VALUES = 300;

    private final FilterField<ModelClass, FieldType, RepositoryType> field;
    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final Consumer<FilterChoice> onChange;

    /** Counts the records for each value, up to a number of values. */
    interface ValueCounts {
        Map<Object, Long> count(int limit);
    }

    FilterEditor(FilterField<ModelClass, FieldType, RepositoryType> field, FilterChoice current, ValueCounts counts,
                 VortexContext<ModelClass, FieldType, RepositoryType> context, Consumer<FilterChoice> onChange) {
        this.field = field;
        this.context = context;
        this.onChange = onChange;
        addClassName("vortex-filter-editor");
        switch (field.kind()) {
            case VALUES, YES_NO -> addValues(current instanceof FilterChoice.Values chosen ? chosen.values() : List.of(), counts);
            case DATE -> addDates(current);
            case NUMBER, WHOLE_NUMBER -> addNumbers(current);
            case TEXT -> addText(current);
        }
    }

    private void addValues(List<String> chosen, ValueCounts valueCounts) {
        Map<Object, Long> found = valueCounts.count(MAX_VALUES);
        Map<String, Long> counts = new LinkedHashMap<>();
        // What is already chosen comes first, even if the other filters leave no record with it
        chosen.forEach(value -> counts.put(value, 0L));
        found.forEach((value, count) -> counts.merge(FilterField.encode(value), count, Long::sum));
        Map<String, String> labels = field.labels(counts.keySet(), context, this);
        Set<String> selected = new LinkedHashSet<>(chosen);

        Div list = new Div();
        list.addClassName("vortex-filter-values");
        Map<Checkbox, String> boxes = new LinkedHashMap<>();
        counts.forEach((value, count) -> {
            String label = labels.get(value);
            if (label == null) {
                return;
            }
            Span number = new Span(String.valueOf(count));
            number.addClassName("vortex-filter-count");
            Checkbox box = new Checkbox();
            box.setLabelComponent(new Span(new Span(label), number));
            box.setValue(selected.contains(value));
            box.addValueChangeListener(event -> {
                if (event.getValue()) selected.add(value);
                else selected.remove(value);
                onChange.accept(new FilterChoice.Values(List.copyOf(selected)));
            });
            boxes.put(box, label);
            list.add(box);
        });
        if (boxes.isEmpty()) {
            add(hint("empty.no-items"));
            return;
        }

        int shownFirst = Math.max(FIRST_VALUES, chosen.size());
        if (boxes.size() <= shownFirst + 1) {
            add(list);
            return;
        }
        TextField search = new TextField();
        search.setPlaceholder(getTranslation("list.filter.search"));
        search.setAriaLabel(getTranslation("list.filter.search"));
        search.setValueChangeMode(ValueChangeMode.EAGER);
        search.setWidthFull();
        search.addThemeName("small");
        Button showAll = link("list.filter.show-all", boxes.size());
        boolean[] all = {false};
        Runnable update = () -> {
            String text = search.getValue().strip().toLowerCase(Locale.ROOT);
            int index = 0;
            for (Map.Entry<Checkbox, String> box : boxes.entrySet()) {
                box.getKey().setVisible(text.isEmpty() ? all[0] || index < shownFirst : box.getValue().toLowerCase(Locale.ROOT).contains(text));
                index++;
            }
            showAll.setVisible(text.isEmpty() && !all[0]);
        };
        search.addValueChangeListener(event -> update.run());
        showAll.addClickListener(event -> {
            all[0] = true;
            update.run();
        });
        update.run();
        add(search, list, showAll);
        if (found.size() == MAX_VALUES) {
            add(hint("list.filter.truncated", MAX_VALUES));
        }
    }

    private void addDates(FilterChoice current) {
        List<Option> periods = new ArrayList<>();
        for (FilterChoice.Period period : FilterChoice.Period.values()) {
            periods.add(new Option("list.filter." + period.key(), new FilterChoice.Relative(period)));
        }
        DatePicker from = picker("list.filter.from");
        DatePicker to = picker("list.filter.to");
        if (current instanceof FilterChoice.Dates dates) {
            from.setValue(dates.from());
            to.setValue(dates.to());
        }
        Options options = new Options(periods, current, () -> clear(from, to));
        Runnable changed = () -> {
            to.setMin(from.getValue());
            from.setMax(to.getValue());
            options.select(null);
            onChange.accept(new FilterChoice.Dates(from.getValue(), to.getValue()));
        };
        from.addValueChangeListener(event -> {
            if (event.isFromClient()) changed.run();
        });
        to.addValueChangeListener(event -> {
            if (event.isFromClient()) changed.run();
        });
        add(options);
        addMore(current instanceof FilterChoice.Dates || current instanceof FilterChoice.Empty, range(from, to), emptyOption(current, options, () -> clear(from, to)));
    }

    private void addNumbers(FilterChoice current) {
        BigDecimalField from = number("list.filter.from");
        BigDecimalField to = number("list.filter.to");
        if (current instanceof FilterChoice.Numbers numbers) {
            from.setValue(numbers.from());
            to.setValue(numbers.to());
        }
        Options empty = emptyOption(current, null, () -> clear(from, to));
        Runnable changed = () -> {
            FilterChoice.Numbers numbers = new FilterChoice.Numbers(from.getValue(), to.getValue());
            boolean valid = field.accepts(numbers);
            String message = valid ? null : getTranslation("list.filter.whole-number");
            for (BigDecimalField input : List.of(from, to)) {
                input.setInvalid(!valid);
                input.setErrorMessage(message);
            }
            if (valid) {
                empty.select(null);
                onChange.accept(numbers);
            }
        };
        from.addValueChangeListener(event -> {
            if (event.isFromClient()) changed.run();
        });
        to.addValueChangeListener(event -> {
            if (event.isFromClient()) changed.run();
        });
        add(range(from, to));
        addMore(current instanceof FilterChoice.Empty, empty);
    }

    private void addText(FilterChoice current) {
        TextField text = new TextField();
        text.setPlaceholder(getTranslation("list.filter.contains"));
        text.setAriaLabel(getTranslation("list.filter-by", field.label()));
        text.setValueChangeMode(ValueChangeMode.LAZY);
        text.setWidthFull();
        Checkbox exact = new Checkbox(getTranslation("list.filter.exact"));
        if (current instanceof FilterChoice.Text chosen) {
            text.setValue(chosen.text());
            exact.setValue(chosen.exact());
        }
        Options empty = emptyOption(current, null, () -> clear(text));
        Runnable changed = () -> {
            empty.select(null);
            onChange.accept(new FilterChoice.Text(text.getValue(), exact.getValue()));
        };
        text.addValueChangeListener(event -> {
            if (event.isFromClient()) changed.run();
        });
        exact.addValueChangeListener(event -> {
            if (event.isFromClient() && !text.getValue().isBlank()) changed.run();
        });
        add(text);
        addMore(current instanceof FilterChoice.Empty || exact.getValue(), exact, empty);
    }

    private void addMore(boolean open, Component... components) {
        Div content = new Div(components);
        content.addClassName("vortex-filter-more");
        content.setVisible(open);
        Button more = link("list.filter.more");
        more.setVisible(!open);
        more.addClickListener(event -> {
            more.setVisible(false);
            content.setVisible(true);
        });
        add(more, content);
    }

    private Options emptyOption(FilterChoice current, Options others, Runnable clearInputs) {
        Options empty = new Options(List.of(new Option("list.filter.empty", new FilterChoice.Empty())), current, () -> {
            clearInputs.run();
            if (others != null) others.select(null);
        });
        if (others != null) others.whenChosen(() -> empty.select(null));
        return empty;
    }

    private record Option(String key, FilterChoice choice) {
    }

    /** Buttons of which one can be active. Clicking the active one again takes the filter back. */
    private final class Options extends Div {
        private final Map<Button, FilterChoice> buttons = new LinkedHashMap<>();
        private final List<Runnable> chosen = new ArrayList<>();

        Options(List<Option> options, FilterChoice current, Runnable whenChosen) {
            addClassName("vortex-filter-options");
            chosen.add(whenChosen);
            for (Option option : options) {
                Button button = new Button(getTranslation(option.key()));
                button.addThemeVariants(ButtonVariant.LUMO_SMALL);
                button.addClickListener(event -> {
                    boolean active = "true".equals(button.getElement().getAttribute("aria-pressed"));
                    chosen.forEach(Runnable::run);
                    select(active ? null : option.choice());
                    onChange.accept(active ? new FilterChoice.Values(List.of()) : option.choice());
                });
                buttons.put(button, option.choice());
                add(button);
            }
            select(current);
        }

        void whenChosen(Runnable listener) {
            chosen.add(listener);
        }

        void select(FilterChoice choice) {
            buttons.forEach((button, own) -> button.getElement().setAttribute("aria-pressed", String.valueOf(own.equals(choice))));
        }
    }

    private static void clear(com.vaadin.flow.component.HasValue<?, ?>... inputs) {
        for (var input : inputs) {
            input.clear();
        }
    }

    private Div range(Component from, Component to) {
        Div range = new Div(from, to);
        range.addClassName("vortex-filter-range");
        return range;
    }

    private DatePicker picker(String key) {
        DatePicker picker = new DatePicker(getTranslation(key));
        picker.setLocale(getLocale());
        picker.addThemeName("small");
        return picker;
    }

    private BigDecimalField number(String key) {
        BigDecimalField input = new BigDecimalField(getTranslation(key));
        input.setLocale(getLocale());
        input.setValueChangeMode(ValueChangeMode.LAZY);
        input.addThemeName("small");
        return input;
    }

    private Button link(String key, Object... parameters) {
        Button button = new Button(getTranslation(key, parameters));
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        button.addClassName("vortex-filter-link");
        return button;
    }

    private Span hint(String key, Object... parameters) {
        Span hint = new Span(getTranslation(key, parameters));
        hint.addClassName("vortex-filter-hint");
        return hint;
    }
}
