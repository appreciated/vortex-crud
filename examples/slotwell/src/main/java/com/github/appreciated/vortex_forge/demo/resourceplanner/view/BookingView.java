package com.github.appreciated.vortex_forge.demo.resourceplanner.view;

import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentTypeRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.PersonRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.CompanyRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService.Slot;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.*;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import io.github.dr0idbot.vlucide.LucideIcon;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.*;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.SortedMap;
import java.util.TreeMap;

/** The link names the company, because guests have no account. Without one it shows all companies. */
@Route(":company/booking")
@RouteAlias("booking")
@AnonymousAllowed
public class BookingView extends VerticalLayout implements BeforeEnterObserver, HasDynamicTitle {
    private final AppointmentBusinessService bookings;
    private final CurrentCompany companies;
    private final ComboBox<AppointmentTypeRecord> service = new ComboBox<>(getTranslation("booking.service"));
    private final ComboBox<PersonRecord> person = new ComboBox<>(getTranslation("booking.specialist"));
    private final SlotPicker times = new SlotPicker(LocalDate.now().plusDays(1), this::available, this::select);
    private final Span feedback = new Span();
    private final TextField name = new TextField(getTranslation("booking.name"));
    private final EmailField email = new EmailField(getTranslation("booking.email"));
    private final Checkbox consent = new Checkbox();
    private final Button submit = new Button(getTranslation("booking.confirm"), e -> book());

    private final H1 serviceTitle = new H1();
    private final Paragraph serviceDescription = new Paragraph();
    private final Span priceDisplay = new Span();
    private final Span durationValue = new Span();
    private final Span specialistValue = new Span();
    private final Div selectedSlotRow;
    private final Span selectedSlotValue = new Span();

    private final Div brand = new Div();

    private CompanyRecord company;
    private Slot selected;
    private boolean booked;

    public BookingView(AppointmentBusinessService bookings, CurrentCompany companies) {
        this.bookings = bookings;
        this.companies = companies;

        setMaxWidth("960px");
        setPadding(false);
        setSpacing(false);
        addClassName("slotwell-booking");
        getStyle().set("margin", "4vh auto");

        service.setItemLabelGenerator(type -> label(this, type));
        service.setRequired(true);
        service.setWidthFull();

        person.setItemLabelGenerator(PersonRecord::getName);
        person.setRequired(true);
        person.setWidthFull();

        name.setRequired(true);
        email.setRequired(true);
        name.setMaxLength(100);
        email.setMaxLength(100);
        name.setWidthFull();
        email.setWidthFull();

        service.addValueChangeListener(e -> {
            updateServiceSummary();
            updatePeople();
        });
        person.addValueChangeListener(e -> {
            specialistValue.setText(person.isEmpty() ? "" : person.getValue().getName());
            times.refresh();
        });

        feedback.getElement().setAttribute("role", "status");
        submit.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submit.setDisableOnClick(true);
        submit.setEnabled(false);

        serviceDescription.addClassName("booking-summary-desc");
        priceDisplay.addClassName("booking-price");

        Div facts = new Div();
        facts.addClassName("booking-facts");
        facts.add(
                factRow(LucideIcon.CLOCK, durationValue),
                factRow(LucideIcon.USER, specialistValue),
                factRow(LucideIcon.GLOBE, new Span(ZoneId.systemDefault().getId()))
        );
        selectedSlotRow = factRow(LucideIcon.CALENDAR, selectedSlotValue);
        selectedSlotRow.setVisible(false);
        facts.add(selectedSlotRow);

        Div summaryPanel = new Div(brand, service, serviceTitle, serviceDescription, priceDisplay, facts);
        summaryPanel.addClassName("booking-summary");

        Hr divider = new Hr();
        divider.addClassName("booking-divider");

        Div formPanel = new Div(
                new H2(getPageTitle()),
                person,
                times,
                divider,
                pair(name, email),
                consent,
                feedback,
                submit
        );
        formPanel.addClassName("booking-form");

        Div grid = new Div(summaryPanel, formPanel);
        grid.addClassName("slotwell-booking-grid");
        add(grid);
    }

    private static Div factRow(LucideIcon icon, Span value) {
        var svg = icon.create();
        svg.setSize("16px");
        svg.getElement().setAttribute("aria-hidden", "true");
        Div row = new Div(svg, value);
        row.addClassName("booking-fact");
        return row;
    }

    private void updateServiceSummary() {
        AppointmentTypeRecord type = service.getValue();
        if (type == null) {
            serviceTitle.setText(getPageTitle());
            serviceDescription.setVisible(false);
            priceDisplay.setVisible(false);
            durationValue.setText("");
            return;
        }
        serviceTitle.setText(type.getName());
        boolean hasDesc = type.getDescription() != null && !type.getDescription().isBlank();
        serviceDescription.setText(hasDesc ? type.getDescription() : "");
        serviceDescription.setVisible(hasDesc);

        durationValue.setText(getTranslation("booking.minutes", type.getDurationMinutes()));

        String formattedPrice = formatPrice(type.getPrice());
        priceDisplay.setText(formattedPrice);
        priceDisplay.setVisible(!formattedPrice.isEmpty());
    }

    private String formatPrice(BigDecimal price) {
        if (price == null || price.signum() <= 0) {
            return "";
        }
        Locale locale = getLocale() != null ? getLocale() : Locale.GERMANY;
        NumberFormat format = NumberFormat.getCurrencyInstance(locale);
        format.setCurrency(Currency.getInstance("EUR"));
        return format.format(price);
    }

    @Override
    public String getPageTitle() {
        return getTranslation("booking.title");
    }

