package com.github.appreciated.vortex_crud.demo.resourceplanner.service;

import java.util.Optional;
import java.util.TreeMap;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.ResourcePlannerConfig;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.*;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.*;

@Component
public class AppointmentBusinessService {
    private static final Logger log = LoggerFactory.getLogger(AppointmentBusinessService.class);
    private final ObjectProvider<VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> config;
    private final ObjectProvider<ResourcePlannerConfig> planner;
    private final ObjectProvider<JavaMailSender> emailSender;
    private final VortexCrudTransactions transactions;
    private final String publicUrl;
    private final String sender;

    public AppointmentBusinessService(
            ObjectProvider<VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> config,
            ObjectProvider<ResourcePlannerConfig> planner, ObjectProvider<JavaMailSender> emailSender,
            VortexCrudTransactions transactions, @Value("${slotwell.public-url}") String publicUrl,
            @Value("${slotwell.mail-sender}") String sender) {
        this.sender = sender;
        this.publicUrl = publicUrl;
        this.config = config;
        this.planner = planner;
        this.emailSender = emailSender;
        this.transactions = transactions;
    }

    private static final int ROOMS_PER_QUERY = 100;

    public record Slot(LocalDateTime start, LocalDateTime end, Integer room) {}

    public List<AppointmentTypeRecord> activeTypes(String name, int offset, int limit) {
        return store("types").getRecordsFromTableWhereColumnLikeAndFiltersEqual(APPOINTMENT_TYPE.NAME, name,
                        List.of(new StaticRouteFilter<>(APPOINTMENT_TYPE.IS_ACTIVE, true)), offset, limit)
                .stream().map(AppointmentTypeRecord.class::cast).toList();
    }

    public Optional<AppointmentTypeRecord> activeType(int typeId) {
        return Optional.ofNullable((AppointmentTypeRecord) store("types").getRecordById(typeId))
                .filter(type -> Boolean.TRUE.equals(type.getIsActive()));
    }

    public List<PersonRecord> specialists(int typeId) {
        var ids = planner.getObject().qualifications().dataStoreInstance().getRecordsFromTableWhereColumnEquals(
                        PERSON_APPOINTMENT_TYPE.APPOINTMENT_TYPE_ID, typeId, 0, Integer.MAX_VALUE).stream()
                .map(PersonAppointmentTypeRecord.class::cast).map(row -> row.getPersonId().toString()).distinct().toList();
        return ids.isEmpty() ? List.of() : store("persons").getRecordsFromTableWhereColumnIn(PERSON.ID, ids, 0, ids.size())
                .stream().map(PersonRecord.class::cast).filter(person -> Boolean.TRUE.equals(person.getIsActive())).toList();
    }

    public List<Slot> availableSlots(int typeId, int personId, LocalDate date) {
        return availableSlots(typeId, personId, date, null);
    }

    /** Other times for an appointment. Its own time doesn't block them. */
    public List<Slot> otherSlots(AppointmentRecord appointment, LocalDate date) {
        if (appointment.getPersonId() == null) return List.of();
        return availableSlots(appointment.getAppointmentTypeId(), appointment.getPersonId(), date, appointment.getId()).stream()
                .filter(slot -> !slot.start().equals(appointment.getStartTime())).toList();
    }

    private List<Slot> availableSlots(int typeId, int personId, LocalDate date, Integer excludedId) {
        var type = activeType(typeId).orElse(null);
        var person = specialists(typeId).stream().filter(p -> p.getId() == personId).findFirst().orElse(null);
        if (type == null || person == null) return List.of();
        Integer minutes = type.getDurationMinutes();
        if (minutes == null || minutes <= 0 || minutes > 1440) return List.of();

        if (absence(personId, date, date).isPresent()) return List.of();

        var open = date.atTime(timeOrDefault(person.getWorkingHoursStart(), LocalTime.of(9, 0)));
        var close = date.atTime(timeOrDefault(person.getWorkingHoursEnd(), LocalTime.of(17, 0)));
        var booked = appointmentsWithin(open, close).stream().filter(row -> !row.getId().equals(excludedId)).toList();
        var busy = booked.stream().filter(row -> Objects.equals(row.getPersonId(), personId)).toList();
        var free = new ArrayList<Slot>();
        var now = LocalDateTime.now();
        for (var start = open; !start.plusMinutes(minutes).isAfter(close); start = start.plusMinutes(30)) {
            var end = start.plusMinutes(minutes);
            if (start.isAfter(now) && !overlaps(busy, null, start, end)) free.add(new Slot(start, end, null));
        }
        return Boolean.TRUE.equals(type.getRequiresRoom()) ? withRooms(free, booked) : free;
    }

