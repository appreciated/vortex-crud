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

/** The next days that have free times, one column for each with its times below. Days without any are not shown. */
class SlotPicker extends VerticalLayout {
    static final int DAYS = 5;

    private final DatePicker from = new DatePicker(getTranslation("booking.from"));
    private final Div days = new Div();
    private final Span none = new Span(getTranslation("booking.no-times"));
    private final Button more = new Button(getTranslation("booking.more-days"));
    private final SerializableFunction<LocalDate, SortedMap<LocalDate, List<Slot>>> available;
    private final SerializableConsumer<Slot> onSelect;
    private LocalDate nextDay;
    private Button chosen;

    /**
     * @param available the next {@link #DAYS} days with free times from a date on
     * @param onSelect  gets null when the times are loaded again and nothing is selected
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
        H3 heading = new H3(getTranslation("booking.times", ZoneId.systemDefault().getId()));
        heading.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--aura-font-size-s, var(--lumo-font-size-s, 0.875rem))")
                .set("font-weight", "600");
        days.addClassName("booking-days");
        // Reachable without a mouse, because it scrolls
        days.getElement().setAttribute("tabindex", "0").setAttribute("role", "group").setAttribute("aria-label", heading.getText());
        more.addClickListener(e -> {
            if (!load(nextDay)) more.setVisible(false);
            // Shows the added columns
            days.getElement().executeJs("requestAnimationFrame(() => this.scrollTo({left: this.scrollWidth, behavior: 'smooth'}))");
        });
        more.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        add(from, heading, days, none, more);
    }

    void refresh() {
        days.removeAll();
        chosen = null;
        onSelect.accept(null);
        more.setVisible(false);
        boolean found = !from.isEmpty() && !from.isInvalid() && load(from.getValue());
        days.setVisible(found);
        none.setVisible(!found);
    }

    private boolean load(LocalDate first) {
        var found = available.apply(first);
        found.forEach((date, times) -> days.add(column(date, times)));
        more.setVisible(found.size() == DAYS);
        if (!found.isEmpty()) nextDay = found.lastKey().plusDays(1);
        return !found.isEmpty();
    }

    private Div column(LocalDate date, List<Slot> times) {
        var weekday = new Span(DateTimeFormatter.ofPattern("EEE", getLocale()).format(date));
        var day = new Span(DateTimeFormatter.ofLocalizedPattern("MMMd").withLocale(getLocale()).format(date));
        var title = new Div(weekday, day);
        title.addClassName("booking-day-title");
        var column = new Div(title);
        column.addClassName("booking-day");
        column.getElement().setAttribute("role", "group").setAttribute("aria-label", weekday.getText() + " " + day.getText());
        for (var slot : times) {
            var time = new Button(slot.start().toLocalTime().toString());
            time.getElement().setAttribute("aria-pressed", "false");
            time.addClickListener(e -> {
                if (chosen != null) mark(chosen, false);
                chosen = time;
                mark(time, true);
                onSelect.accept(slot);
            });
            column.add(time);
        }
        return column;
    }

    private static void mark(Button time, boolean selected) {
        time.setThemeVariant(ButtonVariant.LUMO_PRIMARY, selected);
        time.getElement().setAttribute("aria-pressed", String.valueOf(selected));
    }
}
