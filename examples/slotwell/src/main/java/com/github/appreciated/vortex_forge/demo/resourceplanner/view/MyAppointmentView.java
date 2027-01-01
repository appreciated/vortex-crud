package com.github.appreciated.vortex_forge.demo.resourceplanner.view;

import com.vaadin.flow.router.HasDynamicTitle;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.CompanyRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService.Slot;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.server.auth.AnonymousAllowed;

/** Opened with the personal link that guests get when they book. */
@Route(":company/my-appointment")
@RouteAlias("my-appointment")
@AnonymousAllowed
public class MyAppointmentView extends VerticalLayout implements BeforeEnterObserver, HasDynamicTitle {
    private final AppointmentBusinessService bookings;
    private final CurrentCompany companies;
    private CompanyRecord company;
    private Slot selected;

    public MyAppointmentView(AppointmentBusinessService bookings, CurrentCompany companies) {
        this.companies = companies;
        this.bookings = bookings;
        setMaxWidth("760px");
        addClassName("slotwell-booking");
        getStyle().set("margin", "4vh auto").set("padding", "clamp(18px, 4vw, 48px)").set("border-radius", "24px");
    }

    @Override
    public String getPageTitle() {
        return getTranslation("appointment.title");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        String token = event.getLocation().getQueryParameters().getSingleParameter("token").orElse("");
        bookings.changeable(token).ifPresentOrElse(appointment -> showChoices(token, appointment), this::showUnavailable);
    }

    private void showChoices(String token, AppointmentRecord appointment) {
        company = companies.callFor(appointment.getCompanyId(), companies::current);
        var feedback = new Span();
        feedback.getElement().setAttribute("role", "status");
        var move = new Button(getTranslation("appointment.move"));
        move.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        var times = new SlotPicker(appointment.getStartTime().toLocalDate(), from -> bookings.nextOtherDays(appointment, from, SlotPicker.DAYS), slot -> {
            selected = slot;
            feedback.setText(slot == null ? "" : getTranslation("booking.selected", slot.start().toLocalDate() + " · " + BookingView.time(slot.start(), slot.end())));
            move.setEnabled(slot != null);
        });
        move.addClickListener(e -> {
            try {
                bookings.reschedule(token, selected).ifPresentOrElse(moved -> show(getTranslation("appointment.moved"), describe(moved),
                        new Paragraph(getTranslation("appointment.same-link")),
                        new Anchor(company.getSlug() + "/my-appointment?token=" + token, getTranslation("booking.change"))), this::showUnavailable);
            } catch (HookValidationException conflict) {
                times.refresh();
                feedback.setText(getTranslation("booking.errors.taken"));
            }
        });
        times.refresh();
        show(getPageTitle(), describe(appointment), new H2(getTranslation("appointment.other-time")), times, feedback,
                new HorizontalLayout(move, new Button(getTranslation("appointment.cancel"), e -> cancel(token))));
    }

    private static String describe(AppointmentRecord appointment) {
        return appointment.getStartTime().toLocalDate() + " · " + BookingView.time(appointment.getStartTime(), appointment.getEndTime());
    }

    private void cancel(String token) {
        if (bookings.cancel(token)) {
            show(getTranslation("appointment.cancelled"), getTranslation("appointment.time-released"));
        } else {
            showUnavailable();
        }
    }

    private void showUnavailable() {
        show(getTranslation("appointment.unavailable"), getTranslation("appointment.unavailable-reason"));
    }

    private void show(String title, String text, Component... content) {
        removeAll();
        add(BookingView.brand(company == null ? "Slotwell" : company.getName()), new H1(title), new Paragraph(text));
        add(content);
        add(new Anchor(company == null ? "booking" : company.getSlug() + "/booking", getTranslation("booking.title")));
    }
}