    /** The first available room for each slot. Slots without one are left out. */
    private List<Slot> withRooms(List<Slot> slots, List<AppointmentRecord> booked) {
        var roomBookings = booked.stream().filter(row -> row.getRoomId() != null)
                .collect(Collectors.groupingBy(AppointmentRecord::getRoomId));
        var result = new TreeMap<LocalDateTime, Slot>();
        List<TableRecord<?>> rooms;
        int offset = 0;
        do {
            rooms = store("rooms").getRecordsFromTableWhereColumnEquals(ROOM.IS_ACTIVE, true, offset, ROOMS_PER_QUERY);
            for (var slot : slots) {
                if (result.containsKey(slot.start())) continue;
                rooms.stream().map(RoomRecord.class::cast)
                        .filter(room -> withinHours(slot.start(), slot.end(), room.getWorkingHoursStart(), room.getWorkingHoursEnd())
                                && !overlaps(roomBookings.getOrDefault(room.getId(), List.of()), null, slot.start(), slot.end()))
                        .findFirst().ifPresent(room -> result.put(slot.start(), new Slot(slot.start(), slot.end(), room.getId())));
            }
            offset += ROOMS_PER_QUERY;
        } while (rooms.size() == ROOMS_PER_QUERY && result.size() < slots.size());
        return List.copyOf(result.values());
    }

    public AppointmentRecord bookGuest(int typeId, int personId, Slot slot, String name, String email) {
        return transactions.execute(() -> {
            if (!availableSlots(typeId, personId, slot.start().toLocalDate()).contains(slot)) {
                throw HookValidationException.of("This time is no longer available. Please choose another.");
            }
            var appointments = store("appointments");
            var record = (AppointmentRecord) appointments.newInstance();
            record.setAppointmentTypeId(typeId);
            record.setPersonId(personId);
            record.setRoomId(slot.room());
            record.setStartTime(slot.start());
            record.setEndTime(slot.end());
            record.setCustomerName(name.strip());
            record.setCustomerEmail(email.strip());
            record.setUserAgreementAccepted(true);
            record.setStatus("CONFIRMED");
            record.setCreatedAt(LocalDateTime.now());
            appointments.insertRecord(record);
            notifyStaff(record, "New booking", null);
            return record;
        });
    }

    public void addCancellationToken(AppointmentRecord record) {
        record.setCancellationToken(UUID.randomUUID().toString());
    }

    /** The appointment of a guest's personal link, unless it is over or already cancelled. */
    public Optional<AppointmentRecord> changeable(String token) {
        return store("appointments").getRecordsFromTableWhereColumnEquals(APPOINTMENT.CANCELLATION_TOKEN, token, 0, 1).stream()
                .map(AppointmentRecord.class::cast)
                .filter(row -> !"CANCELLED".equals(row.getStatus()) && row.getStartTime().isAfter(LocalDateTime.now()))
                .findFirst();
    }

    public boolean cancel(String token) {
        return transactions.execute(() -> {
            var appointment = changeable(token);
            appointment.ifPresent(record -> {
                record.setStatus("CANCELLED");
                store("appointments").updateRecordById(record);
                notifyStaff(record, "Appointment cancelled", null);
            });
            return appointment.isPresent();
        });
    }

    /** Moves the appointment with its specialist and service. Empty if the link can't be used anymore. */
    public Optional<AppointmentRecord> reschedule(String token, Slot slot) {
        return transactions.execute(() -> {
            var appointment = changeable(token);
            appointment.ifPresent(record -> {
                if (!otherSlots(record, slot.start().toLocalDate()).contains(slot)) {
                    throw HookValidationException.of("This time is no longer available. Please choose another.");
                }
                var previous = record.getStartTime();
                record.setStartTime(slot.start());
                record.setEndTime(slot.end());
                record.setRoomId(slot.room());
                store("appointments").updateRecordById(record);
                notifyStaff(record, "Appointment moved", previous);
            });
            return appointment;
        });
    }

