package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AppointmentTypeRecord;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.PersonRecord;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.SettingsRecord;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService.Slot;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.*;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.time.*;
import java.util.List;

@Route("booking")
@PageTitle("Book an appointment")
@AnonymousAllowed
public class BookingView extends VerticalLayout implements BeforeEnterObserver {
    private final AppointmentBusinessService bookings;
    private final ComboBox<AppointmentTypeRecord> service = new ComboBox<>("Service");
    private final ComboBox<PersonRecord> person = new ComboBox<>("Specialist");
    private final DatePicker date = new DatePicker("Date");
    private final Div slots = new Div();
    private final Span feedback = new Span();
    private final TextField name = new TextField("Your name");
    private final EmailField email = new EmailField("Email address");
    private final Checkbox consent = new Checkbox();
    private final Button submit = new Button("Confirm appointment", e -> book());
    private Slot selected;
    private boolean booked;

    public BookingView(VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config,
                       AppointmentBusinessService bookings) {
        this.bookings = bookings;
        var settings = (SettingsRecord) config.configuration().routes().get("settings").dataStoreInstance().getRecordById(1);
        consent.setLabel(settings == null ? "I agree to the booking terms." : settings.getUserAgreementText());
        setMaxWidth("760px");
        addClassName("slotwell-booking");
        getStyle().set("margin", "4vh auto").set("padding", "clamp(18px, 4vw, 48px)")
                .set("border-radius", "24px");
        service.setItemLabelGenerator(BookingView::label);
        service.setItems(query -> bookings.activeTypes(query.getFilter().orElse(""), query.getOffset(), query.getLimit()).stream());
        service.setRequired(true);
        person.setItemLabelGenerator(PersonRecord::getName);
        person.setRequired(true);
        date.setMin(LocalDate.now());
        date.setValue(LocalDate.now().plusDays(1));
        date.setRequired(true);
        name.setRequired(true);
        email.setRequired(true);
        name.setMaxLength(100);
        email.setMaxLength(100);
        service.addValueChangeListener(e -> updatePeople());
        person.addValueChangeListener(e -> updateSlots());
        date.addValueChangeListener(e -> updateSlots());
        slots.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("gap", "8px");
        feedback.getElement().setAttribute("role", "status");
        submit.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submit.setDisableOnClick(true);
        submit.setEnabled(false);
        add(brand(), new H1("Book an appointment"), pair(service, person), date,
                new H3("Available times · " + ZoneId.systemDefault()), slots, pair(name, email),
                consent, feedback, submit);
    }

    static Div brand() {
        var brand = new Div(new Image("VAADIN/branding/logo.png", ""), new Span("Slotwell"));
        brand.addClassName("slotwell-brand");
        return brand;
    }

    private static Div pair(Component a, Component b) {
        var row = new Div(a, b);
        row.setWidthFull();
        row.getStyle().set("display", "grid").set("gap", "16px")
                .set("grid-template-columns", "repeat(auto-fit, minmax(min(100%, 240px), 1fr))");
        return row;
    }

    private static String label(AppointmentTypeRecord type) {
        return type.getName() + " \u00b7 " + type.getDurationMinutes() + " min";
    }

    public static Component links(AppointmentBusinessService bookings) {
        var list = new VerticalLayout(new H2("Booking links"),
                new Paragraph("Share a link with a guest. No account is required."),
                shareLink("booking", "All services"));
        var links = new Grid<AppointmentTypeRecord>();
        links.addComponentColumn(type -> shareLink("booking?service=" + type.getId(), label(type)));
        links.setItems(query -> bookings.activeTypes("", query.getOffset(), query.getLimit()).stream());
        links.setSelectionMode(Grid.SelectionMode.NONE);
        links.setHeight("60vh");
        list.add(links);
        return list;
    }

    private static Component shareLink(String href, String title) {
        var link = new Anchor(href, title);
        var copy = new Button("Copy link");
        copy.getElement().executeJs("""
                this.addEventListener('click', async () => {
                    try {
                        await navigator.clipboard.writeText($0.href);
                        this.textContent = 'Copied';
                    } catch {
                        this.textContent = 'Use the link menu to copy';
                    }
                    setTimeout(() => this.textContent = 'Copy link', 2500);
                });
                """, link.getElement());
        var row = new HorizontalLayout(link, copy);
        row.setWidthFull();
        row.expand(link);
        row.setAlignItems(Alignment.CENTER);
        return row;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        var query = event.getLocation().getQueryParameters();
        var key = query.getSingleParameter("service");
        var chosen = key.isEmpty() ? bookings.activeTypes("", 0, 1).stream().findFirst()
                : key.filter(id -> id.matches("[0-9]{1,9}")).map(Integer::valueOf).flatMap(bookings::activeType);
        if (chosen.isEmpty()) {
            removeAll();
            add(brand(), new H2("Service unavailable"), new Anchor("booking", "Browse services"));
            return;
        }
        service.setValue(chosen.get());
        service.setReadOnly(key.isPresent());
    }

    private void updatePeople() {
        person.clear();
        var choices = service.isEmpty() ? List.<PersonRecord>of() : bookings.specialists(service.getValue().getId());
        person.setItems(choices);
        if (!choices.isEmpty()) person.setValue(choices.getFirst());
        else updateSlots();
    }

    private void updateSlots() {
        selected = null;
        submit.setEnabled(false);
        slots.removeAll();
        feedback.setText("");
        for (var slot : available()) {
            var choice = new Button(slot.start().toLocalTime().toString());
            choice.addClickListener(e -> {
                slots.getChildren().forEach(b -> ((Button) b).removeThemeVariants(ButtonVariant.LUMO_PRIMARY));
                choice.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
                selected = slot;
                feedback.setText("Selected " + slot.start().toLocalTime() + " – " + slot.end().toLocalTime());
                submit.setEnabled(true);
            });
            slots.add(choice);
        }
        if (slots.getComponentCount() == 0) slots.add(new Span("No times available. Try another date or specialist."));
    }

    private List<Slot> available() {
        if (date.isEmpty() || date.isInvalid() || service.isEmpty() || person.isEmpty()) return List.of();
        return bookings.availableSlots(service.getValue().getId(), person.getValue().getId(), date.getValue());
    }

    private void book() {
        if (booked || selected == null) return;
        if (name.getValue().isBlank() || email.isEmpty() || email.isInvalid()
                || !email.getValue().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || !consent.getValue()) {
            feedback.setText("Enter your name, a valid email address and accept the terms.");
            submit.setEnabled(true);
            return;
        }
        try {
            var appointment = bookings.bookGuest(service.getValue().getId(), person.getValue().getId(), selected,
                    name.getValue(), email.getValue());
            booked = true;
            removeAll();
            add(brand(), new H1("Appointment confirmed"), new H3(label(service.getValue())),
                    new Paragraph(person.getValue().getName() + " · " + date.getValue() + " · "
                            + selected.start().toLocalTime() + " – " + selected.end().toLocalTime() + " " + ZoneId.systemDefault()),
                    new Paragraph("Keep the link below in case you need to cancel."),
                    new Anchor("cancel?token=" + appointment.getCancellationToken(), "Cancel this appointment"),
                    new Anchor("booking", "Book another appointment"));
        } catch (HookValidationException e) {
            conflict();
        }
    }

    private void conflict() {
        updateSlots();
        feedback.setText("This time is no longer available. Please choose another.");
    }
}
