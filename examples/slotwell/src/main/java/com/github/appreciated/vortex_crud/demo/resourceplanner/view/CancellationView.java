package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

/** Opened with the personal link that guests get when they book. */
@Route("cancel")
@PageTitle("Cancel your appointment")
@AnonymousAllowed
public class CancellationView extends VerticalLayout implements BeforeEnterObserver {
    private final AppointmentBusinessService bookings;

    public CancellationView(AppointmentBusinessService bookings) {
        this.bookings = bookings;
        setMaxWidth("760px");
        addClassName("slotwell-booking");
        getStyle().set("margin", "4vh auto").set("padding", "clamp(18px, 4vw, 48px)").set("border-radius", "24px");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        String token = event.getLocation().getQueryParameters().getSingleParameter("token").orElse("");
        bookings.cancellable(token).ifPresentOrElse(
                appointment -> show("Cancel your appointment?", appointment.getStartTime().toLocalDate() + " · "
                                + appointment.getStartTime().toLocalTime() + " – " + appointment.getEndTime().toLocalTime(),
                        new Button("Cancel appointment", e -> cancel(token))),
                this::showUnavailable);
    }

    private void cancel(String token) {
        if (bookings.cancel(token)) {
            show("Appointment cancelled", "The time is available to others again.");
        } else {
            showUnavailable();
        }
    }

    private void showUnavailable() {
        show("Nothing to cancel", "This link is invalid, or the appointment is over or already cancelled.");
    }

    private void show(String title, String text, Button... actions) {
        removeAll();
        add(BookingView.brand(), new H1(title), new Paragraph(text));
        add(actions);
        add(new Anchor("booking", "Book an appointment"));
    }
}
