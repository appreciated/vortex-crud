package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import java.time.LocalDateTime;
import com.github.appreciated.vortex_forge.core.ui.UserTime;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateTimePickerField;
import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.ListRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.data.provider.ItemCountChangeEvent;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Filters of a {@link com.github.appreciated.vortex_forge.core.ui.factories.route.list.List}. At first it is only a
 * button. Choosing a field shows an input that suits it, and each active filter becomes a chip that opens its input
 * again. The filters are kept in the URL, so that they survive a reload and can be shared.
 */
@CssImport("./vortex-filter-bar.css")
final class FilterBar<ModelClass, FieldType, RepositoryType> extends Div {

    private static final String PARAMETER = "f";

    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final GenericEntityGrid<ModelClass, FieldType, RepositoryType> grid;
    private final Supplier<String> searchText;
    private final Map<FieldType, FilterField<ModelClass, FieldType, RepositoryType>> fields = new LinkedHashMap<>();
    private final Map<FieldType, FilterChoice> choices = new LinkedHashMap<>();
    private final Map<FieldType, Chip> chips = new LinkedHashMap<>();
    private final Div chipList = new Div();
    private final Button clearAll;
    private final Span results = new Span();

    @SuppressWarnings({"rawtypes", "unchecked"})
    FilterBar(ListRoute<ModelClass, FieldType, RepositoryType> route,
              VortexContext<ModelClass, FieldType, RepositoryType> context,
              GenericEntityGrid<ModelClass, FieldType, RepositoryType> grid,
              Supplier<String> searchText, List<String> fromUrl) {
        this.context = context;
        this.grid = grid;
        this.searchText = searchText;
        addClassName("vortex-filter-bar");
        for (InternalFormElement<FieldType> column : route.columns()) {
            FilterField.of(column, route.dataStoreConfig().fields().get(column.field()), context, this)
                    .ifPresent(field -> fields.put(field.field(), field));
        }

        Button add = new Button(getTranslation("list.filter.add"), context.iconSet().create(VortexIcon.ADD));
        add.addThemeVariants(ButtonVariant.LUMO_SMALL);
        add.addClassName("vortex-filter-add");
        Popover menu = popover(add, getTranslation("list.filter.add"));
        menu.addOpenedChangeListener(event -> {
            menu.removeAll();
            if (event.isOpened()) showFields(menu);
            else removeBlankChips();
        });

        chipList.addClassName("vortex-filter-chips");
        clearAll = new Button(getTranslation("list.clear-filters"), event -> {
            choices.clear();
            grid.clearColumnFilters();
            apply();
            removeBlankChips();
        });
        clearAll.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        clearAll.setVisible(false);
        results.addClassName("vortex-filter-results");
        results.getElement().setAttribute("role", "status");
        results.setVisible(false);
        grid.onActiveFilterCountChanged(count -> {
            clearAll.setVisible(count > 0);
            results.setVisible(count > 0);
        });
        ComponentEventListener<ItemCountChangeEvent<?>> countChanged = event ->
                results.setText(getTranslation("list.filter.results", NumberFormat.getIntegerInstance(getLocale()).format(event.getItemCount())));
        ComponentUtil.addListener(grid, ItemCountChangeEvent.class, (ComponentEventListener) countChanged);

        add(add, menu, chipList, clearAll, results);
        add.setVisible(!fields.isEmpty());
        restore(fromUrl);
    }

    private void showFields(Popover menu) {
        menu.removeAll();
        Div list = new Div();
        list.addClassName("vortex-filter-fields");
        fields.values().forEach(field -> {
            Button choose = new Button(field.label(), event -> showEditor(menu, field));
            choose.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            list.add(choose);
        });
        menu.add(list);
    }

    private void showEditor(Popover menu, FilterField<ModelClass, FieldType, RepositoryType> field) {
        menu.removeAll();
        Button back = new Button(field.label(), context.iconSet().create(VortexIcon.BACK), event -> showFields(menu));
        back.setAriaLabel(getTranslation("list.filter.back"));
        back.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        back.addClassName("vortex-filter-link");
        menu.add(back, editor(field));
    }

    private FilterEditor<ModelClass, FieldType, RepositoryType> editor(FilterField<ModelClass, FieldType, RepositoryType> field) {
        return new FilterEditor<>(field, choices.get(field.field()), limit -> grid.countValues(field.field(), searchText.get(), limit), context, choice -> {
            if (choice.isBlank()) choices.remove(field.field());
            else choices.put(field.field(), choice);
            apply();
        });
    }

    /** A day of the user starts and ends at another time than one of the server. */
    private static <FieldType> RouteFilter<FieldType> inServerTime(RouteFilter<FieldType> filter) {
        return filter instanceof ComparisonRouteFilter<FieldType> comparison && comparison.value() instanceof LocalDateTime time
                ? new ComparisonRouteFilter<>(comparison.field(), comparison.operator(), UserTime.stored(time)) : filter;
    }