    public void availabilityCheck(AppointmentRecord record) {
        if ("CANCELLED".equals(record.getStatus())) return;
        var start = record.getStartTime();
        var end = record.getEndTime();
        if (start == null || end == null) return;
        if (!end.isAfter(start)) {
            throw HookValidationException.forField(APPOINTMENT.END_TIME, "End time must be after start time.");
        }

        var errors = HookValidationException.builder();
        if (record.getRoomId() != null) {
            var room = (RoomRecord) store("rooms").getRecordById(record.getRoomId());
            if (room != null) {
                checkResource(record, APPOINTMENT.ROOM_ID, room.getId(), "Room",
                        room.getWorkingHoursStart(), room.getWorkingHoursEnd(), errors);
            }
        }
        absence(record.getPersonId(), start.toLocalDate(), end.toLocalDate()).filter(absence -> !keepsItsTime(record))
                .ifPresent(absence -> errors.fieldError(absence.getPersonId() == null ? APPOINTMENT.START_TIME : APPOINTMENT.PERSON_ID,
                        "Not available from " + absence.getFirstDay() + " to " + absence.getLastDay() + ": " + absence.getReason()));
        if (record.getPersonId() != null) {
            var person = (PersonRecord) store("persons").getRecordById(record.getPersonId());
            if (person != null) {
                checkResource(record, APPOINTMENT.PERSON_ID, person.getId(), "Person",
                        person.getWorkingHoursStart(), person.getWorkingHoursEnd(), errors);
            }
        }
        if (errors.hasErrors()) throw errors.build();
    }

    /** The first absence of the person or holiday within these days. */
    private Optional<AbsenceRecord> absence(Integer personId, LocalDate from, LocalDate to) {
        return store("absences").getRecordsFromTableWhereFiltersEqual(
                        List.of(new PeriodRouteFilter<>(ABSENCE.FIRST_DAY, ABSENCE.LAST_DAY, from.atStartOfDay(), to.atStartOfDay())), 0, Integer.MAX_VALUE)
                .stream().map(AbsenceRecord.class::cast)
                .filter(absence -> absence.getPersonId() == null || absence.getPersonId().equals(personId)).findFirst();
    }

    /** Appointments from before an absence was entered can still be completed or get another room. */
    private boolean keepsItsTime(AppointmentRecord record) {
        var stored = record.getId() == null ? null : (AppointmentRecord) store("appointments").getRecordById(record.getId());
        return stored != null && !"CANCELLED".equals(stored.getStatus())
                && stored.getStartTime().equals(record.getStartTime()) && stored.getEndTime().equals(record.getEndTime())
                && Objects.equals(stored.getPersonId(), record.getPersonId());
    }

    public void checkDays(AbsenceRecord absence) {
        if (absence.getLastDay().isBefore(absence.getFirstDay())) {
            throw HookValidationException.forField(ABSENCE.LAST_DAY, "The last day must not be before the first day.");
        }
    }

    /** Upcoming appointments that somebody has to move or cancel because of the absence. */
    public long affectedAppointments(AbsenceRecord absence) {
        var now = LocalDateTime.now();
        return appointmentsWithin(absence.getFirstDay().atStartOfDay(), absence.getLastDay().atTime(LocalTime.MAX)).stream()
                .filter(row -> row.getStartTime().isAfter(now))
                .filter(row -> absence.getPersonId() == null || absence.getPersonId().equals(row.getPersonId())).count();
    }

    private void checkResource(AppointmentRecord record, TableField<AppointmentRecord, Integer> field,
                               int id, String label, String open, String close, HookValidationException.Builder errors) {
        if (!withinHours(record.getStartTime(), record.getEndTime(), open, close)) {
            errors.fieldError(field, label + " is not available during these hours (" + open + " - " + close + ").");
        } else if (overlaps(appointmentsWithin(record.getStartTime(), record.getEndTime(), new StaticRouteFilter<>(field, id)), record.getId(), record.getStartTime(), record.getEndTime())) {
            errors.fieldError(field, label + " is not available for the selected time.");
        }
    }

