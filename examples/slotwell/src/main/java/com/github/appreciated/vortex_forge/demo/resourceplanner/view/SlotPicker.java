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
import java.util.List;

/** A date and its available times. */
class SlotPicker extends VerticalLayout {
    private final DatePicker date = new DatePicker(getTranslation("booking.date"));
    private final Div slots = new Div();
    private final SerializableFunction<LocalDate, List<Slot>> available;
    private final SerializableConsumer<Slot> onSelect;

    /** @param onSelect gets null when the times are loaded again and nothing is selected */
    SlotPicker(LocalDate initial, SerializableFunction<LocalDate, List<Slot>> available, SerializableConsumer<Slot> onSelect) {
        this.available = available;
        this.onSelect = onSelect;
        setPadding(false);
        setSpacing(true);
        setWidthFull();
        date.setMin(LocalDate.now());
        date.setValue(initial);
        date.setRequired(true);
        date.setWidthFull();
        date.addValueChangeListener(e -> refresh());
        slots.addClassName("booking-slots-grid");
        H3 heading = new H3(getTranslation("booking.times", ZoneId.systemDefault().getId()));
        heading.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--aura-font-size-s, var(--lumo-font-size-s, 0.875rem))")
                .set("font-weight", "600");
        add(date, heading, slots);
    }

    void refresh() {
        onSelect.accept(null);
        slots.removeAll();
        for (var slot : date.isEmpty() || date.isInvalid() ? List.<Slot>of() : available.apply(date.getValue())) {
            var choice = new Button(slot.start().toLocalTime().toString());
            choice.addClickListener(e -> {
                slots.getChildren().forEach(b -> ((Button) b).removeThemeVariants(ButtonVariant.LUMO_PRIMARY));
                choice.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
                onSelect.accept(slot);
            });
            slots.add(choice);
        }
        if (slots.getComponentCount() == 0) slots.add(new Span(getTranslation("booking.no-times")));
    }
}
