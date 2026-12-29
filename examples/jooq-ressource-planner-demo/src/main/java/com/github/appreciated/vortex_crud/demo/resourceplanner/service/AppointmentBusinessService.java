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
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.*;

@Component
public class AppointmentBusinessService {
    private static final Logger log = LoggerFactory.getLogger(AppointmentBusinessService.class);
    private final ObjectProvider<VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> config;
    private final ObjectProvider<ResourcePlannerConfig> planner;
    private final ObjectProvider<JavaMailSender> emailSender;
    private final VortexCrudTransactions transactions;

    public AppointmentBusinessService(
            ObjectProvider<VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> config,
            ObjectProvider<ResourcePlannerConfig> planner, ObjectProvider<JavaMailSender> emailSender,
            VortexCrudTransactions transactions) {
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
        var type = activeType(typeId).orElse(null);
        var person = specialists(typeId).stream().filter(p -> p.getId() == personId).findFirst().orElse(null);
        if (type == null || person == null) return List.of();
        Integer minutes = type.getDurationMinutes();
        if (minutes == null || minutes <= 0 || minutes > 1440) return List.of();

        var open = date.atTime(timeOrDefault(person.getWorkingHoursStart(), LocalTime.of(9, 0)));
        var close = date.atTime(timeOrDefault(person.getWorkingHoursEnd(), LocalTime.of(17, 0)));
        var booked = appointmentsWithin(open, close);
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

    public void bookGuest(int typeId, int personId, Slot slot, String name, String email) {
        transactions.executeWithoutResult(() -> {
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
        if (record.getPersonId() != null) {
            var person = (PersonRecord) store("persons").getRecordById(record.getPersonId());
            if (person != null) {
                checkResource(record, APPOINTMENT.PERSON_ID, person.getId(), "Person",
                        person.getWorkingHoursStart(), person.getWorkingHoursEnd(), errors);
            }
        }
        if (errors.hasErrors()) throw errors.build();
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
            appointments.insertRecord(occurrence);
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
        if (record.getCustomerId() == null) return;
        var customer = (CustomerRecord) store("customers").getRecordById(record.getCustomerId());
        if (customer == null || customer.getEmail() == null || customer.getEmail().isBlank()) return;

        var message = new SimpleMailMessage();
        message.setTo(customer.getEmail());
        message.setSubject("Appointment Update");
        message.setText("Your appointment on " + record.getStartTime() + " is " + record.getStatus() + ".");
        var settings = (SettingsRecord) store("settings").getRecordById(1);
        if (settings != null && settings.getDefaultEmailTemplateId() != null) {
            var template = (EmailTemplatesRecord) store("email-templates").getRecordById(settings.getDefaultEmailTemplateId());
            if (template != null) {
                if (template.getSubject() != null) message.setSubject(replacePlaceholders(template.getSubject(), record, customer));
                if (template.getBody() != null) message.setText(replacePlaceholders(template.getBody(), record, customer));
            }
        }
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
            var sender = emailSender.getIfAvailable();
            if (sender != null) {
                sender.send(message);
            } else {
                log.info("Mock appointment email: {}", message.getSubject());
            }
        } catch (RuntimeException failure) {
            log.error("Failed to send appointment email", failure);
        }
    }

    private String replacePlaceholders(String text, AppointmentRecord record, CustomerRecord customer) {
        return text.replace("{{startTime}}", String.valueOf(record.getStartTime()))
                .replace("{{status}}", String.valueOf(record.getStatus()))
                .replace("{{customerName}}", Objects.requireNonNullElse(customer.getName(), ""));
    }

    @SuppressWarnings("unchecked")
    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>)
                config.getObject().configuration().routes().get(route).dataStoreInstance();
    }
}
