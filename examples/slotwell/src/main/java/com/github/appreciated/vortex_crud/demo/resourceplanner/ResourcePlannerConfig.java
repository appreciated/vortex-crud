package com.github.appreciated.vortex_crud.demo.resourceplanner;

import com.github.appreciated.vortex_crud.core.config.model.I18nValidator;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import org.jooq.impl.DSL;
import org.jooq.Condition;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.security.CurrentUser;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.component.EntityComboBoxWrapper;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.*;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.demo.resourceplanner.view.BookingView;
import com.github.appreciated.vortex_crud.demo.resourceplanner.view.MyAppointmentView;
import com.github.appreciated.vortex_crud.demo.resourceplanner.view.LoadDashboard;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_crud.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.*;
import com.github.appreciated.vortex_crud.security.core.strategy.JoinTableRoleResolutionStrategy;
import com.github.appreciated.vortex_crud.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.security.core.view.LoginView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.*;

@Service
public class ResourcePlannerConfig implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;
    private final AppointmentBusinessService appointmentBusinessService;
    private final VortexCrudTransactions transactions;
    private final CurrentUser currentUser;
    private final DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> qualifications;

    public DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> qualifications() {
        return qualifications;
    }

    public ResourcePlannerConfig(DSLContext dsl, AppointmentBusinessService appointmentBusinessService,
                                 VortexCrudTransactions transactions, CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.dsl = dsl;
        this.appointmentBusinessService = appointmentBusinessService;
        this.transactions = transactions;
        qualifications = JooqDataStoreConfig.of(PERSON_APPOINTMENT_TYPE)
                .dataStoreInstance(new JooqDataStore<>(PERSON_APPOINTMENT_TYPE.getRecordType(), dsl))
                .fields(Map.of()).build();
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        // Hooks
        DataStoreHooks<AppointmentRecord> appointmentHooks = new DataStoreHooks<>();
        appointmentHooks.beforeCreates().add(appointmentBusinessService::availabilityCheck);
        appointmentHooks.beforeCreates().add(appointmentBusinessService::addCancellationToken);
        appointmentHooks.beforeUpdates().add(appointmentBusinessService::availabilityCheck);
        appointmentHooks.afterCreates().add(appointmentBusinessService::onAppointmentCreated);
        appointmentHooks.afterUpdates().add(appointmentBusinessService::sendEmailNotification);

        // Data Stores
        JooqDataStore<RoomRecord> roomStore = new JooqDataStore<>(ROOM.getRecordType(), dsl);
        JooqDataStore<PersonRecord> personStore = new JooqDataStore<>(PERSON.getRecordType(), dsl);
        JooqDataStore<AppointmentTypeRecord> typeStore = new JooqDataStore<>(APPOINTMENT_TYPE.getRecordType(), dsl);
        JooqDataStore<CustomerRecord> customerStore = new JooqDataStore<>(CUSTOMER.getRecordType(), dsl);
        var appointmentStore = new AppointmentDataStore(dsl, appointmentHooks, transactions);
        JooqDataStore<UsersRecord> usersStore = new JooqDataStore<>(USERS.getRecordType(), dsl);
        JooqDataStore<RolesRecord> rolesStore = new JooqDataStore<>(ROLES.getRecordType(), dsl);
        JooqDataStore<UserRolesRecord> userRolesStore = new JooqDataStore<>(USER_ROLES.getRecordType(), dsl);
        JooqDataStore<EmailTemplatesRecord> emailTemplatesStore = new JooqDataStore<>(EMAIL_TEMPLATES.getRecordType(), dsl);
        JooqDataStore<SettingsRecord> settingsStore = new JooqDataStore<>(SETTINGS.getRecordType(), dsl);
        JooqDataStore<NotificationRecord> notificationStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        JooqDataStore<AbsenceRecord> absenceStore = new JooqDataStore<>(ABSENCE.getRecordType(), dsl, DataStoreHooks.<AbsenceRecord>builder()
                .beforeCreate(appointmentBusinessService::checkDays)
                .beforeUpdate(appointmentBusinessService::checkDays)
                .afterCreate(absence -> warnAboutAppointments(absence, notificationStore))
                .afterUpdate(absence -> warnAboutAppointments(absence, notificationStore))
                .build());

        // Configs
        var usersConfig = JooqDataStoreConfig.of(USERS)
                .dataStoreInstance(usersStore)
                .fields(Map.of(
                        USERS.ID, JooqNumericIdField.builder().build(),
                        USERS.USERNAME, JooqEmailField.builder().required(true).build(),
                        USERS.PASSWORD_HASH, JooqPasswordField.builder().required(true).validators(List.of(I18nValidator.maxLength(72))).build(),
                        USERS.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var roomConfig = JooqDataStoreConfig.of(ROOM)
                .dataStoreInstance(roomStore)
                .fields(Map.of(
                        ROOM.ID, JooqNumericIdField.builder().build(),
                        ROOM.NAME, JooqTextField.builder().required(true).build(),
                        ROOM.CAPACITY, JooqIntegerField.builder().build(),
                        ROOM.DESCRIPTION, JooqTextAreaField.builder().build(),
                        ROOM.WORKING_HOURS_START, JooqTextField.builder().build(),
                        ROOM.WORKING_HOURS_END, JooqTextField.builder().build(),
                        ROOM.IS_ACTIVE, JooqCheckboxField.builder().build()))
                .build();

        var personConfig = JooqDataStoreConfig.of(PERSON)
                .dataStoreInstance(personStore)
                .fields(Map.of(
                        PERSON.ID, JooqNumericIdField.builder().build(),
                        PERSON.NAME, JooqTextField.builder().required(true).build(),
                        PERSON.EMAIL, JooqEmailField.builder().build(),
                        PERSON.TITLE, JooqTextField.builder().build(),
                        PERSON.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(PERSON.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        PERSON.WORKING_HOURS_START, JooqTextField.builder().build(),
                        PERSON.WORKING_HOURS_END, JooqTextField.builder().build(),
                        PERSON.IS_ACTIVE, JooqCheckboxField.builder().build()))
                .build();

        var absenceConfig = JooqDataStoreConfig.of(ABSENCE)
                .dataStoreInstance(absenceStore)
                .fields(Map.of(
                        ABSENCE.ID, JooqNumericIdField.builder().build(),
                        ABSENCE.PERSON_ID, JooqReferenceField.builder().dataStore(personStore).field(ABSENCE.PERSON_ID).searchField(PERSON.NAME).children(List.of(PERSON.NAME)).build(),
                        ABSENCE.FIRST_DAY, JooqDateField.builder().required(true).build(),
                        ABSENCE.LAST_DAY, JooqDateField.builder().required(true).build(),
                        ABSENCE.REASON, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build()))
                .build();

        var customerConfig = JooqDataStoreConfig.of(CUSTOMER)
                .dataStoreInstance(customerStore)
                .fields(Map.of(
                        CUSTOMER.ID, JooqNumericIdField.builder().build(),
                        CUSTOMER.NAME, JooqTextField.builder().required(true).build(),
                        CUSTOMER.EMAIL, JooqEmailField.builder().build(),
                        CUSTOMER.PHONE, JooqTextField.builder().build(),
                        CUSTOMER.NOTES, JooqTextAreaField.builder().build(),
                        CUSTOMER.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var typeConfig = JooqDataStoreConfig.of(APPOINTMENT_TYPE)
                .dataStoreInstance(typeStore)
                .fields(Map.of(
                        APPOINTMENT_TYPE.ID, JooqNumericIdField.builder().build(),
                        APPOINTMENT_TYPE.NAME, JooqTextField.builder().required(true).build(),
                        APPOINTMENT_TYPE.DESCRIPTION, JooqTextAreaField.builder().build(),
                        APPOINTMENT_TYPE.DURATION_MINUTES, JooqIntegerField.builder().build(),
                        APPOINTMENT_TYPE.PRICE, JooqBigDecimalField.builder().build(),
                        APPOINTMENT_TYPE.REQUIRES_ROOM, JooqCheckboxField.builder().build(),
                        APPOINTMENT_TYPE.IS_ACTIVE, JooqCheckboxField.builder().build()))
                .build();

        var appointmentConfig = JooqDataStoreConfig.of(APPOINTMENT)
                .dataStoreInstance(appointmentStore)
                .fields(Map.ofEntries(
                        Map.entry(APPOINTMENT.ID, JooqNumericIdField.builder().build()),
                        Map.entry(APPOINTMENT.START_TIME, JooqDateTimePickerField.builder().required(true).build()),
                        Map.entry(APPOINTMENT.END_TIME, JooqDateTimePickerField.builder().required(true).build()),
                        Map.entry(APPOINTMENT.APPOINTMENT_TYPE_ID, JooqReferenceField.builder().dataStore(typeStore).field(APPOINTMENT.APPOINTMENT_TYPE_ID).searchField(APPOINTMENT_TYPE.NAME).children(List.of(APPOINTMENT_TYPE.NAME)).required(true).build()),
                        Map.entry(APPOINTMENT.ROOM_ID, JooqReferenceField.builder().dataStore(roomStore).field(APPOINTMENT.ROOM_ID).searchField(ROOM.NAME).children(List.of(ROOM.NAME)).build()),
                        Map.entry(APPOINTMENT.PERSON_ID, JooqReferenceField.builder().dataStore(personStore).field(APPOINTMENT.PERSON_ID).searchField(PERSON.NAME).children(List.of(PERSON.NAME)).build()),
                        Map.entry(APPOINTMENT.CUSTOMER_ID, JooqReferenceField.builder().dataStore(customerStore).field(APPOINTMENT.CUSTOMER_ID).searchField(CUSTOMER.NAME).children(List.of(CUSTOMER.NAME)).build()),
                        Map.entry(APPOINTMENT.CUSTOMER_NAME, JooqTextField.builder().build()),
                        Map.entry(APPOINTMENT.CUSTOMER_EMAIL, JooqTextField.builder().build()),
                        Map.entry(APPOINTMENT.STATUS, JooqSelectField.builder().values("appointment-status").build()),
                        Map.entry(APPOINTMENT.RECURRENCE_FREQUENCY, JooqSelectField.builder().values("recurrence-frequency").build()),
                        Map.entry(APPOINTMENT.RECURRENCE_INTERVAL, JooqIntegerField.builder().build()),
                        Map.entry(APPOINTMENT.RECURRENCE_END_DATE, JooqDateTimePickerField.builder().build()),
                        Map.entry(APPOINTMENT.RECURRENCE_GROUP_ID, JooqIntegerField.builder().build()),
                        Map.entry(APPOINTMENT.CREATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(APPOINTMENT.USER_AGREEMENT_ACCEPTED, JooqCheckboxField.builder().validators(List.of(new I18nValidator<Boolean>(accepted -> !Boolean.FALSE.equals(accepted), "validation.must-be-accepted"))).build())
                ))
                .build();

        var emailTemplatesConfig = JooqDataStoreConfig.of(EMAIL_TEMPLATES)
                .dataStoreInstance(emailTemplatesStore)
                .fields(Map.of(
                        EMAIL_TEMPLATES.ID, JooqNumericIdField.builder().build(),
                        EMAIL_TEMPLATES.NAME, JooqTextField.builder().required(true).build(),
                        EMAIL_TEMPLATES.SUBJECT, JooqTextField.builder().build(),
                        EMAIL_TEMPLATES.BODY, JooqMarkDownField.builder().build()))
                .build();

        var settingsConfig = JooqDataStoreConfig.of(SETTINGS)
                .dataStoreInstance(settingsStore)
                .fields(Map.of(
                        SETTINGS.ID, JooqNumericIdField.builder().build(),
                        SETTINGS.USER_AGREEMENT_TEXT, JooqTextAreaField.builder().build(),
                        SETTINGS.DEFAULT_EMAIL_TEMPLATE_ID, JooqReferenceField.builder()
                                .dataStore(emailTemplatesStore)
                                .field(SETTINGS.DEFAULT_EMAIL_TEMPLATE_ID)
                                .searchField(EMAIL_TEMPLATES.NAME)
                                .children(List.of(EMAIL_TEMPLATES.NAME, EMAIL_TEMPLATES.SUBJECT))
                                .build(),
                        SETTINGS.CANCELLATION_EMAIL_TEMPLATE_ID, JooqReferenceField.builder()
                                .dataStore(emailTemplatesStore)
                                .field(SETTINGS.CANCELLATION_EMAIL_TEMPLATE_ID)
                                .searchField(EMAIL_TEMPLATES.NAME)
                                .children(List.of(EMAIL_TEMPLATES.NAME, EMAIL_TEMPLATES.SUBJECT))
                                .build(),
                        SETTINGS.STAFF_EMAIL_TEMPLATE_ID, JooqReferenceField.builder()
                                .dataStore(emailTemplatesStore)
                                .field(SETTINGS.STAFF_EMAIL_TEMPLATE_ID)
                                .searchField(EMAIL_TEMPLATES.NAME)
                                .children(List.of(EMAIL_TEMPLATES.NAME, EMAIL_TEMPLATES.SUBJECT))
                                .build()))
                .build();

        var notificationConfig = JooqDataStoreConfig.of(NOTIFICATION)
                .dataStoreInstance(notificationStore)
                .fields(Map.of(
                        NOTIFICATION.ID, JooqNumericIdField.builder().build(),
                        NOTIFICATION.MESSAGE, JooqTextField.builder().build(),
                        NOTIFICATION.MESSAGE_PARAMETERS, JooqTextAreaField.builder().build(),
                        NOTIFICATION.LINK, JooqTextField.builder().build(),
                        NOTIFICATION.IS_READ, JooqCheckboxField.builder().build(),
                        NOTIFICATION.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        // Forms
        var roomForm = JooqFormRoute.builder()
                .titleField(ROOM.NAME)
                .fields(List.of(
                        JooqFormElement.of(ROOM.NAME, "route.rooms.labels.name").build(),
                        JooqFormElement.of(ROOM.CAPACITY, "route.rooms.labels.capacity").build(),
                        JooqFormElement.of(ROOM.DESCRIPTION, "route.rooms.labels.description").build(),
                        JooqFormElement.of(ROOM.WORKING_HOURS_START, "route.rooms.labels.working_hours_start").build(),
                        JooqFormElement.of(ROOM.WORKING_HOURS_END, "route.rooms.labels.working_hours_end").build(),
                        JooqFormElement.of(ROOM.IS_ACTIVE, "route.rooms.labels.active").build()))
                .build();

        var appointmentForm = JooqFormRoute.builder()
                .titleField(APPOINTMENT.START_TIME)
                .actions(List.of(
                        statusAction("CONFIRMED", "route.appointments.actions.confirm", LucideIcon.CHECK, ButtonVariant.LUMO_PRIMARY),
                        statusAction("COMPLETED", "route.appointments.actions.complete", LucideIcon.CIRCLE_CHECK, ButtonVariant.LUMO_SUCCESS),
                        statusAction("CANCELLED", "route.appointments.actions.cancel", LucideIcon.CIRCLE_X, ButtonVariant.LUMO_ERROR)))
                .fields(List.of(
                        JooqFormElement.of(APPOINTMENT.START_TIME, "route.appointments.labels.start").build(),
                        JooqFormElement.of(APPOINTMENT.END_TIME, "route.appointments.labels.end").build(),
                        JooqFormElement.of(APPOINTMENT.APPOINTMENT_TYPE_ID, "route.appointments.labels.type").build(),
                        JooqFormElement.of(APPOINTMENT.ROOM_ID, "route.appointments.labels.room").build(),
                        JooqFormElement.of(APPOINTMENT.PERSON_ID, "route.appointments.labels.person").build(),
                        JooqFormElement.of(APPOINTMENT.CUSTOMER_ID, "route.appointments.labels.customer_id").build(),
                        JooqFormElement.of(APPOINTMENT.CUSTOMER_NAME, "route.appointments.labels.customer").build(),
                        JooqFormElement.of(APPOINTMENT.CUSTOMER_EMAIL, "route.appointments.labels.email").build(),
                        JooqFormElement.of(APPOINTMENT.STATUS, "route.appointments.labels.status").build(),
                        JooqFormElement.of(APPOINTMENT.RECURRENCE_FREQUENCY, "route.appointments.labels.recurrence_frequency").build(),
                        JooqFormElement.of(APPOINTMENT.RECURRENCE_INTERVAL, "route.appointments.labels.recurrence_interval").build(),
                        JooqFormElement.of(APPOINTMENT.RECURRENCE_END_DATE, "route.appointments.labels.recurrence_end_date").build(),
                        JooqFormElement.of(APPOINTMENT.USER_AGREEMENT_ACCEPTED, "route.appointments.labels.user_agreement_accepted").build()
                ))
                .formLogic((binder, components, entity, context) -> {
                    Component typeComponent = components.get(APPOINTMENT.APPOINTMENT_TYPE_ID);
                    Component startComponent = components.get(APPOINTMENT.START_TIME);
                    Component endComponent = components.get(APPOINTMENT.END_TIME);
                    Component roomComponent = components.get(APPOINTMENT.ROOM_ID);
                    Component personComponent = components.get(APPOINTMENT.PERSON_ID);

                    // Auto-calculation Logic
                    if (typeComponent instanceof EntityComboBoxWrapper && startComponent instanceof DateTimePicker && endComponent instanceof DateTimePicker) {
                        EntityComboBoxWrapper typeWrapper = (EntityComboBoxWrapper) typeComponent;
                        DateTimePicker startDatePicker = (DateTimePicker) startComponent;
                        DateTimePicker endDatePicker = (DateTimePicker) endComponent;

                        com.vaadin.flow.component.HasValue.ValueChangeListener listener = event -> {
                            Integer typeId = (Integer) typeWrapper.getValue();
                            java.time.LocalDateTime start = startDatePicker.getValue();
                            if (typeId != null && start != null) {
                                var typeRecord = typeStore.getRecordById(typeId);
                                if (typeRecord != null && typeRecord.getDurationMinutes() != null) {
                                    endDatePicker.setValue(start.plusMinutes(typeRecord.getDurationMinutes()));
                                }
                            }
                        };

                        typeWrapper.addValueChangeListener(listener);
                        startDatePicker.addValueChangeListener(listener);
                    }

                    // Dynamic Filtering Logic
                    if (roomComponent instanceof EntityComboBoxWrapper && personComponent instanceof EntityComboBoxWrapper && startComponent instanceof DateTimePicker && endComponent instanceof DateTimePicker) {
                        EntityComboBoxWrapper roomWrapper = (EntityComboBoxWrapper) roomComponent;
                        EntityComboBoxWrapper personWrapper = (EntityComboBoxWrapper) personComponent;
                        DateTimePicker startDatePicker = (DateTimePicker) startComponent;
                        DateTimePicker endDatePicker = (DateTimePicker) endComponent;
                        ComboBox<Object> personComboBox = (ComboBox<Object>) personWrapper.getComponent();

                        Runnable updatePersons = () -> {
                            Integer roomId = (Integer) roomWrapper.getValue();
                            java.time.LocalDateTime start = startDatePicker.getValue();
                            java.time.LocalDateTime end = endDatePicker.getValue();

                            Condition available = PERSON.IS_ACTIVE.eq(true);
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

                        roomWrapper.addValueChangeListener(e -> updatePersons.run());
                        startDatePicker.addValueChangeListener(e -> updatePersons.run());
                        endDatePicker.addValueChangeListener(e -> updatePersons.run());
                    }
                })
                .build();
        // Room Detail (for Resource View)
        var roomDetailForm = JooqFormRoute.builder()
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

        var personForm = JooqFormRoute.builder()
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

        var customerForm = JooqFormRoute.builder()
                .titleField(CUSTOMER.NAME)
                .fields(List.of(
                        JooqFormElement.of(CUSTOMER.NAME, "route.customers.labels.name").build(),
                        JooqFormElement.of(CUSTOMER.EMAIL, "route.customers.labels.email").build(),
                        JooqFormElement.of(CUSTOMER.PHONE, "route.customers.labels.phone").build(),
                        JooqFormElement.of(CUSTOMER.NOTES, "route.customers.labels.notes").build(),
                        JooqFormElement.of(CUSTOMER.CREATED_AT, "route.customers.labels.created_at").readOnly(true).build()))
                .build();

        var typeForm = JooqFormRoute.builder()
                .titleField(APPOINTMENT_TYPE.NAME)
                .fields(List.of(
                        JooqFormElement.of(APPOINTMENT_TYPE.NAME, "route.types.labels.name").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.DURATION_MINUTES, "route.types.labels.duration").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.PRICE, "route.types.labels.price").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.REQUIRES_ROOM, "route.types.labels.requires_room").build(),
                        JooqFormElement.of(APPOINTMENT_TYPE.IS_ACTIVE, "route.types.labels.active").build()))
                .build();


        var emailTemplatesForm = JooqFormRoute.builder()
                .titleField(EMAIL_TEMPLATES.NAME)
                .fields(List.of(
                        JooqFormElement.of(EMAIL_TEMPLATES.NAME, "route.email_templates.labels.name").build(),
                        JooqFormElement.of(EMAIL_TEMPLATES.SUBJECT, "route.email_templates.labels.subject").build(),
                        JooqFormElement.of(EMAIL_TEMPLATES.BODY, "route.email_templates.labels.body").build()))
                .build();

        // Routes
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();

        var appointmentsRoute = JooqCalendarRoute.builder()
                .dataStoreConfig(appointmentConfig)
                .iconFactory(LucideIcon.CALENDAR::create)
                .title("route.appointments.title")
                .titleField(APPOINTMENT.STATUS)
                .searchField(APPOINTMENT.CUSTOMER_NAME)
                .startDateField(APPOINTMENT.START_TIME)
                .endDateField(APPOINTMENT.END_TIME)
                .form(appointmentForm)
                .build()
                .entryCustomizer((entry, row, fields) -> {
                    String name = fields.getString(row, APPOINTMENT.CUSTOMER_NAME);
                    String status = entry.getTitle();
                    if (name != null && !name.isBlank()) entry.setTitle(name);
                    entry.setDisplayMode(org.vaadin.stefan.fullcalendar.DisplayMode.BLOCK);
                    if ("CANCELLED".equals(status)) {
                        entry.addClassNames("is-cancelled");
                        entry.setTitle(entry.getTitle() + " (cancelled)");
                    } else if ("CONFIRMED".equals(status)) {
                        entry.addClassNames("is-confirmed");
                    }
                });

        var personsRoute = JooqGridRoute.builder()
                .dataStoreConfig(personConfig)
                .iconFactory(LucideIcon.USER::create)
                .title("route.persons.title")
                .titleField(PERSON.NAME)
                .form(personForm)
                .build();

        var customersRoute = JooqGridRoute.builder()
                .dataStoreConfig(customerConfig)
                .iconFactory(LucideIcon.USERS::create)
                .title("route.customers.title")
                .titleField(CUSTOMER.NAME)
                .form(customerForm)
                .build();

        routes.put("search", SearchRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .title("route.search.title")
                .iconFactory(LucideIcon.SEARCH::create)
                .hiddenInMenu(true)
                .searchableRoutes(List.of(appointmentsRoute, personsRoute, customersRoute))
                .build());

        routes.put("load", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .defaultRoute(true)
                .title("route.load.title")
                .iconFactory(LucideIcon.LAYOUT_DASHBOARD::create)
                .section((context, query) -> new LoadDashboard(dsl, currentUser))
                .build());

        routes.put("appointments", appointmentsRoute);

        routes.put("customers", customersRoute);

        List<InternalFormElement<TableField<?, ?>>> absenceFields = List.of(
                JooqFormElement.of(ABSENCE.REASON, "route.absences.labels.reason").build(),
                JooqFormElement.of(ABSENCE.PERSON_ID, "route.absences.labels.person").build(),
                JooqFormElement.of(ABSENCE.FIRST_DAY, "route.absences.labels.first_day").build(),
                JooqFormElement.of(ABSENCE.LAST_DAY, "route.absences.labels.last_day").build());
        routes.put("absences", JooqListRoute.builder()
                .dataStoreConfig(absenceConfig)
                .iconFactory(LucideIcon.CALENDAR_OFF::create)
                .title("route.absences.title")
                .searchField(ABSENCE.REASON)
                .columns(absenceFields)
                .form(JooqFormRoute.builder().titleField(ABSENCE.REASON).fields(absenceFields).build())
                .build());

        var bookingLinksPage = PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .title("route.booking-links.title")
                .iconFactory(LucideIcon.LINK::create)
                .section((context, query) -> BookingView.links(appointmentBusinessService))
                .build();

        routes.put("booking-links", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .title("route.booking-links.title")
                .iconFactory(LucideIcon.LINK::create)
                .hiddenInMenu(true)
                .section((context, query) -> BookingView.links(appointmentBusinessService))
                .build());

        routes.put("persons", personsRoute);

        routes.put("rooms", JooqGridRoute.builder()
                .dataStoreConfig(roomConfig)
                .iconFactory(LucideIcon.HOUSE::create)
                .title("route.rooms.title")
                .titleField(ROOM.NAME)
                .form(roomForm)
                .build());

        routes.put("resource-view", JooqMasterDetailRoute.builder()
                .dataStoreConfig(roomConfig)
                .iconFactory(LucideIcon.BUILDING::create)
                .title("route.resource_view.title")
                .titleField(ROOM.NAME)
                .form(roomDetailForm)
                .build());

        var servicesListRoute = JooqGridRoute.builder()
                .dataStoreConfig(typeConfig)
                .iconFactory(LucideIcon.LIST::create)
                .title("route.types.title")
                .titleField(APPOINTMENT_TYPE.NAME)
                .form(typeForm)
                .build();

        LinkedHashMap<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> servicesSubroutes = new LinkedHashMap<>();
        servicesSubroutes.put("catalog", servicesListRoute);
        servicesSubroutes.put("booking-links", bookingLinksPage);

        routes.put("types", SubmenuRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(typeConfig)
                .iconFactory(LucideIcon.LIST::create)
                .title("route.types.title")
                .routes(servicesSubroutes)
                .build());

        var emailTemplatesRoute = JooqGridRoute.builder()
                .dataStoreConfig(emailTemplatesConfig)
                .iconFactory(LucideIcon.MAIL::create)
                .title("route.email_templates.title")
                .titleField(EMAIL_TEMPLATES.NAME)
                .form(emailTemplatesForm)
                .build();

        routes.put("email-templates", JooqGridRoute.builder()
                .dataStoreConfig(emailTemplatesConfig)
                .iconFactory(LucideIcon.MAIL::create)
                .title("route.email_templates.title")
                .hiddenInMenu(true)
                .titleField(EMAIL_TEMPLATES.NAME)
                .form(emailTemplatesForm)
                .build());

        var generalSettingsRoute = JooqSingleFormRoute.builder()
                .dataStoreConfig(settingsConfig)
                .iconFactory(LucideIcon.SLIDERS_HORIZONTAL::create)
                .title("route.settings.general")
                .titleField(SETTINGS.ID)
                .entityFilterField(SETTINGS.ID)
                .entityFilterValueProvider(() -> 1)  // Always fetch the singleton settings record with ID 1
                .fields(List.of(
                        JooqFormElement.of(SETTINGS.USER_AGREEMENT_TEXT, "route.settings.labels.user_agreement_text").build(),
                        JooqFormElement.of(SETTINGS.DEFAULT_EMAIL_TEMPLATE_ID, "route.settings.labels.default_email_template").build(),
                        JooqFormElement.of(SETTINGS.CANCELLATION_EMAIL_TEMPLATE_ID, "route.settings.labels.cancellation_email_template").build(),
                        JooqFormElement.of(SETTINGS.STAFF_EMAIL_TEMPLATE_ID, "route.settings.labels.staff_email_template").build()))
                .build();

        LinkedHashMap<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> settingsSubroutes = new LinkedHashMap<>();
        settingsSubroutes.put("general", generalSettingsRoute);
        settingsSubroutes.put("email-templates", emailTemplatesRoute);

        routes.put("settings", SubmenuRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(settingsConfig)
                .iconFactory(LucideIcon.SETTINGS::create)
                .title("route.settings.title")
                .routes(settingsSubroutes)
                .build());

        LinkedHashMap<String, String> recurrenceFrequencies = new LinkedHashMap<>();
        recurrenceFrequencies.put("NONE", "selects.recurrence-frequency.none");
        recurrenceFrequencies.put("DAILY", "selects.recurrence-frequency.daily");
        recurrenceFrequencies.put("WEEKLY", "selects.recurrence-frequency.weekly");
        recurrenceFrequencies.put("MONTHLY", "selects.recurrence-frequency.monthly");
        recurrenceFrequencies.put("YEARLY", "selects.recurrence-frequency.yearly");

        LinkedHashMap<String, String> appointmentStatuses = new LinkedHashMap<>();
        appointmentStatuses.put("SCHEDULED", "selects.appointment-status.scheduled");
        appointmentStatuses.put("CONFIRMED", "selects.appointment-status.confirmed");
        appointmentStatuses.put("COMPLETED", "selects.appointment-status.completed");
        appointmentStatuses.put("CANCELLED", "selects.appointment-status.cancelled");

        return JooqApplication.builder()
                .applicationName("application.name")
                .publicViews(java.util.Set.of(BookingView.class, MyAppointmentView.class))
                .i18nBundlePrefix("rp_i18n")
                .iconSet(icon -> switch (icon) {
                    case SEARCH -> LucideIcon.SEARCH.create();
                    case BELL -> LucideIcon.BELL.create();
                    case THEME_DARK -> LucideIcon.MOON.create();
                    case THEME_LIGHT -> LucideIcon.SUN.create();
                    case BACK -> LucideIcon.ARROW_LEFT.create();
                    case PREVIOUS -> LucideIcon.CHEVRON_LEFT.create();
                    case NEXT -> LucideIcon.CHEVRON_RIGHT.create();
                    case ADD -> LucideIcon.PLUS.create();
                    case DELETE -> LucideIcon.TRASH_2.create();
                    case PREVIEW -> LucideIcon.EYE.create();
                    case PLAY -> LucideIcon.PLAY.create();
                    case DOWNLOAD -> LucideIcon.DOWNLOAD.create();
                    case EDIT -> LucideIcon.PENCIL.create();
                    case SAVE -> LucideIcon.CHECK.create();
                    case CANCEL -> LucideIcon.X.create();
                    case ACCESS_DENIED -> LucideIcon.BAN.create();
                    case HOME -> LucideIcon.HOUSE.create();
                })
                .identityAndAccessManagement(LocalIdentityAndAccessManagement.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(usersConfig)
                        .roleResolutionStrategy(new JoinTableRoleResolutionStrategy<>(
                                userRolesStore,
                                rolesStore,
                                USER_ROLES.USER_ID,
                                USER_ROLES.ROLE_ID,
                                ROLES.NAME,
                                USERS.ID
                        ))
                        .availableRoles(com.github.appreciated.vortex_crud.core.config.model.Roles.builder().roles(List.of("admin", "user")).build())
                        .defaultReadRoles(List.of("user"))
                        .defaultWriteRoles(List.of("admin"))
                        .loginView(LoginView.class)
                        .username(JooqFormElement.of(USERS.USERNAME, "route.users.labels.username").build())
                        .password(JooqFormElement.of(USERS.PASSWORD_HASH, "route.users.labels.password").build())
                        .build())
                .routes(routes)
                .selects(Selects.builder()
                        .configs(Map.of(
                                "recurrence-frequency", recurrenceFrequencies,
                                "appointment-status", appointmentStatuses))
                        .build())
                .notificationPanelConfiguration(NotificationPanelConfiguration.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(notificationConfig)
                        .userField(NOTIFICATION.USER_ID)
                        .timestampField(NOTIFICATION.CREATED_AT)
                        .messageField(NOTIFICATION.MESSAGE)
                        .messageParametersField(NOTIFICATION.MESSAGE_PARAMETERS)
                        .readStatusField(NOTIFICATION.IS_READ)
                        .readStatusValueForRead(1)
                        .readStatusValueForUnread(0)
                        .build())
                .build();
    }

    private void warnAboutAppointments(AbsenceRecord absence, JooqDataStore<NotificationRecord> notifications) {
        long affected = appointmentBusinessService.affectedAppointments(absence);
        Integer user = currentUser.id();
        if (affected == 0 || user == null) return;
        var warning = notifications.newInstance();
        warning.setUserId(user);
        warning.setMessage("notification.absence");
        warning.setMessageParameters(NotificationParameters.of(absence.getReason(), absence.getFirstDay(), absence.getLastDay(), affected));
        warning.setIsRead(0);
        warning.setCreatedAt(LocalDateTime.now());
        notifications.insertRecord(warning);
    }

    private static RouteAction<TableField<?, ?>, TableRecord<?>> statusAction(String status, String label, LucideIcon icon, ButtonVariant variant) {
        return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .componentFactory(() -> {
                    Button button = new Button(icon.create());
                    button.setText(button.getTranslation(label));
                    button.addThemeVariants(variant);
                    return button;
                })
                .handler(context -> context.updateSelected(AppointmentRecord.class, appointment -> appointment.setStatus(status)))
                .build();
    }
}
