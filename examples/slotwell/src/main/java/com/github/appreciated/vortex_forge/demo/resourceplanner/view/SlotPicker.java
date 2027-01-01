package com.github.appreciated.vortex_forge.demo.resourceplanner.view;

import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService.Slot;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.function.SerializableFunction;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.SortedMap;

/** The next days that have free times, and the times of the chosen one. Days without any are not shown. */
class SlotPicker extends VerticalLayout {
    static final int DAYS = 6;

    private final DatePicker from = new DatePicker(getTranslation("booking.from"));
    private final Div days = new Div();
    private final Button more = new Button(getTranslation("booking.more-days"));
    private final Div slots = new Div();
    private final SerializableFunction<LocalDate, SortedMap<LocalDate, List<Slot>>> available;
    private final SerializableConsumer<Slot> onSelect;
    private LocalDate nextDay;
    private LocalDate day;

    /**
     * @param available the next {@link #DAYS} days with free times from a date on
     * @param onSelect  gets null when other times are shown and nothing is selected
     */
    SlotPicker(LocalDate initial, SerializableFunction<LocalDate, SortedMap<LocalDate, List<Slot>>> available, SerializableConsumer<Slot> onSelect) {
        this.available = available;
        this.onSelect = onSelect;
        setPadding(false);
        setSpacing(true);
        setWidthFull();
        from.setMin(LocalDate.now());
        from.setValue(initial);
        from.setRequired(true);
        from.setWidthFull();
        from.addValueChangeListener(e -> refresh());
        days.addClassName("booking-days-grid");
        slots.addClassName("booking-slots-grid");
        more.addClickListener(e -> load(nextDay));
        more.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        H3 heading = new H3(getTranslation("booking.times", ZoneId.systemDefault().getId()));
        heading.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--aura-font-size-s, var(--lumo-font-size-s, 0.875rem))")
                .set("font-weight", "600");
        add(from, heading, days, more, slots);
    }

    void refresh() {
        day = null;
        days.removeAll();
        slots.removeAll();
        onSelect.accept(null);
        more.setVisible(false);
        if (!from.isEmpty() && !from.isInvalid()) load(from.getValue());
        if (day == null) slots.add(new Span(getTranslation("booking.no-times")));
    }

    private void load(LocalDate first) {
        var found = available.apply(first);
        var format = DateTimeFormatter.ofLocalizedPattern("MMMEd").withLocale(getLocale());
        found.forEach((date, times) -> {
            var choice = new Button(format.format(date));
            choice.addClickListener(e -> showTimes(choice, date, times));
            days.add(choice);
            if (day == null) showTimes(choice, date, times);
        });
        more.setVisible(found.size() == DAYS);
        if (!found.isEmpty()) nextDay = found.lastKey().plusDays(1);
    }

    private void showTimes(Button choice, LocalDate date, List<Slot> times) {
        day = date;
        mark(days, choice);
        onSelect.accept(null);
        slots.removeAll();
        for (var slot : times) {
            var time = new Button(slot.start().toLocalTime().toString());
            time.addClickListener(e -> {
                mark(slots, time);
                onSelect.accept(slot);
            });
            slots.add(time);
        }
    }

    private static void mark(Div choices, Button chosen) {
        choices.getChildren().map(Button.class::cast).forEach(button -> {
            button.setThemeVariant(ButtonVariant.LUMO_PRIMARY, button == chosen);
            button.getElement().setAttribute("aria-pressed", String.valueOf(button == chosen));
        });
    }
}
