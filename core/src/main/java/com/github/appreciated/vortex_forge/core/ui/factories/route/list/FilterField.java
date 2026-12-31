package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.fields.*;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.SelectChip;
import com.vaadin.flow.component.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** A field users can filter by, and which kind of input suits it. */
record FilterField<ModelClass, FieldType, RepositoryType>(FieldType field, String label, String name, Kind kind,
                                                         Field<ModelClass, FieldType, RepositoryType> config) {
    enum Kind {VALUES, YES_NO, DATE, WHOLE_NUMBER, NUMBER, TEXT}

    static <ModelClass, FieldType, RepositoryType> Optional<FilterField<ModelClass, FieldType, RepositoryType>> of(
            InternalFormElement<FieldType> column, Field<ModelClass, FieldType, RepositoryType> config,
            VortexContext<ModelClass, FieldType, RepositoryType> context, Component owner) {
        return kindOf(config).map(kind -> new FilterField<>(column.field(), owner.getTranslation(column.label()),
                context.fieldNameResolver().getKeyForFieldType(column.field()), kind, config));
    }

    /** Files, secrets and values in other tables have no input here, because a single column can't answer for them. */
    private static Optional<Kind> kindOf(Field<?, ?, ?> config) {
        return switch (config) {
            case null -> Optional.empty();
            case FileField<?, ?, ?> f -> Optional.empty();
            case ImageField<?, ?, ?> f -> Optional.empty();
            case PdfField<?, ?, ?> f -> Optional.empty();
            case VideoField<?, ?, ?> f -> Optional.empty();
            case PasswordField<?, ?, ?> f -> Optional.empty();
            case MultiSelectField<?, ?, ?> f -> Optional.empty();
            case MultiSelectValueField<?, ?, ?> f -> Optional.empty();
            case TimeField<?, ?, ?> f -> Optional.empty();
            case SelectField<?, ?, ?> f -> Optional.of(Kind.VALUES);
            case ReferenceField<?, ?, ?> f -> Optional.of(Kind.VALUES);
            case CheckboxField<?, ?, ?> f -> Optional.of(Kind.YES_NO);
            case SwitchField<?, ?, ?> f -> Optional.of(Kind.YES_NO);
            case DateField<?, ?, ?> f -> Optional.of(Kind.DATE);
            case DateTimePickerField<?, ?, ?> f -> Optional.of(Kind.DATE);
            case IntegerField<?, ?, ?> f -> Optional.of(Kind.WHOLE_NUMBER);
            case RatingField<?, ?, ?> f -> Optional.of(Kind.WHOLE_NUMBER);
            case SliderField<?, ?, ?> f -> Optional.of(Kind.WHOLE_NUMBER);
            case DurationField<?, ?, ?> f -> Optional.of(Kind.WHOLE_NUMBER);
            case NumericIdField<?, ?, ?> f -> Optional.of(Kind.WHOLE_NUMBER);
            case DoubleField<?, ?, ?> f -> Optional.of(Kind.NUMBER);
            case BigDecimalField<?, ?, ?> f -> Optional.of(Kind.NUMBER);
            case CurrencyField<?, ?, ?> f -> Optional.of(Kind.NUMBER);
            default -> Optional.of(Kind.TEXT);
        };
    }

    boolean accepts(FilterChoice choice) {
        return switch (choice) {
            case FilterChoice.Empty empty -> true;
            case FilterChoice.Values values -> kind == Kind.VALUES || kind == Kind.YES_NO;
            case FilterChoice.Text text -> kind == Kind.TEXT;
            case FilterChoice.Dates dates -> kind == Kind.DATE;
            case FilterChoice.Relative relative -> kind == Kind.DATE;
            case FilterChoice.Numbers numbers -> kind == Kind.NUMBER || kind == Kind.WHOLE_NUMBER && whole(numbers.from()) && whole(numbers.to());
        };
    }

    /** Whether the values of a choice exist, because a link can be outdated or changed by hand. */
    boolean knows(FilterChoice choice, VortexContext<ModelClass, FieldType, RepositoryType> context, Component owner) {
        if (!(choice instanceof FilterChoice.Values chosen)) {
            return true;
        }
        List<String> values = chosen.values().stream().filter(value -> !value.isEmpty()).toList();
        if (kind == Kind.YES_NO) {
            return values.stream().allMatch(value -> value.matches("true|false|0|1"));
        }
        if (config instanceof SelectField<?, ?, ?> select) {
            Map<?, String> options = context.configService().configuration().selects().configs().get(select.values());
            return options.keySet().stream().map(FilterField::encode).toList().containsAll(values);
        }
        return labels(values, context, owner).keySet().containsAll(values);
    }

    private static boolean whole(java.math.BigDecimal number) {
        return number == null || number.stripTrailingZeros().scale() <= 0;
    }

    /** The form a value has in a {@link FilterChoice.Values}. */
    static String encode(Object value) {
        return value == null ? "" : value instanceof Enum<?> constant ? constant.name() : value.toString();
    }

    /** Labels of encoded values. Values that don't exist or that the user must not see are left out. */
    Map<String, String> labels(Collection<String> values, VortexContext<ModelClass, FieldType, RepositoryType> context, Component owner) {
        Map<String, String> labels = new LinkedHashMap<>();
        if (values.contains("")) {
            labels.put("", owner.getTranslation("list.filter.empty"));
        }
        List<String> present = values.stream().filter(value -> !value.isEmpty()).toList();
        if (present.isEmpty()) {
            return labels;
        }
        if (kind == Kind.YES_NO) {
            present.forEach(value -> labels.put(value, owner.getTranslation(
                    value.equalsIgnoreCase("true") || value.equals("1") ? "list.filter.yes" : "list.filter.no")));
        } else if (config instanceof SelectField<?, ?, ?> select) {
            present.forEach(value -> labels.put(value, SelectChip.label(owner, value, select, context.configService().configuration().selects())));
        } else if (config instanceof ReferenceField<ModelClass, FieldType, RepositoryType> reference) {
            List<FieldType> shown = reference.children() == null ? List.of(reference.searchField()) : reference.children();
            Map<String, String> loaded = reference.dataStore().getRecordsByIds(present.stream().map(FilterField::id).toList()).entrySet().stream()
                    .collect(Collectors.toMap(entry -> entry.getKey().toString(), entry -> shown.stream()
                            .map(child -> context.reflectionService().getString(entry.getValue(), child))
                            .filter(Objects::nonNull)
                            .collect(Collectors.joining(", "))));
            present.stream().filter(loaded::containsKey).forEach(value -> labels.put(value, loaded.get(value)));
        }
        return labels;
    }

    private static Object id(String value) {
        return value.matches("-?\\d{1,9}") ? (Object) Integer.valueOf(value) : value.matches("-?\\d{1,18}") ? (Object) Long.valueOf(value) : value;
    }
}
