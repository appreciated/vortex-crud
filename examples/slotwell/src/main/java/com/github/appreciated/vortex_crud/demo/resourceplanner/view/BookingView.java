package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.vaadin.flow.i18n.I18NProvider;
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
@AnonymousAllowed
public class BookingView extends VerticalLayout implements BeforeEnterObserver, HasDynamicTitle {
    private final AppointmentBusinessService bookings;
    private final ComboBox<AppointmentTypeRecord> service = new ComboBox<>(getTranslation("booking.service"));
    private final ComboBox<PersonRecord> person = new ComboBox<>(getTranslation("booking.specialist"));
    private final SlotPicker times = new SlotPicker(LocalDate.now().plusDays(1), this::available, this::select);
    private final Span feedback = new Span();
    private final TextField name = new TextField(getTranslation("booking.name"));
    private final EmailField email = new EmailField(getTranslation("booking.email"));
    private final Checkbox consent = new Checkbox();
    private final Button submit = new Button(getTranslation("booking.confirm"), e -> book());
    private Slot selected;
    private boolean booked;

    public BookingView(VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config,
                       AppointmentBusinessService bookings) {
        this.bookings = bookings;
        var settings = (SettingsRecord) config.configuration().routes().get("settings").dataStoreInstance().getRecordById(1);
        consent.setLabel(settings == null ? getTranslation("booking.terms") : settings.getUserAgreementText());
        setMaxWidth("760px");
        addClassName("slotwell-booking");
        getStyle().set("margin", "4vh auto").set("padding", "clamp(18px, 4vw, 48px)")
                .set("border-radius", "24px");
        service.setItemLabelGenerator(type -> label(this, type));
        service.setItems(query -> bookings.activeTypes(query.getFilter().orElse(""), query.getOffset(), query.getLimit()).stream());
        service.setRequired(true);
        person.setItemLabelGenerator(PersonRecord::getName);
        person.setRequired(true);
        name.setRequired(true);
        email.setRequired(true);
        name.setMaxLength(100);
        email.setMaxLength(100);
        service.addValueChangeListener(e -> updatePeople());
        person.addValueChangeListener(e -> times.refresh());
        feedback.getElement().setAttribute("role", "status");
        submit.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submit.setDisableOnClick(true);
        submit.setEnabled(false);
        add(brand(), new H1(getPageTitle()), pair(service, person), times, pair(name, email),
                consent, feedback, submit);
    }

    @Override
    public String getPageTitle() {
        return getTranslation("booking.title");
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

    private static String label(Component view, AppointmentTypeRecord type) {
        return type.getName() + " \u00b7 " + view.getTranslation("booking.minutes", type.getDurationMinutes());
    }

    public static Component links(AppointmentBusinessService bookings) {
        var list = new VerticalLayout(new H2(I18NProvider.translate("booking.links.title")),
                new Paragraph(I18NProvider.translate("booking.links.hint")),
                shareLink("booking", I18NProvider.translate("booking.links.all")));
        var links = new Grid<AppointmentTypeRecord>();
        links.addComponentColumn(type -> shareLink("booking?service=" + type.getId(), label(list, type)));
        links.setItems(query -> bookings.activeTypes("", query.getOffset(), query.getLimit()).stream());
        links.setSelectionMode(Grid.SelectionMode.NONE);
        links.setHeight("60vh");
        list.add(links);
        return list;
    }

    private static Component shareLink(String href, String title) {
        var link = new Anchor(href, title);
        var copy = new Button(I18NProvider.translate("booking.links.copy"));
        copy.getElement().executeJs("""
                this.addEventListener('click', async () => {
                    try {
                        await navigator.clipboard.writeText($0.href);
                        this.textContent = $2;
                    } catch {
                        this.textContent = $3;
                    }
                    setTimeout(() => this.textContent = $1, 2500);
                });
                """, link.getElement(), copy.getText(), I18NProvider.translate("booking.links.copied"), I18NProvider.translate("booking.links.copy-failed"));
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
            add(brand(), new H2(getTranslation("booking.unavailable")), new Anchor("booking", getTranslation("booking.browse")));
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
        else times.refresh();
    }

    private void select(Slot slot) {
        selected = slot;
        feedback.setText(slot == null ? "" : getTranslation("booking.selected", time(slot.start(), slot.end())));
        submit.setEnabled(slot != null);
    }

    static String time(LocalDateTime start, LocalDateTime end) {
        return start.toLocalTime() + " – " + end.toLocalTime();
    }

    private List<Slot> available(LocalDate date) {
        return service.isEmpty() || person.isEmpty() ? List.of()
                : bookings.availableSlots(service.getValue().getId(), person.getValue().getId(), date);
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
            var appointment = bookings.bookGuest(service.getValue().getId(), person.getValue().getId(), selected,
                    name.getValue(), email.getValue());
            booked = true;
            removeAll();
            add(brand(), new H1(getTranslation("booking.confirmed")), new H3(label(this, service.getValue())),
                    new Paragraph(person.getValue().getName() + " · " + selected.start().toLocalDate() + " · "
                            + time(selected.start(), selected.end()) + " " + ZoneId.systemDefault()),
                    new Paragraph(getTranslation("booking.keep-link")),
                    new Anchor("my-appointment?token=" + appointment.getCancellationToken(), getTranslation("booking.change")),
                    new Anchor("booking", getTranslation("booking.another")));
        } catch (HookValidationException e) {
            conflict();
        }
    }

    private void conflict() {
        times.refresh();
        feedback.setText(getTranslation("booking.errors.taken"));
    }
}