    @SafeVarargs
    private List<AppointmentRecord> appointmentsWithin(LocalDateTime from, LocalDateTime to, RouteFilter<TableField<?, ?>>... others) {
        var filters = new ArrayList<RouteFilter<TableField<?, ?>>>(List.of(others));
        filters.add(new PeriodRouteFilter<>(APPOINTMENT.START_TIME, APPOINTMENT.END_TIME, from, to));
        return store("appointments").getRecordsFromTableWhereFiltersEqual(filters, 0, Integer.MAX_VALUE)
                .stream().map(AppointmentRecord.class::cast).filter(row -> !"CANCELLED".equals(row.getStatus())).toList();
    }

    private static boolean overlaps(List<AppointmentRecord> appointments, Integer excludedId, LocalDateTime start, LocalDateTime end) {
        return appointments.stream().anyMatch(row -> !Objects.equals(row.getId(), excludedId)
                && row.getStartTime().isBefore(end) && row.getEndTime().isAfter(start));
    }

    private static boolean withinHours(LocalDateTime start, LocalDateTime end, String open, String close) {
        if (open == null && close == null) return true;
        return start.toLocalDate().equals(end.toLocalDate())
                && !start.toLocalTime().isBefore(timeOrDefault(open, LocalTime.MIN))
                && !end.toLocalTime().isAfter(timeOrDefault(close, LocalTime.MAX));
    }

    private static LocalTime timeOrDefault(String value, LocalTime fallback) {
        try {
            return value == null ? fallback : LocalTime.parse(value);
        } catch (DateTimeParseException invalidHours) {
            return fallback;
        }
    }

    public void onAppointmentCreated(AppointmentRecord record) {
        if (!processRecurrence(record)) sendEmailNotification(record);
    }

    private boolean processRecurrence(AppointmentRecord record) {
        String frequency = record.getRecurrenceFrequency();
        var endDate = record.getRecurrenceEndDate();
        if (frequency == null || "NONE".equals(frequency) || record.getRecurrenceGroupId() != null || endDate == null) {
            return false;
        }
        int interval = Objects.requireNonNullElse(record.getRecurrenceInterval(), 1);
        var start = nextDate(record.getStartTime(), frequency, interval);
        var end = nextDate(record.getEndTime(), frequency, interval);
        if (!start.isAfter(record.getStartTime())) {
            throw HookValidationException.forField(APPOINTMENT.RECURRENCE_INTERVAL, "Recurrence must advance the appointment date.");
        }

        var appointments = store("appointments");
        record.setRecurrenceGroupId(record.getId());
        appointments.updateRecordById(record);
        while (start.isBefore(endDate)) {
            var occurrence = (AppointmentRecord) appointments.newInstance();
            occurrence.from(record);
            occurrence.setId(null);
            occurrence.setStartTime(start);
            occurrence.setEndTime(end);
            occurrence.setRecurrenceFrequency("NONE");
            if (absence(record.getPersonId(), start.toLocalDate(), end.toLocalDate()).isEmpty()) {
                appointments.insertRecord(occurrence);
            }
            start = nextDate(start, frequency, interval);
            end = nextDate(end, frequency, interval);
        }
        return true;
    }

    public LocalDateTime nextDate(LocalDateTime date, String frequency, int interval) {
        return switch (frequency) {
            case "DAILY" -> date.plusDays(interval);
            case "WEEKLY" -> date.plusWeeks(interval);
            case "MONTHLY" -> date.plusMonths(interval);
            case "YEARLY" -> date.plusYears(interval);
            default -> date;
        };
    }

