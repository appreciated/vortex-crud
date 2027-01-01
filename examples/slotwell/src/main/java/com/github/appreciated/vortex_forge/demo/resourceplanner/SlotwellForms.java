package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.FormLogic;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component.EntityComboBoxWrapper;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentTypeRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_forge.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqCollection;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormElement;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormSection;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.DSL;
import org.jooq.impl.TableImpl;

import java.time.LocalDateTime;
import java.util.List;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.*;

/** Form route definitions for Slotwell, separated from store and route wiring. */
final class SlotwellForms {

    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> roomForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> appointmentForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> roomDetailForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> personForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> customerForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> typeForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> emailTemplatesForm;

    @SuppressWarnings("unchecked")
    SlotwellForms(DSLContext dsl, CurrentCompany company,
                  JooqDataStore<AppointmentTypeRecord> typeStore,
                  DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> appointmentConfig,
                  DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> typeConfig,
                  DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> customerConfig) {
        roomForm = JooqFormRoute.builder()
                .titleField(ROOM.NAME)
                .fields(List.of(
                        JooqFormElement.of(ROOM.NAME, "route.rooms.labels.name").build(),
                        JooqFormElement.of(ROOM.CAPACITY, "route.rooms.labels.capacity").helperText("route.rooms.labels.capacity.helper").build(),
                        JooqFormElement.of(ROOM.DESCRIPTION, "route.rooms.labels.description").build(),
                        JooqFormElement.of(ROOM.WORKING_HOURS_START, "route.rooms.labels.working_hours_start").build(),
                        JooqFormElement.of(ROOM.WORKING_HOURS_END, "route.rooms.labels.working_hours_end").build(),
                        JooqFormElement.of(ROOM.IS_ACTIVE, "route.rooms.labels.active").build()))
                .build();

        appointmentForm = JooqFormRoute.builder()
                .titleField(APPOINTMENT.START_TIME)
                .dialogFactory(FormSlideFactory.docked())
                .actions(List.of(
                        statusAction("CONFIRMED", "route.appointments.actions.confirm", LucideIcon.CHECK,
                                r -> "SCHEDULED".equals(r.get(APPOINTMENT.STATUS)),
                                ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL),
                        statusAction("COMPLETED", "route.appointments.actions.complete", LucideIcon.CHECK_CHECK,
                                r -> "CONFIRMED".equals(r.get(APPOINTMENT.STATUS)) && r.get(APPOINTMENT.START_TIME).isBefore(LocalDateTime.now()),
                                ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL),
                        statusAction("CONFIRMED", "route.appointments.actions.reopen", LucideIcon.ROTATE_CCW,
                                r -> "CANCELLED".equals(r.get(APPOINTMENT.STATUS)) || "COMPLETED".equals(r.get(APPOINTMENT.STATUS)),
                                ButtonVariant.LUMO_SMALL),
                        statusAction("CANCELLED", "route.appointments.actions.cancel", LucideIcon.CIRCLE_X,
                                r -> "SCHEDULED".equals(r.get(APPOINTMENT.STATUS)) || "CONFIRMED".equals(r.get(APPOINTMENT.STATUS)),
                                ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL)))
                .fields(List.of(
                        JooqFormSection.of("route.appointments.sections.schedule", List.of(
                                JooqFormElement.of(APPOINTMENT.START_TIME, "route.appointments.labels.start").build(),
                                JooqFormElement.of(APPOINTMENT.END_TIME, "route.appointments.labels.end").build(),
                                JooqFormElement.of(APPOINTMENT.APPOINTMENT_TYPE_ID, "route.appointments.labels.type").build(),
                                JooqFormElement.of(APPOINTMENT.ROOM_ID, "route.appointments.labels.room").build(),
                                JooqFormElement.of(APPOINTMENT.PERSON_ID, "route.appointments.labels.person").build()
                        )).build(),
                        JooqFormSection.of("route.appointments.sections.recurrence", List.of(
                                JooqFormElement.of(APPOINTMENT.RECURRENCE_FREQUENCY, "route.appointments.labels.recurrence_frequency").build(),
                                JooqFormElement.of(APPOINTMENT.RECURRENCE_INTERVAL, "route.appointments.labels.recurrence_interval").helperText("route.appointments.labels.recurrence_interval.helper").build(),
                                JooqFormElement.of(APPOINTMENT.RECURRENCE_END_DATE, "route.appointments.labels.recurrence_end_date").helperText("route.appointments.labels.recurrence_end_date.helper").build()
                        )).collapsible(true).opened(true).build()))
                .contextFields(List.of(
                        JooqFormSection.of("route.appointments.sections.customer", List.of(
                                JooqFormElement.of(APPOINTMENT.STATUS, "route.appointments.labels.status").onlyInHistory(true).build(),
                                JooqFormElement.of(APPOINTMENT.CUSTOMER_ID, "route.appointments.labels.customer_id").helperText("route.appointments.labels.customer_id.helper")
                                        .createForm(customerConfig, JooqFormRoute.builder()
                                                .titleField(CUSTOMER.NAME)
                                                .writeRoles(List.of("admin", "manager", "staff"))
                                                .fields(List.of(
                                                        JooqFormElement.of(CUSTOMER.NAME, "route.customers.labels.name").build(),
                                                        JooqFormElement.of(CUSTOMER.EMAIL, "route.customers.labels.email").helperText("route.appointments.labels.customer_email.helper").build(),
                                                        JooqFormElement.of(CUSTOMER.PHONE, "route.customers.labels.phone").build(),
                                                        JooqFormElement.of(CUSTOMER.NOTES, "route.customers.labels.notes").build()))
                                                .build())
                                        .build()
                        )).build()))
                .formLogic(FormLogic.typed((binder, fields, entity, context) -> {
                    var typeWrapper = fields.get(APPOINTMENT.APPOINTMENT_TYPE_ID, EntityComboBoxWrapper.class);
                    var startPicker = fields.get(APPOINTMENT.START_TIME, DateTimePicker.class);
                    var endPicker = fields.get(APPOINTMENT.END_TIME, DateTimePicker.class);
                    var roomWrapper = fields.get(APPOINTMENT.ROOM_ID, EntityComboBoxWrapper.class);
                    var personWrapper = fields.get(APPOINTMENT.PERSON_ID, EntityComboBoxWrapper.class);

                    // Appointments without an email address, or of a deleted customer, only have a name
                    fields.get(APPOINTMENT.CUSTOMER_ID, EntityComboBoxWrapper.class).map(EntityComboBoxWrapper::getComponent).ifPresent(component -> {
                        var customer = (ComboBox<?>) component;
                        String name = ((TableRecord<?>) entity).get(APPOINTMENT.CUSTOMER_NAME);
                        if (customer.isEmpty() && name != null) {
                            customer.setPlaceholder(name);
                        }
                    });

                    // Auto-calculation Logic
                    if (typeWrapper.isPresent() && startPicker.isPresent() && endPicker.isPresent()) {
                        Runnable recalculateEnd = () -> {
                            Integer typeId = (Integer) typeWrapper.get().getValue();
                            LocalDateTime start = startPicker.get().getValue();
                            if (typeId != null && start != null) {
                                var typeRecord = typeStore.getRecordById(typeId);
                                if (typeRecord != null && typeRecord.getDurationMinutes() != null) {
                                    endPicker.get().setValue(start.plusMinutes(typeRecord.getDurationMinutes()));
                                }
                            }
                        };
                        fields.onChange(APPOINTMENT.APPOINTMENT_TYPE_ID, recalculateEnd);
                        fields.onChange(APPOINTMENT.START_TIME, recalculateEnd);
                    }

                    // Dynamic Filtering Logic
                    if (roomWrapper.isPresent() && personWrapper.isPresent() && startPicker.isPresent() && endPicker.isPresent()) {
                        ComboBox<Object> personComboBox = (ComboBox<Object>) personWrapper.get().getComponent();
                        Runnable updatePersons = () -> {
                            Integer roomId = (Integer) roomWrapper.get().getValue();
                            LocalDateTime start = startPicker.get().getValue();
                            LocalDateTime end = endPicker.get().getValue();

                            Condition available = PERSON.COMPANY_ID.eq(company.id()).and(PERSON.IS_ACTIVE.eq(true));
                            if (roomId != null && start != null && end != null) {
                                available = available.andNotExists(DSL.selectOne()
                                        .from(APPOINTMENT)
                                        .where(APPOINTMENT.PERSON_ID.eq(PERSON.ID))
                                        .and(APPOINTMENT.START_TIME.lessThan(end))
                                        .and(APPOINTMENT.END_TIME.greaterThan(start))
                                        .and(APPOINTMENT.STATUS.ne("CANCELLED")));
                            }
                            Condition condition = available;
                            personComboBox.setItems(query -> dsl.selectFrom(PERSON).where(condition)
                                    .and(PERSON.NAME.containsIgnoreCase(query.getFilter().orElse("")))
                                    .orderBy(PERSON.ID).offset(query.getOffset()).limit(query.getLimit())
                                    .fetch().stream().map(Object.class::cast));
                        };
                        fields.onChange(APPOINTMENT.ROOM_ID, updatePersons);
                        fields.onChange(APPOINTMENT.START_TIME, updatePersons);
                        fields.onChange(APPOINTMENT.END_TIME, updatePersons);
                    }

                    // Show recurrence interval & end date only when the appointment repeats, with matching unit suffix
                    var freqSelect = fields.get(APPOINTMENT.RECURRENCE_FREQUENCY, Select.class);
                    var intervalField = fields.get(APPOINTMENT.RECURRENCE_INTERVAL, IntegerField.class);
                    var recurrenceEndPicker = fields.get(APPOINTMENT.RECURRENCE_END_DATE, DateTimePicker.class);
                    if (freqSelect.isPresent() && intervalField.isPresent() && recurrenceEndPicker.isPresent()) {
                        Runnable updateRecurrence = () -> {
                            Object freq = freqSelect.get().getValue();
                            boolean repeats = freq != null && !"NONE".equals(freq.toString());
                            intervalField.get().setVisible(repeats);
                            recurrenceEndPicker.get().setVisible(repeats);
                            if (repeats) {
                                String unitKey = switch (freq.toString()) {
                                    case "DAILY" -> "route.appointments.recurrence.unit.daily";
                                    case "WEEKLY" -> "route.appointments.recurrence.unit.weekly";
                                    case "MONTHLY" -> "route.appointments.recurrence.unit.monthly";
                                    case "YEARLY" -> "route.appointments.recurrence.unit.yearly";
                                    default -> null;
                                };
                                intervalField.get().setSuffixComponent(unitKey != null
                                        ? new Span(intervalField.get().getTranslation(unitKey)) : null);
                                if (intervalField.get().getValue() == null || intervalField.get().getValue() < 1) {
                                    intervalField.get().setValue(1);
                                }
                            }
                        };
                        intervalField.get().setMin(1);
                        fields.onChange(APPOINTMENT.RECURRENCE_FREQUENCY, updateRecurrence);
                        updateRecurrence.run();
                    }
                }))
                .build();

        roomDetailForm = JooqFormRoute.builder()
                .titleField(ROOM.NAME)
                .fields(List.of(
                        JooqFormElement.of(ROOM.NAME, "route.rooms.labels.name").readOnly(true).build(),
                        JooqFormElement.of(ROOM.CAPACITY, "route.rooms.labels.capacity").readOnly(true).build(),
                        JooqCollection.builder()
                                .label("route.rooms.labels.appointments")
                                .field(APPOINTMENT.START_TIME)
                                .listFactory(new ListCollectionFactory<>())
                                .dataStoreConfig(appointmentConfig)
                                .form(appointmentForm)
                                .oneToMany(new JooqOneToMany(APPOINTMENT.ROOM_ID))
                                .children(List.of(APPOINTMENT.START_TIME, APPOINTMENT.END_TIME, APPOINTMENT.STATUS))
                                .titleField(APPOINTMENT.START_TIME)
                                .build()))
                .build();

        personForm = JooqFormRoute.builder()
                .titleField(PERSON.NAME)
                .fields(List.of(
                        JooqFormElement.of(PERSON.NAME, "route.persons.labels.name").build(),
                        JooqFormElement.of(PERSON.EMAIL, "route.persons.labels.email").build(),
                        JooqFormElement.of(PERSON.TITLE, "route.persons.labels.title").build(),
                        JooqFormElement.of(PERSON.USER_ID, "route.persons.labels.user").build(),
                        JooqFormElement.of(PERSON.WORKING_HOURS_START, "route.persons.labels.working_hours_start").build(),
                        JooqFormElement.of(PERSON.WORKING_HOURS_END, "route.persons.labels.working_hours_end").build(),
                        JooqFormElement.of(PERSON.IS_ACTIVE, "route.persons.labels.active").build(),
                        JooqCollection.builder()
                                .label("route.persons.labels.services")
                                .field(APPOINTMENT_TYPE.NAME)
                                .listFactory(new ListCollectionFactory<>())
                                .dataStoreConfig(typeConfig)
                                .manyToMany(new JooqManyToMany<>(
                                        PERSON_APPOINTMENT_TYPE.PERSON_ID,
                                        PERSON_APPOINTMENT_TYPE.APPOINTMENT_TYPE_ID,
                                        APPOINTMENT_TYPE.ID,
                                        PERSON_APPOINTMENT_TYPE))
                                .children(List.of(APPOINTMENT_TYPE.NAME, APPOINTMENT_TYPE.DURATION_MINUTES))
                                .emptyMessage("route.persons.labels.services-empty")
                                .titleField(APPOINTMENT_TYPE.NAME)
                                .build()))
                .build();

        customerForm = JooqFormRoute.builder()
                .titleField(CUSTOMER.NAME)
                .fields(List.of(
                        JooqFormElement.of(CUSTOMER.NAME, "route.customers.labels.name").build(),
                        JooqFormElement.of(CUSTOMER.EMAIL, "route.customers.labels.email").build(),
                        JooqFormElement.of(CUSTOMER.PHONE, "route.customers.labels.phone").build(),
                        JooqFormElement.of(CUSTOMER.NOTES, "route.customers.labels.notes").build(),
                        JooqFormElement.of(CUSTOMER.TERMS_ACCEPTED_AT, "route.customers.labels.terms_accepted_at").helperText("route.customers.labels.terms_accepted_at.helper").readOnly(true).build(),
                        JooqFormElement.of(CUSTOMER.CREATED_AT, "route.customers.labels.created_at").readOnly(true).build(),
                        JooqCollection.builder()
                                .label("route.customers.labels.appointments")
                                .field(APPOINTMENT.START_TIME)
                                .listFactory(new ListCollectionFactory<>())
                                .dataStoreConfig(appointmentConfig)
                                .form(appointmentForm)
                                .oneToMany(new JooqOneToMany(APPOINTMENT.CUSTOMER_ID))
                                .children(List.of(APPOINTMENT.START_TIME, APPOINTMENT.APPOINTMENT_TYPE_ID, APPOINTMENT.STATUS))
                                .titleField(APPOINTMENT.START_TIME)
                                .build()))
                .build();

        typeForm = JooqFormRoute.builder()
                .titleField(APPOINTMENT_TYPE.NAME)
                .actions(List.of(copyBookingLinkAction(company)))
                .fields(List.of(
                        JooqFormElement.of(APPOINTMENT_TYPE.NAME, "route.types.labels.name").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.DURATION_MINUTES, "route.types.labels.duration").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.PRICE, "route.types.labels.price").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.REQUIRES_ROOM, "route.types.labels.requires_room").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.IS_ACTIVE, "route.types.labels.active").build()))
                .build();

        emailTemplatesForm = JooqFormRoute.builder()
                .titleField(EMAIL_TEMPLATES.NAME)
                .fields(List.of(
                        JooqFormElement.of(EMAIL_TEMPLATES.NAME, "route.email_templates.labels.name").build(),
                        JooqFormElement.of(EMAIL_TEMPLATES.TEMPLATE_TYPE, "route.email_templates.labels.type").build(),
                        JooqFormElement.of(EMAIL_TEMPLATES.SUBJECT, "route.email_templates.labels.subject").span(2).build(),
                        JooqFormElement.of(EMAIL_TEMPLATES.BODY, "route.email_templates.labels.body").build()))
                .build();
    }

    private static RouteAction<TableField<?, ?>, TableRecord<?>> copyBookingLinkAction(CurrentCompany company) {
        return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .componentFactory(() -> {
                    Button button = new Button(LucideIcon.LINK.create());
                    button.setText(button.getTranslation("booking.links.copy"));
                    return button;
                })
                .handler(context -> {
                    Object selected = context.selectedEntities() != null && !context.selectedEntities().isEmpty()
                            ? context.selectedEntities().getFirst() : null;
                    if (selected instanceof AppointmentTypeRecord service && service.getId() != null) {
                        var ui = com.vaadin.flow.component.UI.getCurrent();
                        if (ui != null) {
                            String copied = ui.getTranslation("booking.links.copied");
                            ui.getPage().executeJs(
                                    "navigator.clipboard && navigator.clipboard.writeText(window.location.origin + '/' + $0 + '/booking?service=' + $1)",
                                    company.current().getSlug(), service.getId());
                            com.vaadin.flow.component.notification.Notification.show(copied);
                        }
                    }
                })
                .build();
    }

    private static RouteAction<TableField<?, ?>, TableRecord<?>> statusAction(
            String status, String label, LucideIcon icon,
            com.vaadin.flow.function.SerializablePredicate<TableRecord<?>> visibleWhen,
            ButtonVariant... variants) {
        return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .visibleWhen(visibleWhen)
                .componentFactory(() -> {
                    Button button = new Button(icon.create());
                    button.setText(button.getTranslation(label));
                    button.addThemeVariants(variants);
                    return button;
                })
                .handler(context -> context.updateSelected(AppointmentRecord.class, appointment -> appointment.setStatus(status)))
                .build();
    }
}