    static Div brand(String name) {
        var brand = new Div(new Image("VAADIN/branding/logo.png", ""), new Span(name));
        brand.addClassName("slotwell-brand");
        return brand;
    }

    private static Div pair(Component a, Component b) {
        var row = new Div(a, b);
        row.setWidthFull();
        row.getStyle().set("display", "grid").set("gap", "16px")
                .set("grid-template-columns", "repeat(auto-fit, minmax(min(100%, 220px), 1fr))");
        return row;
    }

    private static String label(Component view, AppointmentTypeRecord type) {
        return type.getName() + " \u00b7 " + view.getTranslation("booking.minutes", type.getDurationMinutes());
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        var slug = event.getRouteParameters().get("company");
        if (slug.isEmpty()) {
            showCompanies();
            return;
        }
        company = companies.bySlug(slug.get()).orElse(null);
        if (company == null) {
            showUnavailable("Slotwell", "booking", "booking.browse-companies");
            return;
        }
        var key = event.getLocation().getQueryParameters().getSingleParameter("service");
        var chosen = key.isEmpty() ? bookings.activeTypes(company.getId(), "", 0, 1).stream().findFirst()
                : key.filter(id -> id.matches("[0-9]{1,9}")).map(Integer::valueOf).flatMap(id -> bookings.activeType(company.getId(), id));
        if (chosen.isEmpty()) {
            showUnavailable(company.getName(), link(), "booking.browse");
            return;
        }
        brand.removeAll();
        brand.add(brand(company.getName()));
        consent.setLabel(bookings.terms(company.getId()).orElseGet(() -> getTranslation("booking.terms")));
        service.setItems(query -> bookings.activeTypes(company.getId(), query.getFilter().orElse(""), query.getOffset(), query.getLimit()).stream());
        service.setValue(chosen.get());
        service.setReadOnly(key.isPresent());
        service.setVisible(key.isEmpty());
        updateServiceSummary();
    }

    private String link() {
        return company.getSlug() + "/booking";
    }

    private void showCompanies() {
        removeAll();
        var list = new Grid<CompanyRecord>();
        list.addComponentColumn(row -> new Anchor(row.getSlug() + "/booking", row.getName()));
        list.setItems(query -> companies.page(query.getOffset(), query.getLimit()).stream());
        list.setSelectionMode(Grid.SelectionMode.NONE);
        list.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        list.setWidthFull();
        list.setHeight("50vh");
        list.getStyle().set("background", "transparent").set("--vaadin-grid-cell-background-color", "transparent");
        Div choice = new Div(brand("Slotwell"), new H2(getTranslation("booking.choose-company")), list);
        choice.addClassName("booking-confirmation");
        choice.setWidthFull();
        add(choice);
    }

    private void showUnavailable(String name, String link, String label) {
        removeAll();
        Div unavailable = new Div(brand(name), new H2(getTranslation("booking.unavailable")), new Anchor(link, getTranslation(label)));
        unavailable.addClassName("booking-confirmation");
        add(unavailable);
    }

    private void updatePeople() {
        person.clear();
        var choices = service.isEmpty() ? List.<PersonRecord>of() : bookings.specialists(company.getId(), service.getValue().getId());
        person.setItems(choices);
        if (!choices.isEmpty()) person.setValue(choices.getFirst());
        else {
            specialistValue.setText("");
            times.refresh();
        }
    }

    private void select(Slot slot) {
        selected = slot;
        feedback.setText(slot == null ? "" : getTranslation("booking.selected", time(slot.start(), slot.end())));
        if (slot != null) {
            selectedSlotValue.setText(slot.start().toLocalDate() + " \u00b7 " + time(slot.start(), slot.end()));
            selectedSlotRow.setVisible(true);
        } else {
            selectedSlotRow.setVisible(false);
        }
        submit.setEnabled(slot != null);
    }

    static String time(LocalDateTime start, LocalDateTime end) {
        return start.toLocalTime() + " – " + end.toLocalTime();
    }

    private SortedMap<LocalDate, List<Slot>> available(LocalDate from) {
        return service.isEmpty() || person.isEmpty() ? new TreeMap<>()
                : bookings.nextAvailableDays(company.getId(), service.getValue().getId(), person.getValue().getId(), from, SlotPicker.DAYS);
    }

    private void book() {
        if (booked || selected == null) return;
        if (name.getValue().isBlank() || email.isEmpty() || email.isInvalid()
                || !email.getValue().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || !consent.getValue()) {
            feedback.setText(getTranslation("booking.errors.incomplete"));
            submit.setEnabled(true);
            return;
        }
        try {
            var appointment = bookings.bookGuest(company.getId(), service.getValue().getId(), person.getValue().getId(), selected,
                    name.getValue(), email.getValue());
            booked = true;
            removeAll();
            Div confirmed = new Div(
                    brand(company.getName()),
                    new H1(getTranslation("booking.confirmed")),
                    new H3(label(this, service.getValue())),
                    new Paragraph(person.getValue().getName() + " · " + selected.start().toLocalDate() + " · "
                            + time(selected.start(), selected.end()) + " " + ZoneId.systemDefault()),
                    new Paragraph(getTranslation("booking.keep-link")),
                    new Anchor(company.getSlug() + "/my-appointment?token=" + appointment.getCancellationToken(), getTranslation("booking.change")),
                    new Anchor(link(), getTranslation("booking.another"))
            );
            confirmed.addClassName("booking-confirmation");
            add(confirmed);
        } catch (HookValidationException e) {
            conflict();
        }
    }

    private void conflict() {
        times.refresh();
        feedback.setText(getTranslation("booking.errors.taken"));
    }
}