    public void sendEmailNotification(AppointmentRecord record) {
        if ("COMPLETED".equals(record.getStatus())) return;
        var customer = record.getCustomerId() == null ? null
                : (CustomerRecord) store("customers").getRecordById(record.getCustomerId());
        String recipient = customer == null ? record.getCustomerEmail() : customer.getEmail();
        if (recipient == null || recipient.isBlank()) return;

        var message = message(recipient);
        message.setSubject("Appointment Update");
        message.setText("Your appointment on " + record.getStartTime() + " is " + record.getStatus() + ".");
        var template = template("CANCELLED".equals(record.getStatus())
                ? SettingsRecord::getCancellationEmailTemplateId : SettingsRecord::getDefaultEmailTemplateId);
        if (template != null) fill(message, template, placeholders(record, customer));
        sendAfterCommit(message);
    }

    /** Tells the specialist what a guest did. Staff who change the calendar themselves get no email. */
    private void notifyStaff(AppointmentRecord record, String event, LocalDateTime previousTime) {
        if (record.getPersonId() == null) return;
        var person = (PersonRecord) store("persons").getRecordById(record.getPersonId());
        var template = template(SettingsRecord::getStaffEmailTemplateId);
        if (template == null || person == null || person.getEmail() == null || person.getEmail().isBlank()) return;

        var customer = record.getCustomerId() == null ? null
                : (CustomerRecord) store("customers").getRecordById(record.getCustomerId());
        var values = placeholders(record, customer);
        values.put("event", event);
        values.put("previous_time", previousTime == null ? null : previousTime.toLocalDate() + " at " + previousTime.toLocalTime());
        var message = message(person.getEmail());
        fill(message, template, values);
        sendAfterCommit(message);
    }

    private SimpleMailMessage message(String recipient) {
        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(recipient);
        return message;
    }

    private static void fill(SimpleMailMessage message, EmailTemplatesRecord template, Map<String, Object> values) {
        if (template.getSubject() != null) message.setSubject(replacePlaceholders(template.getSubject(), values));
        if (template.getBody() != null) message.setText(replacePlaceholders(template.getBody(), values));
    }

    private void sendAfterCommit(SimpleMailMessage message) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { send(message); }
            });
        } else {
            send(message);
        }
    }

    private void send(SimpleMailMessage message) {
        try {
            var mailServer = emailSender.getIfAvailable();
            if (mailServer != null) {
                mailServer.send(message);
            } else {
                log.info("Mock appointment email: {}", message.getSubject());
            }
        } catch (RuntimeException failure) {
            log.error("Failed to send appointment email", failure);
        }
    }

    private EmailTemplatesRecord template(Function<SettingsRecord, Integer> setting) {
        var settings = (SettingsRecord) store("settings").getRecordById(1);
        if (settings == null) return null;
        Integer id = setting.apply(settings);
        return id == null ? null : (EmailTemplatesRecord) store("email-templates").getRecordById(id);
    }

    private Map<String, Object> placeholders(AppointmentRecord record, CustomerRecord customer) {
        var type = (AppointmentTypeRecord) store("types").getRecordById(record.getAppointmentTypeId());
        var person = record.getPersonId() == null ? null : (PersonRecord) store("persons").getRecordById(record.getPersonId());
        var room = record.getRoomId() == null ? null : (RoomRecord) store("rooms").getRecordById(record.getRoomId());
        var values = new HashMap<String, Object>();
        values.put("customer_name", customer == null ? record.getCustomerName() : customer.getName());
        values.put("customer_email", customer == null ? record.getCustomerEmail() : customer.getEmail());
        values.put("date", record.getStartTime().toLocalDate());
        values.put("time", record.getStartTime().toLocalTime());
        values.put("duration", Duration.between(record.getStartTime(), record.getEndTime()).toMinutes());
        values.put("status", record.getStatus());
        values.put("appointment_type", type.getName());
        values.put("person_name", person == null ? null : person.getName());
        values.put("room_name", room == null ? null : room.getName());
        values.put("manage_url", publicUrl + "/my-appointment?token=" + record.getCancellationToken());
        return values;
    }

    private static String replacePlaceholders(String text, Map<String, Object> values) {
        for (var value : values.entrySet()) {
            text = text.replace("{{" + value.getKey() + "}}", Objects.toString(value.getValue(), "–"));
        }
        return text;
    }

    @SuppressWarnings("unchecked")
    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>)
                config.getObject().configuration().routes().get(route).dataStoreInstance();
    }
}