    private void apply() {
        LocalDate today = LocalDate.now();
        var firstDayOfWeek = WeekFields.of(getLocale()).getFirstDayOfWeek();
        Map<FieldType, List<RouteFilter<FieldType>>> filters = new LinkedHashMap<>();
        choices.forEach((field, choice) -> {
            var chosen = choice.filters(field, today, firstDayOfWeek);
            filters.put(field, fields.get(field).config() instanceof DateTimePickerField<?, ?, ?> time && time.moment()
                    ? chosen.stream().map(FilterBar::inServerTime).toList() : chosen);
            Chip chip = chips.get(field);
            if (chip == null) {
                chip = new Chip(fields.get(field));
                chips.put(field, chip);
                chipList.add(chip);
            }
            chip.show(choice);
        });
        chips.forEach((field, chip) -> {
            if (!choices.containsKey(field)) chip.show(null);
        });
        removeBlankChips();
        grid.setBarFilters(filters);
        writeUrl();
    }

    /** A chip whose input is open stays, because the input would close with it. */
    private void removeBlankChips() {
        chips.entrySet().removeIf(entry -> {
            boolean remove = !choices.containsKey(entry.getKey()) && !entry.getValue().popover.isOpened();
            if (remove) chipList.remove(entry.getValue());
            return remove;
        });
    }

    private void restore(List<String> parameters) {
        boolean failed = false;
        for (String parameter : parameters) {
            try {
                int separator = parameter.indexOf(':');
                String name = parameter.substring(0, separator);
                var field = fields.values().stream().filter(candidate -> candidate.name().equals(name)).findFirst().orElseThrow();
                FilterChoice choice = FilterChoice.decode(parameter.substring(separator + 1));
                if (choice.isBlank() || !field.accepts(choice) || !field.knows(choice, context, this)) {
                    throw new IllegalArgumentException("The field can't be filtered like this");
                }
                choices.put(field.field(), choice);
            } catch (RuntimeException e) {
                LoggerFactory.getLogger(FilterBar.class).info("Could not apply the filter {} from the URL", parameter, e);
                failed = true;
            }
        }
        if (failed) {
            Notification.show(getTranslation("list.filter.invalid"), 6000, Notification.Position.TOP_CENTER);
        }
        if (!choices.isEmpty() || failed) {
            apply();
        }
    }

    private void writeUrl() {
        List<String> values = new ArrayList<>();
        choices.forEach((field, choice) -> values.add(fields.get(field).name() + ":" + choice.encode()));
        UI.getCurrent().getPage().executeJs("""
                const url = new URL(window.location.href);
                url.searchParams.delete($0);
                $1.forEach(value => url.searchParams.append($0, value));
                window.history.replaceState(window.history.state, '', url.toString());
                """, PARAMETER, values);
    }

    private Popover popover(Component target, String label) {
        Popover popover = new Popover();
        popover.setTarget(target);
        popover.setPosition(PopoverPosition.BOTTOM_START);
        popover.setAriaLabel(label);
        popover.setAutofocus(true);
        popover.addClassName("vortex-filter-popover");
        popover.setWidth("min(20rem, 92vw)");
        return popover;
    }

    private String describe(FilterField<ModelClass, FieldType, RepositoryType> field, FilterChoice choice) {
        return switch (choice) {
            case FilterChoice.Values chosen -> {
                List<String> labels = List.copyOf(field.labels(chosen.values(), context, this).values());
                yield String.join(", ", labels.subList(0, Math.min(2, labels.size()))) + (labels.size() > 2 ? " +" + (labels.size() - 2) : "");
            }
            case FilterChoice.Text chosen -> chosen.exact() ? getTranslation("list.filter.exactly", chosen.text().strip()) : "“" + chosen.text().strip() + "”";
            case FilterChoice.Numbers chosen -> range(number(chosen.from()), number(chosen.to()));
            case FilterChoice.Dates chosen -> range(date(chosen.from()), date(chosen.to()));
            case FilterChoice.Relative chosen -> getTranslation("list.filter." + chosen.period().key());
            case FilterChoice.Empty chosen -> getTranslation("list.filter.empty");
        };
    }

    private String range(String from, String to) {
        return from == null ? getTranslation("list.filter.up-to", to)
                : to == null ? getTranslation("list.filter.starting-from", from)
                : from.equals(to) ? from : from + " – " + to;
    }

    private String number(BigDecimal number) {
        if (number == null) {
            return null;
        }
        NumberFormat format = NumberFormat.getNumberInstance(getLocale());
        format.setMaximumFractionDigits(10);
        return format.format(number);
    }

    private String date(LocalDate date) {
        return date == null ? null : DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(getLocale()).format(date);
    }

    /** An active filter. Its text opens the input, the cross removes it. */
    private final class Chip extends Div {
        private final FilterField<ModelClass, FieldType, RepositoryType> field;
        private final Button edit = new Button();
        private final Popover popover;

        Chip(FilterField<ModelClass, FieldType, RepositoryType> field) {
            this.field = field;
            addClassName("vortex-filter-chip");
            edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            popover = popover(edit, field.label());
            popover.addOpenedChangeListener(event -> {
                popover.removeAll();
                if (event.isOpened()) popover.add(editor(field));
                else removeBlankChips();
            });
            Button remove = new Button(context.iconSet().create(VortexIcon.CANCEL), event -> {
                popover.close();
                choices.remove(field.field());
                apply();
            });
            remove.setAriaLabel(getTranslation("list.filter.remove", field.label()));
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ICON);
            add(edit, remove, popover);
        }

        void show(FilterChoice choice) {
            edit.setText(choice == null ? field.label() : field.label() + ": " + describe(field, choice));
        }
    }
}
