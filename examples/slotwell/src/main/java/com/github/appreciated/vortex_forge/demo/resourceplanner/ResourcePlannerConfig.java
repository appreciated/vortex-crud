package com.github.appreciated.vortex_forge.demo.resourceplanner;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import com.github.appreciated.vortex_forge.demo.resourceplanner.view.InvitationView;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.Team;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqNotificationsRoute;
import com.vaadin.flow.i18n.I18NProvider;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.config.model.FieldValidator;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import org.jooq.impl.DSL;
import org.jooq.Condition;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.fields.TimeField;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component.EntityComboBoxWrapper;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.*;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentDataStore;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.demo.resourceplanner.view.BookingView;
import com.github.appreciated.vortex_forge.demo.resourceplanner.view.MyAppointmentView;
import com.github.appreciated.vortex_forge.demo.resourceplanner.view.LoadDashboard;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqTenantDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_forge.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.*;
import com.github.appreciated.vortex_forge.security.core.view.ApiKeysView;
import com.github.appreciated.vortex_forge.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.security.core.view.LoginView;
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

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.*;

@Service
public class ResourcePlannerConfig implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;
    private final AppointmentBusinessService appointmentBusinessService;
    private final VortexTransactions transactions;
    private final CurrentUser currentUser;
    private final CurrentCompany company;
    private final Team team;
    private final ReflectionService<TableField<?, ?>> reflectionService;
    private final DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> qualifications;

    public DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> qualifications() {
        return qualifications;
    }

    public ResourcePlannerConfig(DSLContext dsl, AppointmentBusinessService appointmentBusinessService,
                                 VortexTransactions transactions, CurrentUser currentUser, CurrentCompany company,
                                 ReflectionService<TableField<?, ?>> reflectionService, Team team) {
        this.team = team;
        this.reflectionService = reflectionService;
        this.company = company;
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
        JooqDataStore<UsersRecord> usersStore = new JooqDataStore<>(USERS.getRecordType(), dsl);
        AuditLog<TableRecord<?>, TableField<?, ?>, TableImpl<?>> auditLog = AuditLog.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(JooqDataStoreConfig.of(CHANGE_LOG)
                        .dataStoreInstance(new JooqTenantDataStore<>(CHANGE_LOG.getRecordType(), dsl, CHANGE_LOG.COMPANY_ID, company::id))
                        .fields(Map.of(CHANGE_LOG.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(CHANGE_LOG.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()))
                        .build())
                .tableField(CHANGE_LOG.TABLE_NAME)
                .recordField(CHANGE_LOG.RECORD_ID)
                .typeField(CHANGE_LOG.TYPE)
                .changesField(CHANGE_LOG.CHANGES)
                .timeField(CHANGE_LOG.CHANGED_AT)
                .userField(CHANGE_LOG.USER_ID)
                .user(() -> company.isOfLink() ? null : currentUser.id())
                .apiKeyField(CHANGE_LOG.API_KEY)
                .apiKey(currentUser::apiKey)
                .reflectionService(reflectionService)
                .build();

        // Hooks
        DataStoreHooks<AppointmentRecord> appointmentHooks = new DataStoreHooks<>();
        appointmentHooks.beforeCreates().add(appointmentBusinessService::availabilityCheck);
        appointmentHooks.beforeCreates().add(appointmentBusinessService::linkCustomer);
        appointmentHooks.beforeCreates().add(appointmentBusinessService::addCancellationToken);
        appointmentHooks.beforeUpdates().add(appointmentBusinessService::availabilityCheck);
        appointmentHooks.beforeUpdates().add(appointmentBusinessService::linkCustomer);
        appointmentHooks.afterCreates().add(appointmentBusinessService::onAppointmentCreated);
        appointmentHooks.afterUpdates().add(appointmentBusinessService::sendEmailNotification);
        // Whoever knows the token can cancel the appointment
        appointmentHooks.afterChanges().add(auditLog.<AppointmentRecord>of("appointments").withoutValuesOf(APPOINTMENT.CANCELLATION_TOKEN.getName()));

        // Data Stores
        JooqTenantDataStore<RoomRecord> roomStore = new JooqTenantDataStore<>(ROOM.getRecordType(), dsl, ROOM.COMPANY_ID, company::id);
        JooqTenantDataStore<PersonRecord> personStore = new JooqTenantDataStore<>(PERSON.getRecordType(), dsl, PERSON.COMPANY_ID, company::id);
        JooqTenantDataStore<AppointmentTypeRecord> typeStore = new JooqTenantDataStore<>(APPOINTMENT_TYPE.getRecordType(), dsl, APPOINTMENT_TYPE.COMPANY_ID, company::id);
        JooqDataStore<CustomerRecord> customerStore = new JooqTenantDataStore<>(CUSTOMER.getRecordType(), dsl, DataStoreHooks.<CustomerRecord>builder()
                .beforeCreate(appointmentBusinessService::normalizeEmail)
                .beforeCreate(appointmentBusinessService::keepAcceptedTerms)
                .beforeUpdate(appointmentBusinessService::normalizeEmail)
                .beforeUpdate(appointmentBusinessService::keepAcceptedTerms)
                .afterChange(auditLog.of("customers"))
                .build(), CUSTOMER.COMPANY_ID, company::id).withTrash(CUSTOMER.DELETED_AT);
        var appointmentStore = new AppointmentDataStore(dsl, appointmentHooks, transactions, company);
        // The login finds users of all companies, forms only offer those of the own one
        JooqDataStore<UsersRecord> colleagueStore = new JooqDataStore<>(USERS.getRecordType(), dsl, new DataStoreHooks<>(), () ->
                USERS.ID.in(dsl.select(MEMBERSHIP.USER_ID).from(MEMBERSHIP).where(MEMBERSHIP.COMPANY_ID.eq(company.id()))));
        JooqTenantDataStore<EmailTemplatesRecord> emailTemplatesStore = new JooqTenantDataStore<>(EMAIL_TEMPLATES.getRecordType(), dsl, EMAIL_TEMPLATES.COMPANY_ID, company::id);
        JooqTenantDataStore<SettingsRecord> settingsStore = new JooqTenantDataStore<>(SETTINGS.getRecordType(), dsl,
                DataStoreHooks.<SettingsRecord>builder().beforeUpdate(appointmentBusinessService::checkOpeningHours).build(), SETTINGS.COMPANY_ID, company::id);
        JooqDataStore<NotificationRecord> notificationStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        JooqTenantDataStore<AbsenceRecord> absenceStore = new JooqTenantDataStore<>(ABSENCE.getRecordType(), dsl, DataStoreHooks.<AbsenceRecord>builder()
                .beforeCreate(appointmentBusinessService::checkDays)
                .beforeUpdate(appointmentBusinessService::checkDays)
                .afterCreate(absence -> warnAboutAppointments(absence, notificationStore))
                .afterUpdate(absence -> warnAboutAppointments(absence, notificationStore))
                .build(), ABSENCE.COMPANY_ID, company::id);

        // Configs
        var usersConfig = JooqDataStoreConfig.of(USERS)
                .dataStoreInstance(usersStore)
                .fields(Map.of(
                        USERS.ID, JooqNumericIdField.builder().build(),
                        USERS.USERNAME, JooqEmailField.builder().required(true).build(),
                        USERS.PASSWORD_HASH, JooqPasswordField.builder().required(true).validators(List.of(FieldValidator.maxLength(72))).build(),
                        USERS.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        var roomConfig = JooqDataStoreConfig.of(ROOM)
                .dataStoreInstance(roomStore)
                .fields(Map.of(
                        ROOM.ID, JooqNumericIdField.builder().build(),
                        ROOM.NAME, JooqTextField.builder().required(true).build(),
                        ROOM.CAPACITY, JooqIntegerField.builder().build(),
                        ROOM.DESCRIPTION, JooqTextAreaField.builder().build(),
                        ROOM.WORKING_HOURS_START, workingHours(),
                        ROOM.WORKING_HOURS_END, workingHours(),
                        ROOM.IS_ACTIVE, JooqSwitchField.builder().build()))
                .build();

        var personConfig = JooqDataStoreConfig.of(PERSON)
                .dataStoreInstance(personStore)
                .fields(Map.of(
                        PERSON.ID, JooqNumericIdField.builder().build(),
                        PERSON.NAME, JooqTextField.builder().required(true).build(),
                        PERSON.EMAIL, JooqEmailField.builder().build(),
                        PERSON.TITLE, JooqTextField.builder().build(),
                        PERSON.USER_ID, JooqReferenceField.builder().dataStore(colleagueStore).field(PERSON.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        PERSON.WORKING_HOURS_START, workingHours(),
                        PERSON.WORKING_HOURS_END, workingHours(),
                        PERSON.IS_ACTIVE, JooqSwitchField.builder().build()))
                .build();

        var absenceConfig = JooqDataStoreConfig.of(ABSENCE)
                .dataStoreInstance(absenceStore)
                .fields(Map.of(
                        ABSENCE.ID, JooqNumericIdField.builder().build(),
                        ABSENCE.PERSON_ID, JooqReferenceField.builder().dataStore(personStore).field(ABSENCE.PERSON_ID).searchField(PERSON.NAME).children(List.of(PERSON.NAME)).build(),
                        ABSENCE.FIRST_DAY, JooqDateField.builder().required(true).build(),
                        ABSENCE.LAST_DAY, JooqDateField.builder().required(true).build(),
                        ABSENCE.REASON, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(100))).build()))
                .build();

        var customerConfig = JooqDataStoreConfig.of(CUSTOMER)
                .dataStoreInstance(customerStore)
                .fields(Map.of(
                        CUSTOMER.ID, JooqNumericIdField.builder().build(),
                        CUSTOMER.NAME, JooqTextField.builder().required(true).build(),
                        CUSTOMER.EMAIL, JooqEmailField.builder().build(),
                        CUSTOMER.PHONE, com.github.appreciated.vortex_forge.core.config.model.fields.PhoneField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                        CUSTOMER.NOTES, JooqTextAreaField.builder().build(),
                        CUSTOMER.TERMS_ACCEPTED_AT, JooqDateTimePickerField.builder().moment(true).build(),
                        CUSTOMER.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        var typeConfig = JooqDataStoreConfig.of(APPOINTMENT_TYPE)
                .dataStoreInstance(typeStore)
                .fields(Map.of(
                        APPOINTMENT_TYPE.ID, JooqNumericIdField.builder().build(),
                        APPOINTMENT_TYPE.NAME, JooqTextField.builder().required(true).build(),
                        APPOINTMENT_TYPE.DESCRIPTION, JooqTextAreaField.builder().build(),
                        APPOINTMENT_TYPE.DURATION_MINUTES, com.github.appreciated.vortex_forge.core.config.model.fields.DurationField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().unit("min").build(),
                        APPOINTMENT_TYPE.PRICE, com.github.appreciated.vortex_forge.core.config.model.fields.CurrencyField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().symbol("€").build(),
                        APPOINTMENT_TYPE.REQUIRES_ROOM, JooqSwitchField.builder().build(),
                        APPOINTMENT_TYPE.IS_ACTIVE, JooqSwitchField.builder().build()))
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
                        Map.entry(APPOINTMENT.CUSTOMER_ID, JooqReferenceField.builder().dataStore(customerStore).field(APPOINTMENT.CUSTOMER_ID).searchField(CUSTOMER.NAME).children(List.of(CUSTOMER.NAME, CUSTOMER.EMAIL)).orderField(CUSTOMER.NAME).minSearchLength(3).search(this::findCustomers).build()),
                        Map.entry(APPOINTMENT.CUSTOMER_NAME, JooqTextField.builder().build()),
                        Map.entry(APPOINTMENT.CUSTOMER_EMAIL, JooqEmailField.builder().build()),
                        Map.entry(APPOINTMENT.STATUS, JooqSelectField.builder().values("appointment-status").build()),
                        Map.entry(APPOINTMENT.RECURRENCE_FREQUENCY, JooqSelectField.builder().values("recurrence-frequency").build()),
                        Map.entry(APPOINTMENT.RECURRENCE_INTERVAL, JooqIntegerField.builder().build()),
                        Map.entry(APPOINTMENT.RECURRENCE_END_DATE, JooqDateTimePickerField.builder().build()),
                        Map.entry(APPOINTMENT.RECURRENCE_GROUP_ID, JooqIntegerField.builder().build()),
                        Map.entry(APPOINTMENT.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build())
                ))
                .build();

        var emailTemplatesConfig = JooqDataStoreConfig.of(EMAIL_TEMPLATES)
                .dataStoreInstance(emailTemplatesStore)
                .fields(Map.of(
                        EMAIL_TEMPLATES.ID, JooqNumericIdField.builder().build(),
                        EMAIL_TEMPLATES.NAME, JooqTextField.builder().required(true).build(),
                        EMAIL_TEMPLATES.TEMPLATE_TYPE, JooqSelectField.builder().values("email-template-type").required(true).build(),
                        EMAIL_TEMPLATES.SUBJECT, JooqTextField.builder().factory(emailSubject()).build(),
                        EMAIL_TEMPLATES.BODY, JooqMarkDownField.builder()
                                .externalPlugins(Map.of("placeholders", EmailPlaceholders.PLUGIN))
                                .editorCustomizer(editor -> {
                                    EmailPlaceholders.offerIn(editor);
                                    editor.configure("toolbar", "undo redo | blocks | bold italic | alignleft aligncenter alignright"
                                            + " alignjustify | outdent indent | placeholders");
                                })
                                .build()))
                .build();

        var settingsConfig = JooqDataStoreConfig.of(SETTINGS)
                .dataStoreInstance(settingsStore)
                .fields(Map.of(
                        SETTINGS.ID, JooqNumericIdField.builder().build(),
                        SETTINGS.USER_AGREEMENT_TEXT, JooqTextAreaField.builder().build(),
                        SETTINGS.OPENING_DAYS, JooqMultiSelectValueField.builder().values("days").build(),
                        SETTINGS.OPENS_AT, workingHours(),
                        SETTINGS.CLOSES_AT, workingHours(),
                        SETTINGS.DEFAULT_EMAIL_TEMPLATE_ID, JooqReferenceField.builder()
                                .dataStore(emailTemplatesStore)
                                .field(SETTINGS.DEFAULT_EMAIL_TEMPLATE_ID)
                                .searchField(EMAIL_TEMPLATES.NAME)
                                .children(List.of(EMAIL_TEMPLATES.NAME))
                                .build(),
                        SETTINGS.CANCELLATION_EMAIL_TEMPLATE_ID, JooqReferenceField.builder()
                                .dataStore(emailTemplatesStore)
                                .field(SETTINGS.CANCELLATION_EMAIL_TEMPLATE_ID)
                                .searchField(EMAIL_TEMPLATES.NAME)
                                .children(List.of(EMAIL_TEMPLATES.NAME))
                                .build(),
                        SETTINGS.STAFF_EMAIL_TEMPLATE_ID, JooqReferenceField.builder()
                                .dataStore(emailTemplatesStore)
                                .field(SETTINGS.STAFF_EMAIL_TEMPLATE_ID)
                                .searchField(EMAIL_TEMPLATES.NAME)
                                .children(List.of(EMAIL_TEMPLATES.NAME))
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
                        NOTIFICATION.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        var apiKeyConfig = JooqDataStoreConfig.of(USER_API_KEY)
                .dataStoreInstance(new JooqDataStore<>(USER_API_KEY.getRecordType(), dsl))
                .fields(Map.of(
                        USER_API_KEY.ID, JooqNumericIdField.builder().build(),
                        USER_API_KEY.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(USER_API_KEY.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        USER_API_KEY.TITLE, JooqTextField.builder().required(true).build(),
                        USER_API_KEY.KEY_HASH, JooqPasswordField.builder().build(),
                        USER_API_KEY.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        // Forms
        SlotwellForms forms = new SlotwellForms(dsl, company, typeStore, appointmentConfig, typeConfig, customerConfig);
        var roomForm = forms.roomForm;
        var appointmentForm = forms.appointmentForm;
        var roomDetailForm = forms.roomDetailForm;
        var personForm = forms.personForm;
        var customerForm = forms.customerForm;
        var typeForm = forms.typeForm;
        var emailTemplatesForm = forms.emailTemplatesForm;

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
                .writeRoles(List.of("admin", "manager", "staff"))
                .filterToggle(new FilterToggle<>("route.appointments.toggles.mine", new DynamicRouteFilter<TableField<?, ?>>(
                        APPOINTMENT.PERSON_ID, () -> LoadDashboard.resolveSpecialistId(dsl, currentUser))))
                .filterToggle(new FilterToggle<>("route.appointments.toggles.hide-cancelled", new ComparisonRouteFilter<>(
                        APPOINTMENT.STATUS, ComparisonRouteFilter.Operator.NOT_EQUALS, "CANCELLED")))
                .form(appointmentForm)
                .build()
                .entryCustomizer((entry, row, fields) -> {
                    String name = fields.getString(row, APPOINTMENT.CUSTOMER_NAME);
                    String status = entry.getTitle();
                    if (name != null && !name.isBlank()) entry.setTitle(name);
                    entry.setDisplayMode(org.vaadin.stefan.fullcalendar.option.DisplayMode.BLOCK);
                    if ("CANCELLED".equals(status)) {
                        entry.addClassNames("is-cancelled");
                        entry.setColor("light-dark(#fce8ea, #402832)");
                        entry.setContrastColor("light-dark(#993a50, #f8a6ac)");
                        entry.setTitle(I18NProvider.translate("route.appointments.cancelled-entry", entry.getTitle()));
                    } else if ("CONFIRMED".equals(status)) {
                        entry.setColor("light-dark(#dff4ee, #1c3735)");
                        entry.setContrastColor("light-dark(#086657, #80ddc1)");
                    }
                });

        var personsRoute = JooqListRoute.builder()
                .dataStoreConfig(personConfig)
                .iconFactory(LucideIcon.USER::create)
                .title("route.persons.title")
                .searchField(PERSON.NAME)
                .columns(List.of(
                        JooqFormElement.of(PERSON.NAME, "route.persons.labels.name").avatar(true).build(),
                        JooqFormElement.of(PERSON.TITLE, "route.persons.labels.title").build(),
                        JooqFormElement.of(PERSON.EMAIL, "route.persons.labels.email").build(),
                        JooqFormElement.of(PERSON.WORKING_HOURS_START, "route.persons.labels.working_hours_start").build(),
                        JooqFormElement.of(PERSON.WORKING_HOURS_END, "route.persons.labels.working_hours_end").build()))
                .form(personForm)
                .build();

        var customersRoute = JooqListRoute.builder()
                .dataStoreConfig(customerConfig)
                .iconFactory(LucideIcon.USERS::create)
                .title("route.customers.title")
                .searchField(CUSTOMER.NAME)
                .columns(List.of(
                        JooqFormElement.of(CUSTOMER.NAME, "route.customers.labels.name").avatar(true).build(),
                        JooqFormElement.of(CUSTOMER.EMAIL, "route.customers.labels.email").build(),
                        JooqFormElement.of(CUSTOMER.PHONE, "route.customers.labels.phone").build()))
                .form(customerForm)
                .build();

        // Opened with the bell
        routes.put("notifications", JooqNotificationsRoute.builder().iconFactory(LucideIcon.BELL::create).build());

        routes.put("search", JooqSearchRoute.builder()
                .title("route.search.title")
                .iconFactory(LucideIcon.SEARCH::create)
                .hiddenInMenu(true)
                .minSearchLength(3)
                .targets(List.of(
                        SearchTarget.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().route(customersRoute).search(this::findCustomers).build(),
                        SearchTarget.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                                .route(appointmentsRoute)
                                .titleField(APPOINTMENT.CUSTOMER_NAME)
                                .descriptionFields(List.of(APPOINTMENT.START_TIME, APPOINTMENT.APPOINTMENT_TYPE_ID, APPOINTMENT.STATUS))
                                .search(this::findAppointments)
                                .build(),
                        SearchTarget.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().route(personsRoute).build()))
                .build());

        routes.put("load", JooqPageRoute.builder()
                .defaultRoute(true)
                .title("route.load.title")
                .iconFactory(LucideIcon.LAYOUT_DASHBOARD::create)
                .section((context, query) -> new LoadDashboard(dsl, currentUser, company))
                .build());

        routes.put("appointments", appointmentsRoute);

        routes.put("customers", customersRoute);
        routes.put("customers-trash", JooqListRoute.builder()
                .dataStoreConfig(customerConfig.trash())
                .iconFactory(LucideIcon.TRASH_2::create)
                .title("route.customers.title-trash")
                .searchField(CUSTOMER.NAME)
                .columns(List.of(
                        JooqFormElement.of(CUSTOMER.NAME, "route.customers.labels.name").build(),
                        JooqFormElement.of(CUSTOMER.EMAIL, "route.customers.labels.email").build()))
                .build());

        List<InternalFormElement<TableField<?, ?>>> absenceFields = List.of(
                JooqFormElement.of(ABSENCE.REASON, "route.absences.labels.reason").build(),
                JooqFormElement.of(ABSENCE.PERSON_ID, "route.absences.labels.person").helperText("route.absences.labels.person.helper").build(),
                JooqFormElement.of(ABSENCE.FIRST_DAY, "route.absences.labels.first_day").build(),
                JooqFormElement.of(ABSENCE.LAST_DAY, "route.absences.labels.last_day").build());
        routes.put("absences", JooqCalendarRoute.builder()
                .dataStoreConfig(absenceConfig)
                .iconFactory(LucideIcon.CALENDAR_OFF::create)
                .title("route.absences.title")
                .titleField(ABSENCE.REASON)
                .descriptionField(ABSENCE.PERSON_ID)
                .startDateField(ABSENCE.FIRST_DAY)
                .endDateField(ABSENCE.LAST_DAY)
                .searchField(ABSENCE.REASON)
                .writeRoles(List.of("admin", "manager", "staff"))
                .form(JooqFormRoute.builder().titleField(ABSENCE.REASON).fields(absenceFields).build())
                .build()
                .entryCustomizer((entry, row, fields) -> {
                    var person = entry.getExtendedProp("description");
                    boolean everyone = person == null;
                    if (!everyone) entry.setTitle(person + " · " + entry.getTitle());
                    // Holidays stand out, so that nobody closes the whole company by leaving out the person
                    entry.setColor(everyone ? "light-dark(#fdeccf, #43341d)" : "light-dark(#dff4ee, #1c3735)");
                    entry.setContrastColor(everyone ? "light-dark(#7a4b00, #f5cd8a)" : "light-dark(#086657, #80ddc1)");
                }));

        routes.put("persons", personsRoute);

        routes.put("rooms", JooqGridRoute.builder()
                .dataStoreConfig(roomConfig)
                .iconFactory(LucideIcon.HOUSE::create)
                .title("route.rooms.title")
                .titleField(ROOM.NAME)
                .descriptionField(ROOM.DESCRIPTION)
                .searchField(ROOM.NAME)
                .form(roomForm)
                .build());

        routes.put("resource-view", JooqMasterDetailRoute.builder()
                .dataStoreConfig(roomConfig)
                .iconFactory(LucideIcon.BUILDING::create)
                .title("route.resource_view.title")
                .titleField(ROOM.NAME)
                .form(roomDetailForm)
                .build());

        routes.put("types", JooqGridRoute.builder()
                .dataStoreConfig(typeConfig)
                .iconFactory(LucideIcon.LIST::create)
                .title("route.types.title")
                .titleField(APPOINTMENT_TYPE.NAME)
                .descriptionField(APPOINTMENT_TYPE.DESCRIPTION)
                .searchField(APPOINTMENT_TYPE.NAME)
                .form(typeForm)
                .build());

        var emailTemplatesRoute = JooqListRoute.builder()
                .dataStoreConfig(emailTemplatesConfig)
                .iconFactory(LucideIcon.MAIL::create)
                .title("route.email_templates.title")
                .hiddenInMenu(true)
                .searchField(EMAIL_TEMPLATES.NAME)
                .columns(List.of(
                        JooqFormElement.of(EMAIL_TEMPLATES.NAME, "route.email_templates.labels.name").build(),
                        JooqFormElement.of(EMAIL_TEMPLATES.TEMPLATE_TYPE, "route.email_templates.labels.type").build(),
                        JooqFormElement.of(EMAIL_TEMPLATES.SUBJECT, "route.email_templates.labels.subject").build()))
                .form(emailTemplatesForm)
                .build();
        routes.put("email-templates", emailTemplatesRoute);

        routes.put("settings", JooqSettingsRoute.builder()
                .dataStoreConfig(settingsConfig)
                .iconFactory(LucideIcon.SETTINGS::create)
                .title("route.settings.title")
                // Opening and closing time belong together, and bookings follow them at once
                .instantSave(false)
                .sections(List.of(
                        SettingsRoute.SettingsSection.<TableField<?, ?>>builder()
                                .title("route.settings.section.booking")
                                .items(List.of(
                                        setting(SETTINGS.OPENING_DAYS, "route.settings.labels.opening_days", "route.settings.labels.opening_days.summary"),
                                        setting(SETTINGS.OPENS_AT, "route.settings.labels.opens_at", "route.settings.labels.opens_at.summary"),
                                        setting(SETTINGS.CLOSES_AT, "route.settings.labels.closes_at", "route.settings.labels.closes_at.summary"),
                                        setting(SETTINGS.USER_AGREEMENT_TEXT, "route.settings.labels.user_agreement_text", "route.settings.labels.user_agreement_text.summary")))
                                .build(),
                        SettingsRoute.SettingsSection.<TableField<?, ?>>builder()
                                .title("route.settings.section.emails")
                                .description("route.settings.section.emails.description")
                                .items(List.of(
                                        setting(SETTINGS.DEFAULT_EMAIL_TEMPLATE_ID, "route.settings.labels.default_email_template", "route.settings.labels.default_email_template.summary"),
                                        setting(SETTINGS.CANCELLATION_EMAIL_TEMPLATE_ID, "route.settings.labels.cancellation_email_template", "route.settings.labels.cancellation_email_template.summary"),
                                        setting(SETTINGS.STAFF_EMAIL_TEMPLATE_ID, "route.settings.labels.staff_email_template", "route.settings.labels.staff_email_template.summary"),
                                        SettingsRoute.SettingsItem.<TableField<?, ?>>builder()
                                                .title("route.email_templates.title")
                                                .summary("route.email_templates.summary")
                                                .subRoute("email-templates").build()))
                                .build(),
                        SettingsRoute.SettingsSection.<TableField<?, ?>>builder()
                                .title("route.settings.section.team")
                                .items(List.of(
                                        SettingsRoute.SettingsItem.<TableField<?, ?>>builder()
                                                .title("route.members.title").summary("route.members.summary").subRoute("members")
                                                .writeRoles(List.of("admin")).readOnlyRoles(List.of("admin")).build(),
                                        SettingsRoute.SettingsItem.<TableField<?, ?>>builder()
                                                .title("route.invitations.title").summary("route.invitations.summary").subRoute("invitations")
                                                .writeRoles(List.of("admin")).readOnlyRoles(List.of("admin")).build()))
                                .build(),
                        SettingsRoute.SettingsSection.<TableField<?, ?>>builder()
                                .title("route.settings.section.integrations")
                                .items(List.of(SettingsRoute.SettingsItem.<TableField<?, ?>>builder()
                                        .title("api-keys.title")
                                        .summary("route.settings.api-keys.summary")
                                        .subRoute("api-keys").build()))
                                .build()))
                .routes(Map.of(
                        "email-templates", emailTemplatesRoute,
                        "members", membersRoute(colleagueStore),
                        "invitations", invitationsRoute(),
                        "api-keys", JooqPageRoute.builder()
                                .title("api-keys.title")
                                .iconFactory(LucideIcon.KEY::create)
                                .section((context, query) -> new ApiKeysView<>(context))
                                .build()))
                .build());

        LinkedHashMap<String, String> recurrenceFrequencies = new LinkedHashMap<>();
        recurrenceFrequencies.put("NONE", "selects.recurrence-frequency.none");
        recurrenceFrequencies.put("DAILY", "selects.recurrence-frequency.daily");
        recurrenceFrequencies.put("WEEKLY", "selects.recurrence-frequency.weekly");
        recurrenceFrequencies.put("MONTHLY", "selects.recurrence-frequency.monthly");
        recurrenceFrequencies.put("YEARLY", "selects.recurrence-frequency.yearly");

        LinkedHashMap<String, String> roles = new LinkedHashMap<>();
        roles.put("staff", "selects.role.staff");
        roles.put("manager", "selects.role.manager");
        roles.put("admin", "selects.role.admin");

        LinkedHashMap<DayOfWeek, String> days = new LinkedHashMap<>();
        days.put(DayOfWeek.MONDAY, "selects.days.monday");
        days.put(DayOfWeek.TUESDAY, "selects.days.tuesday");
        days.put(DayOfWeek.WEDNESDAY, "selects.days.wednesday");
        days.put(DayOfWeek.THURSDAY, "selects.days.thursday");
        days.put(DayOfWeek.FRIDAY, "selects.days.friday");
        days.put(DayOfWeek.SATURDAY, "selects.days.saturday");
        days.put(DayOfWeek.SUNDAY, "selects.days.sunday");

        LinkedHashMap<String, String> appointmentStatuses = new LinkedHashMap<>();
        appointmentStatuses.put("SCHEDULED", "selects.appointment-status.scheduled");
        appointmentStatuses.put("CONFIRMED", "selects.appointment-status.confirmed");
        appointmentStatuses.put("COMPLETED", "selects.appointment-status.completed");
        appointmentStatuses.put("CANCELLED", "selects.appointment-status.cancelled");

        LinkedHashMap<String, String> emailTemplateTypes = new LinkedHashMap<>();
        emailTemplateTypes.put("CONFIRMATION", "selects.email-template-type.confirmation");
        emailTemplateTypes.put("REMINDER", "selects.email-template-type.reminder");
        emailTemplateTypes.put("CANCELLATION", "selects.email-template-type.cancellation");
        emailTemplateTypes.put("STAFF_NOTIFICATION", "selects.email-template-type.staff_notification");

        return JooqApplication.builder()
                .applicationName("application.name")
                .applicationLogo("VAADIN/branding/logo.png")
                .publicViews(java.util.Set.of(BookingView.class, MyAppointmentView.class, InvitationView.class))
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
                        // Somebody can have another role in each company
                        .roleResolutionStrategy((reflection, user, target) -> company.membership((UsersRecord) user).stream()
                                .map(member -> new SimpleGrantedAuthority(member.getRole())).toList())
                        .availableRoles(com.github.appreciated.vortex_forge.core.config.model.Roles.builder().roles(List.of("admin", "manager", "staff")).build())
                        .defaultReadRoles(List.of("admin", "manager", "staff"))
                        .defaultWriteRoles(List.of("admin", "manager"))
                        .loginView(DemoLoginView.class)
                        .username(JooqFormElement.of(USERS.USERNAME, "route.users.labels.username").build())
                        .password(JooqFormElement.of(USERS.PASSWORD_HASH, "route.users.labels.password").build())
                        .apiKeys(new ApiKeys<>(apiKeyConfig, USER_API_KEY.USER_ID, USER_API_KEY.KEY_HASH, USER_API_KEY.TITLE, USER_API_KEY.CREATED_AT))
                        .build())
                .routes(routes)
                .apiVersions(ApiVersions.startingWith("2027-01-01"))
                // A key belongs to a user, whose company the datastores apply here as well
                .apiResources(Map.of(
                        "appointments", JooqApiResource.builder()
                                .dataStoreConfig(appointmentConfig)
                                .fields(List.of(
                                        ApiResourceField.of(APPOINTMENT.START_TIME, "start"),
                                        ApiResourceField.of(APPOINTMENT.END_TIME, "end"),
                                        ApiResourceField.of(APPOINTMENT.APPOINTMENT_TYPE_ID, "service"),
                                        ApiResourceField.of(APPOINTMENT.PERSON_ID, "specialist"),
                                        ApiResourceField.of(APPOINTMENT.ROOM_ID, "room"),
                                        ApiResourceField.of(APPOINTMENT.CUSTOMER_ID, "customer"),
                                        ApiResourceField.of(APPOINTMENT.CUSTOMER_NAME, "customerName"),
                                        ApiResourceField.of(APPOINTMENT.CUSTOMER_EMAIL, "customerEmail"),
                                        ApiResourceField.of(APPOINTMENT.STATUS)))
                                .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE))
                                .writeRoles(List.of("admin", "manager", "staff"))
                                .build(),
                        "customers", JooqApiResource.builder()
                                .dataStoreConfig(customerConfig)
                                .fields(List.of(
                                        ApiResourceField.of(CUSTOMER.NAME),
                                        ApiResourceField.of(CUSTOMER.EMAIL)))
                                .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE))
                                .build(),
                        "services", JooqApiResource.builder()
                                .dataStoreConfig(typeConfig)
                                .fields(List.of(
                                        ApiResourceField.of(APPOINTMENT_TYPE.NAME),
                                        ApiResourceField.of(APPOINTMENT_TYPE.DESCRIPTION),
                                        ApiResourceField.of(APPOINTMENT_TYPE.IS_ACTIVE, "active")))
                                .build(),
                        "specialists", JooqApiResource.builder()
                                .dataStoreConfig(personConfig)
                                .fields(List.of(
                                        ApiResourceField.of(PERSON.NAME),
                                        ApiResourceField.of(PERSON.TITLE),
                                        ApiResourceField.of(PERSON.EMAIL),
                                        ApiResourceField.of(PERSON.IS_ACTIVE, "active")))
                                .build(),
                        "rooms", JooqApiResource.builder()
                                .dataStoreConfig(roomConfig)
                                .fields(List.of(
                                        ApiResourceField.of(ROOM.NAME),
                                        ApiResourceField.of(ROOM.CAPACITY),
                                        ApiResourceField.of(ROOM.IS_ACTIVE, "active")))
                                .build()))
                .selects(Selects.builder()
                        .configs(Map.of(
                                "role", roles,
                                "recurrence-frequency", recurrenceFrequencies,
                                "days", days,
                                "appointment-status", appointmentStatuses,
                                "email-template-type", emailTemplateTypes))
                        .build())
                .notificationPanelConfiguration(NotificationPanelConfiguration.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(notificationConfig)
                        .userField(NOTIFICATION.USER_ID)
                        .timestampField(NOTIFICATION.CREATED_AT)
                        .messageField(NOTIFICATION.MESSAGE)
                        .messageParametersField(NOTIFICATION.MESSAGE_PARAMETERS)
                        .readStatusField(NOTIFICATION.IS_READ)
                        .linkField(NOTIFICATION.LINK)
                        .readStatusValueForRead(1)
                        .readStatusValueForUnread(0)
                        .build())
                .build();
    }

    private RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>> membersRoute(JooqDataStore<UsersRecord> colleagueStore) {
        return JooqListRoute.builder()
                .dataStoreConfig(JooqDataStoreConfig.of(MEMBERSHIP)
                        .dataStoreInstance(team.members())
                        .fields(Map.of(
                                MEMBERSHIP.USER_ID, JooqReferenceField.builder().dataStore(colleagueStore).field(MEMBERSHIP.USER_ID)
                                        .searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                                MEMBERSHIP.ROLE, JooqSelectField.builder().required(true).values("role").build()))
                        .build())
                .iconFactory(LucideIcon.USERS::create)
                .title("route.members.title")
                .writeRoles(List.of("admin"))
                .readOnlyRoles(List.of("admin"))
                .createButtonHidden(true)
                .columns(List.of(
                        JooqFormElement.of(MEMBERSHIP.USER_ID, "route.members.labels.user").build(),
                        JooqFormElement.of(MEMBERSHIP.ROLE, "route.members.labels.role").build()))
                .form(JooqFormRoute.builder()
                        .titleField(MEMBERSHIP.USER_ID)
                        .fields(List.of(JooqFormElement.of(MEMBERSHIP.ROLE, "route.members.labels.role").build()))
                        .build())
                .build();
    }

    private RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>> invitationsRoute() {
        return JooqListRoute.builder()
                .dataStoreConfig(JooqDataStoreConfig.of(INVITATION)
                        .dataStoreInstance(team.invitations())
                        .fields(Map.of(
                                INVITATION.EMAIL, JooqEmailField.builder().required(true).build(),
                                INVITATION.ROLE, JooqSelectField.builder().required(true).values("role").build(),
                                INVITATION.EXPIRES_AT, JooqDateTimePickerField.builder().moment(true).build()))
                        .build())
                .iconFactory(LucideIcon.MAIL::create)
                .title("route.invitations.title")
                .writeRoles(List.of("admin"))
                .readOnlyRoles(List.of("admin"))
                .columns(List.of(
                        JooqFormElement.of(INVITATION.EMAIL, "route.invitations.labels.email").build(),
                        JooqFormElement.of(INVITATION.ROLE, "route.members.labels.role").build(),
                        JooqFormElement.of(INVITATION.EXPIRES_AT, "route.invitations.labels.expires_at").build()))
                .form(JooqFormRoute.builder()
                        .titleField(INVITATION.EMAIL)
                        .fields(List.of(
                                JooqFormElement.of(INVITATION.EMAIL, "route.invitations.labels.email").helperText("route.invitations.labels.email.helper").build(),
                                JooqFormElement.of(INVITATION.ROLE, "route.members.labels.role").build()))
                        .build())
                .build();
    }

    private static SettingsRoute.SettingsItem<TableField<?, ?>> setting(TableField<?, ?> field, String title, String summary) {
        return SettingsRoute.SettingsItem.<TableField<?, ?>>builder().field(field).title(title).summary(summary).build();
    }

    /** Names that start with the text come first, then similar ones, so that a typo doesn't lead to a second customer. */
    private List<Integer> findCustomers(String text, int offset, int limit) {
        var similarity = DSL.field("word_similarity({0}, {1})", Double.class, DSL.val(text), CUSTOMER.NAME);
        return dsl.select(CUSTOMER.ID).from(CUSTOMER)
                .where(CUSTOMER.COMPANY_ID.eq(company.id()), CUSTOMER.DELETED_AT.isNull(),
                        CUSTOMER.NAME.containsIgnoreCase(text).or(CUSTOMER.EMAIL.containsIgnoreCase(text))
                                .or(DSL.condition("{0} <% {1}", DSL.val(text), CUSTOMER.NAME)))
                .orderBy(DSL.field(CUSTOMER.NAME.startsWithIgnoreCase(text)).desc(), similarity.desc(), CUSTOMER.NAME, CUSTOMER.ID)
                .offset(offset).limit(limit)
                .fetch(CUSTOMER.ID);
    }

    /** The next appointments of a customer first, then the latest ones. */
    private List<Integer> findAppointments(String text, int offset, int limit) {
        var now = LocalDateTime.now();
        return dsl.select(APPOINTMENT.ID).from(APPOINTMENT)
                .where(APPOINTMENT.COMPANY_ID.eq(company.id()), APPOINTMENT.CUSTOMER_NAME.containsIgnoreCase(text))
                .orderBy(DSL.field(APPOINTMENT.END_TIME.ge(now)).desc(),
                        DSL.when(APPOINTMENT.END_TIME.ge(now), APPOINTMENT.START_TIME).asc(),
                        APPOINTMENT.START_TIME.desc(), APPOINTMENT.ID)
                .offset(offset).limit(limit)
                .fetch(APPOINTMENT.ID);
    }

    private void warnAboutAppointments(AbsenceRecord absence, JooqDataStore<NotificationRecord> notifications) {
        long affected = appointmentBusinessService.affectedAppointments(absence);
        Integer user = currentUser.id();
        if (affected == 0 || user == null) return;
        var warning = notifications.newInstance();
        warning.setUserId(user);
        warning.setMessage("notification.absence");
        warning.setMessageParameters(NotificationParameters.of(absence.getReason(), absence.getFirstDay(), absence.getLastDay(), affected));
        warning.setLink("/absences/" + absence.getId());
        warning.setIsRead(0);
        warning.setCreatedAt(LocalDateTime.now());
        notifications.insertRecord(warning);
    }

    private static VortexFieldFactory<TableRecord<?>, TableField<?, ?>, TableImpl<?>> emailSubject() {
        return new VortexFieldFactory<>() {
            @Override
            public Component createComponent(TableImpl<?> table, TableField<?, ?> field, Field<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config,
                                             VortexContext<TableRecord<?>, TableField<?, ?>, TableImpl<?>> context) {
                return new EmailSubjectField();
            }

            @Override
            public Collection<Class<?>> getExpectedJavaTypes() {
                return List.of(String.class);
            }
        };
    }

    private static TimeField<TableRecord<?>, TableField<?, ?>, TableImpl<?>> workingHours() {
        return TimeField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().step(Duration.ofMinutes(15)).build();
    }
}
