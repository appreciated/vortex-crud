package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.ResourcePlannerConfig;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.*;

@Route("booking")
@PageTitle("Book an appointment")
@AnonymousAllowed
public class BookingView extends VerticalLayout implements BeforeEnterObserver {
    private final ReflectionService<TableField<?, ?>> fields;
    private final VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> appointments, types, people, rooms, qualifications;
    private final ComboBox<TableRecord<?>> service = new ComboBox<>("Service");
    private final ComboBox<TableRecord<?>> person = new ComboBox<>("Specialist");
    private final DatePicker date = new DatePicker("Date");
    private final Div slots = new Div();
    private final Span feedback = new Span();
    private final TextField name = new TextField("Your name");
    private final EmailField email = new EmailField("Email address");
    private final Checkbox consent = new Checkbox();
    private final Button submit = new Button("Confirm appointment", e -> book());
    private Slot selected;
    private boolean booked;

    record Slot(LocalDateTime start, LocalDateTime end, Integer room) {}

    public BookingView(VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config,
                       ResourcePlannerConfig planner, ReflectionService<TableField<?, ?>> fields) {
        this.fields = fields;
        var routes = config.configuration().routes();
        appointments = store(routes.get("appointments"));
        types = store(routes.get("types"));
        people = store(routes.get("persons"));
        rooms = store(routes.get("rooms"));
        qualifications = planner.qualifications().dataStoreInstance();
        var settings = store(routes.get("settings")).getRecordById(1);
        consent.setLabel(settings == null ? "I agree to the booking terms." :
                fields.getString(settings, SETTINGS.USER_AGREEMENT_TEXT));
        setMaxWidth("760px");
        addClassName("slotwell-booking");
        getStyle().set("margin", "4vh auto").set("padding", "clamp(18px, 4vw, 48px)")
                .set("border-radius", "24px");
        service.setItemLabelGenerator(t -> label(t, fields));
        service.setItems(active(types, APPOINTMENT_TYPE.IS_ACTIVE));
        service.setRequired(true);
        person.setItemLabelGenerator(p -> fields.getString(p, PERSON.NAME));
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

    private static Div brand() {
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

    @SuppressWarnings("unchecked")
    private static VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store(
            com.github.appreciated.vortex_crud.core.config.model.RouteRenderer<?, ?, ?> route) {
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) route.dataStoreInstance();
    }

    private static List<TableRecord<?>> active(VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store,
                                                 TableField<?, ?> flag) {
        return store.getRecordsFromTableWhereColumnEquals(flag, true, 0, Integer.MAX_VALUE);
    }

    private static String label(TableRecord<?> type, ReflectionService<TableField<?, ?>> fields) {
        return fields.getString(type, APPOINTMENT_TYPE.NAME) + " · " +
                fields.getString(type, APPOINTMENT_TYPE.DURATION_MINUTES) + " min";
    }

    public static Component links(VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> types,
                                  ReflectionService<TableField<?, ?>> fields) {
        var list = new VerticalLayout(new H2("Booking links"),
                new Paragraph("Share a link with a guest. No account is required."),
                shareLink("booking", "All services"));
        for (var type : active(types, APPOINTMENT_TYPE.IS_ACTIVE)) {
            list.add(shareLink("booking?service=" + fields.getId(type), label(type, fields)));
        }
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
        var choices = active(types, APPOINTMENT_TYPE.IS_ACTIVE);
        var chosen = choices.stream().filter(t -> key.isEmpty() || fields.getId(t).toString().equals(key.get())).findFirst();
        if (chosen.isEmpty()) {
            removeAll();
            add(brand(), new H2("Service unavailable"), new Anchor("booking", "Browse services"));
            return;
        }
        service.setValue(chosen.get());
        service.setReadOnly(key.isPresent());
    }

    private List<TableRecord<?>> specialists(Object type) {
        var ids = qualifications.getRecordsFromTableWhereColumnEquals(
                PERSON_APPOINTMENT_TYPE.APPOINTMENT_TYPE_ID, type, 0, Integer.MAX_VALUE).stream()
                .map(row -> fields.getValue(row, PERSON_APPOINTMENT_TYPE.PERSON_ID)).toList();
        return active(people, PERSON.IS_ACTIVE).stream().filter(p -> ids.contains(fields.getId(p))).toList();
    }

    private void updatePeople() {
        person.clear();
        var choices = service.isEmpty() ? List.<TableRecord<?>>of() : specialists(fields.getId(service.getValue()));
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
        var type = types.getRecordById(fields.getId(service.getValue()));
        var specialist = people.getRecordById(fields.getId(person.getValue()));
        if (type == null || specialist == null || !Boolean.TRUE.equals(fields.getValue(type, APPOINTMENT_TYPE.IS_ACTIVE))
                || !Boolean.TRUE.equals(fields.getValue(specialist, PERSON.IS_ACTIVE))) return List.of();
        Integer minutes = (Integer) fields.getValue(type, APPOINTMENT_TYPE.DURATION_MINUTES);
        if (minutes == null || minutes <= 0 || minutes > 1440) return List.of();
        var day = date.getValue();
        var start = day.atTime(time(specialist, PERSON.WORKING_HOURS_START, "09:00"));
        var close = day.atTime(time(specialist, PERSON.WORKING_HOURS_END, "17:00"));
        var needsRoom = Boolean.TRUE.equals(fields.getValue(type, APPOINTMENT_TYPE.REQUIRES_ROOM));
        var spaces = needsRoom ? active(rooms, ROOM.IS_ACTIVE) : List.<TableRecord<?>>of();
        var busy = appointments.getRecordsFromTable(0, Integer.MAX_VALUE).stream()
                .filter(row -> !"CANCELLED".equals(fields.getString(row, APPOINTMENT.STATUS)))
                .filter(row -> overlaps(row, start, close)).toList();
        var result = new ArrayList<Slot>();
        for (var at = start; !at.plusMinutes(minutes).isAfter(close); at = at.plusMinutes(30)) {
            var end = at.plusMinutes(minutes);
            if (!at.isAfter(LocalDateTime.now()) || occupied(busy, APPOINTMENT.PERSON_ID, specialist, at, end)) continue;
            if (!needsRoom) {
                result.add(new Slot(at, end, null));
                continue;
            }
            for (var space : spaces) {
                if (at.toLocalTime().isBefore(time(space, ROOM.WORKING_HOURS_START, "00:00"))
                        || end.toLocalTime().isAfter(time(space, ROOM.WORKING_HOURS_END, "23:59"))
                        || occupied(busy, APPOINTMENT.ROOM_ID, space, at, end)) continue;
                result.add(new Slot(at, end, (Integer) fields.getId(space)));
                break;
            }
        }
        return result;
    }

    private LocalTime time(TableRecord<?> row, TableField<?, ?> column, String fallback) {
        return LocalTime.parse(Objects.requireNonNullElse(fields.getString(row, column), fallback));
    }

    private boolean overlaps(TableRecord<?> row, LocalDateTime start, LocalDateTime end) {
        return ((LocalDateTime) fields.getValue(row, APPOINTMENT.START_TIME)).isBefore(end)
                && ((LocalDateTime) fields.getValue(row, APPOINTMENT.END_TIME)).isAfter(start);
    }

    private boolean occupied(List<TableRecord<?>> busy, TableField<?, ?> column, TableRecord<?> resource,
                             LocalDateTime start, LocalDateTime end) {
        return busy.stream().anyMatch(row -> fields.getId(resource).equals(fields.getValue(row, column))
                && overlaps(row, start, end));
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
            // Serialize competing public submissions within this single-instance demo.
            synchronized (appointments) {
                if (!available().contains(selected) || specialists(fields.getId(service.getValue())).stream()
                        .noneMatch(p -> fields.getId(p).equals(fields.getId(person.getValue())))) {
                    conflict();
                    return;
                }
                var row = appointments.newInstance();
                fields.setValue(row, APPOINTMENT.APPOINTMENT_TYPE_ID, fields.getId(service.getValue()));
                fields.setValue(row, APPOINTMENT.PERSON_ID, fields.getId(person.getValue()));
                fields.setValue(row, APPOINTMENT.ROOM_ID, selected.room());
                fields.setValue(row, APPOINTMENT.START_TIME, selected.start());
                fields.setValue(row, APPOINTMENT.END_TIME, selected.end());
                fields.setValue(row, APPOINTMENT.CUSTOMER_NAME, name.getValue().strip());
                fields.setValue(row, APPOINTMENT.CUSTOMER_EMAIL, email.getValue().strip());
                fields.setValue(row, APPOINTMENT.USER_AGREEMENT_ACCEPTED, true);
                fields.setValue(row, APPOINTMENT.STATUS, "CONFIRMED");
                fields.setValue(row, APPOINTMENT.CREATED_AT, LocalDateTime.now());
                appointments.insertRecord(row);
                booked = true;
            }
            removeAll();
            add(brand(), new H1("Appointment confirmed"), new H3(label(service.getValue(), fields)),
                    new Paragraph(fields.getString(person.getValue(), PERSON.NAME) + " · " + date.getValue() + " · "
                            + selected.start().toLocalTime() + " – " + selected.end().toLocalTime() + " " + ZoneId.systemDefault()));
        } catch (HookValidationException e) {
            conflict();
        }
    }

    private void conflict() {
        updateSlots();
        feedback.setText("This time is no longer available. Please choose another.");
    }
}
