package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import org.jooq.impl.AbstractConverter;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Stores days as a list of their names, in the order of the week. */
@SuppressWarnings("rawtypes")
public class OpeningDaysConverter extends AbstractConverter<String, Set> {
    public OpeningDaysConverter() {
        super(String.class, Set.class);
    }

    @Override
    public Set<DayOfWeek> from(String stored) {
        return stored == null ? null : Arrays.stream(stored.split(",")).filter(day -> !day.isBlank())
                .map(DayOfWeek::valueOf).collect(Collectors.toCollection(TreeSet::new));
    }

    @Override
    @SuppressWarnings("unchecked")
    public String to(Set days) {
        return days == null ? null : new TreeSet<>((Collection<DayOfWeek>) days).stream().map(DayOfWeek::name).collect(Collectors.joining(","));
    }
}
