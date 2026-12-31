package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter.Operator;
import com.github.appreciated.vortex_forge.core.config.model.OrRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * What a user has chosen to filter a field by. It can be written to the URL and read back, and it stays relative where
 * the user chose something relative, so a shared link to "this week" keeps showing the current week.
 */
sealed interface FilterChoice {

    /** Records with one of the values, in the form the URL has them. An empty text stands for records without a value. */
    record Values(List<String> values) implements FilterChoice {
        public Values {
            values = List.copyOf(values);
        }
    }

    record Text(String text, boolean exact) implements FilterChoice {
    }

    /** Both ends are included, and either can be missing. */
    record Numbers(BigDecimal from, BigDecimal to) implements FilterChoice {
    }

    /** Both days are included, and either can be missing. */
    record Dates(LocalDate from, LocalDate to) implements FilterChoice {
    }

    record Relative(Period period) implements FilterChoice {
    }

    record Empty() implements FilterChoice {
    }

    enum Period {
        TODAY, THIS_WEEK, LAST_30_DAYS, NEXT_30_DAYS, PAST;

        String key() {
            return name().toLowerCase(Locale.ROOT).replace('_', '-');
        }

        Dates dates(LocalDate today, DayOfWeek firstDayOfWeek) {
            return switch (this) {
                case TODAY -> new Dates(today, today);
                case THIS_WEEK -> {
                    LocalDate start = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek));
                    yield new Dates(start, start.plusDays(6));
                }
                case LAST_30_DAYS -> new Dates(today.minusDays(29), today);
                case NEXT_30_DAYS -> new Dates(today, today.plusDays(29));
                case PAST -> new Dates(null, today.minusDays(1));
            };
        }
    }

    /** Whether nothing is chosen, so that the filter can go away. */
    default boolean isBlank() {
        return switch (this) {
            case Values chosen -> chosen.values().isEmpty();
            case Text chosen -> chosen.text().isBlank();
            case Numbers chosen -> chosen.from() == null && chosen.to() == null;
            case Dates chosen -> chosen.from() == null && chosen.to() == null;
            case Relative chosen -> false;
            case Empty chosen -> false;
        };
    }

    default <FieldType> List<RouteFilter<FieldType>> filters(FieldType field, LocalDate today, DayOfWeek firstDayOfWeek) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>();
        switch (this) {
            case Values chosen -> filters.add(new OrRouteFilter<>(chosen.values().stream()
                    .<RouteFilter<FieldType>>map(value -> value.isEmpty()
                            ? new ComparisonRouteFilter<>(field, Operator.IS_EMPTY, null)
                            : new ComparisonRouteFilter<>(field, Operator.EQUALS, value))
                    .toList()));
            case Text chosen -> filters.add(new ComparisonRouteFilter<>(field, chosen.exact() ? Operator.EQUALS : Operator.CONTAINS, chosen.text().strip()));
            case Numbers chosen -> {
                if (chosen.from() != null) filters.add(new ComparisonRouteFilter<>(field, Operator.AT_LEAST, chosen.from()));
                if (chosen.to() != null) filters.add(new ComparisonRouteFilter<>(field, Operator.AT_MOST, chosen.to()));
            }
            case Dates chosen -> {
                if (chosen.from() != null) filters.add(new ComparisonRouteFilter<>(field, Operator.AT_LEAST, chosen.from().atStartOfDay()));
                // Until the next day starts, because the field can also contain a time
                if (chosen.to() != null) filters.add(new ComparisonRouteFilter<>(field, Operator.LESS_THAN, chosen.to().plusDays(1).atStartOfDay()));
            }
            case Relative chosen -> filters.addAll(chosen.period().dates(today, firstDayOfWeek).filters(field, today, firstDayOfWeek));
            case Empty chosen -> filters.add(new ComparisonRouteFilter<>(field, Operator.IS_EMPTY, null));
        }
        return filters;
    }

    default String encode() {
        return switch (this) {
            case Values chosen -> "in:" + chosen.values().stream()
                    .map(value -> URLEncoder.encode(value, StandardCharsets.UTF_8)).collect(Collectors.joining(","));
            case Text chosen -> (chosen.exact() ? "is:" : "has:") + chosen.text();
            case Numbers chosen -> "num:" + plain(chosen.from()) + ".." + plain(chosen.to());
            case Dates chosen -> "date:" + (chosen.from() == null ? "" : chosen.from()) + ".." + (chosen.to() == null ? "" : chosen.to());
            case Relative chosen -> "when:" + chosen.period().key();
            case Empty chosen -> "empty:";
        };
    }

    /** @throws RuntimeException if the text doesn't come from {@link #encode} */
    static FilterChoice decode(String text) {
        int separator = text.indexOf(':');
        String kind = separator < 0 ? text : text.substring(0, separator);
        String value = text.substring(separator + 1);
        return switch (kind) {
            case "in" -> new Values(Arrays.stream(value.split(",", -1)).map(part -> URLDecoder.decode(part, StandardCharsets.UTF_8)).toList());
            case "is" -> new Text(value, true);
            case "has" -> new Text(value, false);
            case "num" -> new Numbers(number(range(value)[0]), number(range(value)[1]));
            case "date" -> new Dates(date(range(value)[0]), date(range(value)[1]));
            case "when" -> new Relative(Period.valueOf(value.toUpperCase(Locale.ROOT).replace('-', '_')));
            case "empty" -> new Empty();
            default -> throw new IllegalArgumentException("Unknown filter " + kind);
        };
    }

    private static String plain(BigDecimal number) {
        return number == null ? "" : number.toPlainString();
    }

    private static String[] range(String value) {
        String[] ends = value.split("\\.\\.", -1);
        if (ends.length != 2) {
            throw new IllegalArgumentException("Not a range: " + value);
        }
        return ends;
    }

    private static BigDecimal number(String text) {
        return text.isEmpty() ? null : new BigDecimal(text);
    }

    private static LocalDate date(String text) {
        return text.isEmpty() ? null : LocalDate.parse(text);
    }
}
