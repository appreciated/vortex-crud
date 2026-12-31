package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.ComparisonRouteFilter.Operator;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FilterChoiceTest {

    private static final LocalDate WEDNESDAY = LocalDate.of(2027, 1, 6);

    @Test
    void everyChoiceSurvivesTheUrl() {
        for (FilterChoice choice : List.of(
                new FilterChoice.Values(List.of("open", "with, comma: and %", "")),
                new FilterChoice.Text("a:b..c, d", false),
                new FilterChoice.Text("exact", true),
                new FilterChoice.Numbers(new BigDecimal("-1.5"), null),
                new FilterChoice.Numbers(null, new BigDecimal("1000000")),
                new FilterChoice.Dates(WEDNESDAY, null),
                new FilterChoice.Relative(FilterChoice.Period.LAST_30_DAYS),
                new FilterChoice.Empty())) {
            assertEquals(choice, FilterChoice.decode(choice.encode()));
        }
    }

    @Test
    void unreadableTextFails() {
        for (String text : List.of("", "open", "num:abc..", "num:1", "date:tomorrow..", "when:never")) {
            assertThrows(RuntimeException.class, () -> FilterChoice.decode(text), text);
        }
    }

    @Test
    void daysAreIncludedUntilTheirEnd() {
        assertEquals(List.of(Operator.AT_LEAST + " 2027-01-04T00:00", Operator.LESS_THAN + " 2027-01-11T00:00"),
                conditions(new FilterChoice.Relative(FilterChoice.Period.THIS_WEEK), DayOfWeek.MONDAY));
        assertEquals(List.of(Operator.AT_LEAST + " 2027-01-03T00:00", Operator.LESS_THAN + " 2027-01-10T00:00"),
                conditions(new FilterChoice.Relative(FilterChoice.Period.THIS_WEEK), DayOfWeek.SUNDAY));
        assertEquals(List.of(Operator.LESS_THAN + " 2027-01-06T00:00"),
                conditions(new FilterChoice.Relative(FilterChoice.Period.PAST), DayOfWeek.MONDAY));
    }

    private static List<String> conditions(FilterChoice choice, DayOfWeek firstDayOfWeek) {
        List<RouteFilter<String>> filters = choice.filters("due", WEDNESDAY, firstDayOfWeek);
        return filters.stream().map(filter -> ((ComparisonRouteFilter<String>) filter).operator() + " " + filter.value()).toList();
    }
}
