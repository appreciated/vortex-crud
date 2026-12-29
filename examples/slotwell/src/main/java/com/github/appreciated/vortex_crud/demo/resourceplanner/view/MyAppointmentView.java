package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService.Slot;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

/** Opened with the personal link that guests get when they book. */
@Route("my-appointment")
@PageTitle("Your appointment")
@AnonymousAllowed
public class MyAppointmentView extends VerticalLayout implements BeforeEnterObserver {
    private final AppointmentBusinessService bookings;
    private Slot selected;

    public MyAppointmentView(AppointmentBusinessService bookings) {
        this.bookings = bookings;
        setMaxWidth("760px");
        addClassName("slotwell-booking");
        getStyle().set("margin", "4vh auto").set("padding", "clamp(18px, 4vw, 48px)").set("border-radius", "24px");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        String token = event.getLocation().getQueryParameters().getSingleParameter("token").orElse("");
        bookings.changeable(token).ifPresentOrElse(appointment -> showChoices(token, appointment), this::showUnavailable);
    }

    private void showChoices(String token, AppointmentRecord appointment) {
        var feedback = new Span();
        feedback.getElement().setAttribute("role", "status");
        var move = new Button("Move appointment");
        move.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        var times = new SlotPicker(appointment.getStartTime().toLocalDate(), date -> bookings.otherSlots(appointment, date), slot -> {
            selected = slot;
            feedback.setText(slot == null ? "" : "Selected " + slot.start().toLocalDate() + " · " + BookingView.time(slot.start(), slot.end()));
            move.setEnabled(slot != null);
        });
        move.addClickListener(e -> {
            try {
                bookings.reschedule(token, selected).ifPresentOrElse(moved -> show("Appointment moved", describe(moved),
                        new Paragraph("Your link stays the same, in case you need another change."),
                        new Anchor("my-appointment?token=" + token, "Change or cancel this appointment")), this::showUnavailable);
            } catch (HookValidationException conflict) {
                times.refresh();
                feedback.setText("This time is no longer available. Please choose another.");
            }
        });
        times.refresh();
        show("Your appointment", describe(appointment), new H2("Choose another time"), times, feedback,
                new HorizontalLayout(move, new Button("Cancel appointment", e -> cancel(token))));
    }

    private static String describe(AppointmentRecord appointment) {
        return appointment.getStartTime().toLocalDate() + " · " + BookingView.time(appointment.getStartTime(), appointment.getEndTime());
    }

    private void cancel(String token) {
        if (bookings.cancel(token)) {
            show("Appointment cancelled", "The time is available to others again.");
        } else {
            showUnavailable();
        }
    }

    private void showUnavailable() {
        show("Nothing to change", "This link is invalid, or the appointment is over or already cancelled.");
    }

    private void show(String title, String text, Component... content) {
        removeAll();
        add(BookingView.brand(), new H1(title), new Paragraph(text));
        add(content);
        add(new Anchor("booking", "Book an appointment"));
    }
}
