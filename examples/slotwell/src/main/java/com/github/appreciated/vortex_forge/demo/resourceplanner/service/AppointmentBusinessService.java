package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import jakarta.mail.MessagingException;
import java.util.Locale;
import com.vaadin.flow.i18n.I18NProvider;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.demo.resourceplanner.ResourcePlannerConfig;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.*;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.DSL;
import org.jooq.impl.TableImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.*;

@Component
public class AppointmentBusinessService {
    private static final Logger log = LoggerFactory.getLogger(AppointmentBusinessService.class);
    private final ObjectProvider<VortexConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> config;
    private final ObjectProvider<ResourcePlannerConfig> planner;
    private final ObjectProvider<JavaMailSender> emailSender;
    private final ObjectProvider<I18NProvider> translations;
    private final VortexTransactions transactions;
    private final CurrentCompany company;
    private final DSLContext dsl;
    private final String publicUrl;
    private final String sender;

    public AppointmentBusinessService(
            ObjectProvider<VortexConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> config,
            ObjectProvider<ResourcePlannerConfig> planner, ObjectProvider<JavaMailSender> emailSender,
            ObjectProvider<I18NProvider> translations, VortexTransactions transactions,
            CurrentCompany company, DSLContext dsl, @Value("${slotwell.public-url}") String publicUrl,
            @Value("${slotwell.mail-sender}") String sender) {
        this.company = company;
        this.dsl = dsl;
        this.sender = sender;
        this.publicUrl = publicUrl;
        this.config = config;
        this.planner = planner;
        this.emailSender = emailSender;
        this.translations = translations;
        this.transactions = transactions;
    }

    private static final int DAYS_PER_QUERY = 14;
    private static final int DAYS_SEARCHED = 6 * DAYS_PER_QUERY;

    public record Slot(LocalDateTime start, LocalDateTime end, Integer room) {}

    public List<AppointmentTypeRecord> activeTypes(int companyId, String name, int offset, int limit) {
        return company.callFor(companyId, () -> store("types").getRecordsFromTableWhereColumnLikeAndFiltersEqual(APPOINTMENT_TYPE.NAME, name,
                        List.of(new StaticRouteFilter<>(APPOINTMENT_TYPE.IS_ACTIVE, true)), offset, limit)
                .stream().map(AppointmentTypeRecord.class::cast).toList());
    }

    /** What guests have to accept. */
    public Optional<String> terms(int companyId) {
        return company.callFor(companyId, this::settings).map(SettingsRecord::getUserAgreementText).filter(text -> !text.isBlank());
    }

    public Optional<AppointmentTypeRecord> activeType(int companyId, int typeId) {
        return company.callFor(companyId, () -> activeType(typeId));
    }

    private Optional<AppointmentTypeRecord> activeType(int typeId) {
        return Optional.ofNullable((AppointmentTypeRecord) store("types").getRecordById(typeId))
                .filter(type -> Boolean.TRUE.equals(type.getIsActive()));
    }

    public List<PersonRecord> specialists(int companyId, int typeId) {
        return company.callFor(companyId, () -> specialists(typeId));
    }

    private List<PersonRecord> specialists(int typeId) {
        var ids = planner.getObject().qualifications().dataStoreInstance().getRecordsFromTableWhereColumnEquals(
                        PERSON_APPOINTMENT_TYPE.APPOINTMENT_TYPE_ID, typeId, 0, Integer.MAX_VALUE).stream()
                .map(PersonAppointmentTypeRecord.class::cast).map(row -> row.getPersonId().toString()).distinct().toList();
        return ids.isEmpty() ? List.of() : store("persons").getRecordsFromTableWhereColumnIn(PERSON.ID, ids, 0, ids.size())
                .stream().map(PersonRecord.class::cast).filter(person -> Boolean.TRUE.equals(person.getIsActive())).toList();
    }

    public List<Slot> availableSlots(int companyId, int typeId, int personId, LocalDate date) {
        return company.callFor(companyId, () -> availableSlots(typeId, personId, date, null));
    }

    /** Other times for an appointment. Its own time doesn't block them. */
    public List<Slot> otherSlots(AppointmentRecord appointment, LocalDate date) {
        if (appointment.getPersonId() == null) return List.of();
        return company.callFor(appointment.getCompanyId(),
                        () -> availableSlots(appointment.getAppointmentTypeId(), appointment.getPersonId(), date, appointment.getId())).stream()
                .filter(slot -> !slot.start().equals(appointment.getStartTime())).toList();
    }

    /** The next days with free times from this day on, so that guests don't have to try one date after the other. */
    public SortedMap<LocalDate, List<Slot>> nextAvailableDays(int companyId, int typeId, int personId, LocalDate from, int limit) {
        return company.callFor(companyId, () -> nextAvailableDays(typeId, personId, from, limit, null));
    }

    /** The next days with other times for an appointment. */
    public SortedMap<LocalDate, List<Slot>> nextOtherDays(AppointmentRecord appointment, LocalDate from, int limit) {
        if (appointment.getPersonId() == null) return new TreeMap<>();
        return company.callFor(appointment.getCompanyId(),
                () -> nextAvailableDays(appointment.getAppointmentTypeId(), appointment.getPersonId(), from, limit, appointment));
    }

    private SortedMap<LocalDate, List<Slot>> nextAvailableDays(int typeId, int personId, LocalDate from, int limit, AppointmentRecord moved) {
        var days = new TreeMap<LocalDate, List<Slot>>();
        var offer = offer(typeId, personId).orElse(null);
        if (offer == null) return days;
        var end = from.plusDays(DAYS_SEARCHED);
        for (var first = from; first.isBefore(end) && days.size() < limit; first = first.plusDays(DAYS_PER_QUERY)) {
            days.putAll(freeSlots(offer, first, first.plusDays(DAYS_PER_QUERY - 1), moved == null ? null : moved.getId()));
            if (moved != null) {
                days.computeIfPresent(moved.getStartTime().toLocalDate(), (day, slots) -> {
                    var others = slots.stream().filter(slot -> !slot.start().equals(moved.getStartTime())).toList();
                    return others.isEmpty() ? null : others;
                });
            }
        }
        while (days.size() > limit) days.pollLastEntry();
        return days;
    }

    private List<Slot> availableSlots(int typeId, int personId, LocalDate date, Integer excludedId) {
        return offer(typeId, personId).map(offer -> freeSlots(offer, date, date, excludedId).get(date)).orElse(List.of());
    }

    /** @param rooms null if the service needs none */
    private record Offer(int minutes, PersonRecord person, List<RoomRecord> rooms, Opening opening) {}

    private Optional<Offer> offer(int typeId, int personId) {
        var type = activeType(typeId).orElse(null);
        var person = specialists(typeId).stream().filter(p -> p.getId() == personId).findFirst().orElse(null);
        if (type == null || person == null) return Optional.empty();
        Integer minutes = type.getDurationMinutes();
        if (minutes == null || minutes <= 0 || minutes > 1440) return Optional.empty();
        return Optional.of(new Offer(minutes, person, !Boolean.TRUE.equals(type.getRequiresRoom()) ? null
                : store("rooms").getRecordsFromTableWhereColumnEquals(ROOM.IS_ACTIVE, true, 0, Integer.MAX_VALUE)
                .stream().map(RoomRecord.class::cast).toList(), opening()));
    }

    /** Only contains days with free times. The number of queries doesn't depend on the number of days or rooms. */
    private Map<LocalDate, List<Slot>> freeSlots(Offer offer, LocalDate from, LocalDate to, Integer excludedId) {
        var person = offer.person();
        var absences = absences(person.getId(), from, to);
        var start = from.atStartOfDay();
        var end = to.plusDays(1).atStartOfDay();
        var busy = busy(APPOINTMENT.PERSON_ID.eq(person.getId()), start, end);
        var busyRooms = offer.rooms() == null ? Map.<Integer, List<AppointmentRecord>>of()
                : busy(APPOINTMENT.ROOM_ID.in(DSL.select(ROOM.ID).from(ROOM).where(ROOM.COMPANY_ID.eq(company.id()), ROOM.IS_ACTIVE.isTrue())), start, end)
                .stream().collect(Collectors.groupingBy(AppointmentRecord::getRoomId));
        var now = LocalDateTime.now();
        var result = new HashMap<LocalDate, List<Slot>>();
        for (var day = from; !day.isAfter(to); day = day.plusDays(1)) {
            var date = day;
            if (!offer.opening().days().contains(date.getDayOfWeek())) continue;
            if (absences.stream().anyMatch(absence -> !date.isBefore(absence.getFirstDay()) && !date.isAfter(absence.getLastDay()))) continue;
            var open = day.atTime(later(timeOrDefault(person.getWorkingHoursStart(), LocalTime.of(9, 0)), timeOrDefault(offer.opening().opensAt(), LocalTime.MIN)));
            var close = day.atTime(earlier(timeOrDefault(person.getWorkingHoursEnd(), LocalTime.of(17, 0)), timeOrDefault(offer.opening().closesAt(), LocalTime.MAX)));
            var free = new ArrayList<Slot>();
            for (var time = open; !time.plusMinutes(offer.minutes()).isAfter(close); time = time.plusMinutes(30)) {
                var slot = new Slot(time, time.plusMinutes(offer.minutes()), null);
                if (!time.isAfter(now) || overlaps(busy, excludedId, slot.start(), slot.end())) continue;
                if (offer.rooms() == null) {
                    free.add(slot);
                } else {
                    offer.rooms().stream()
                            .filter(room -> withinHours(slot.start(), slot.end(), room.getWorkingHoursStart(), room.getWorkingHoursEnd())
                                    && !overlaps(busyRooms.getOrDefault(room.getId(), List.of()), excludedId, slot.start(), slot.end()))
                            .findFirst().ifPresent(room -> free.add(new Slot(slot.start(), slot.end(), room.getId())));
                }
            }
            if (!free.isEmpty()) result.put(day, List.copyOf(free));
        }
        return result;
    }

    /**
     * The times at which the person or rooms are taken. The condition is the one of the constraints slotwell_person_overlap
     * and slotwell_room_overlap, whose indexes then answer it without reading earlier appointments.
     */
    private List<AppointmentRecord> busy(Condition resource, LocalDateTime from, LocalDateTime to) {
        return dsl.select(APPOINTMENT.ID, APPOINTMENT.ROOM_ID, APPOINTMENT.START_TIME, APPOINTMENT.END_TIME).from(APPOINTMENT)
                .where(resource, APPOINTMENT.COMPANY_ID.eq(company.id()), APPOINTMENT.STATUS.isDistinctFrom(DSL.inline("CANCELLED")),
                        DSL.condition("tsrange({0}, {1}) && tsrange({2}, {3})", APPOINTMENT.START_TIME, APPOINTMENT.END_TIME, DSL.val(from), DSL.val(to)))
                .fetchInto(APPOINTMENT);
    }

    public AppointmentRecord bookGuest(int companyId, int typeId, int personId, Slot slot, String name, String email) {
        return company.callFor(companyId, () -> transactions.execute(() -> {
            if (!availableSlots(typeId, personId, slot.start().toLocalDate(), null).contains(slot)) {
                throw HookValidationException.ofKey("booking.errors.taken");
            }
            var appointments = (AppointmentDataStore) (Object) store("appointments");
            var record = appointments.newInstance();
            record.setAppointmentTypeId(typeId);
            record.setPersonId(personId);
            record.setRoomId(slot.room());
            record.setStartTime(slot.start());
            record.setEndTime(slot.end());
            record.setCustomerName(name.strip());
            record.setCustomerEmail(email.strip());
            record.setStatus("CONFIRMED");
            record.setCreatedAt(LocalDateTime.now());
            appointments.insertAcceptedByCustomer(record);
            notifyStaff(record, text("mail.event.booked"), null);
            return record;
        }));
    }

    /** Nobody can accept or withdraw the terms on behalf of the customer. */
    public void keepAcceptedTerms(AppointmentRecord record) {
        var stored = (AppointmentRecord) store("appointments").getRecordById(record.getId());
        if (stored != null) record.setUserAgreementAccepted(stored.getUserAgreementAccepted());
    }

    /** Everybody with an email address becomes a customer, so that the list of customers shows their appointments. */
    public void linkCustomer(AppointmentRecord record) {
        if (record.getCustomerId() != null) {
            var stored = record.getId() == null ? null : (AppointmentRecord) store("appointments").getRecordById(record.getId());
            boolean changed = stored == null || !record.getCustomerId().equals(stored.getCustomerId());
            var customer = (CustomerRecord) store("customers").getRecordById(record.getCustomerId());
            if (customer != null && (changed || isBlank(record.getCustomerName()))) {
                record.setCustomerName(customer.getName());
                record.setCustomerEmail(customer.getEmail());
            }
            return;
        }
        if (isBlank(record.getCustomerEmail())) return;
        var customers = store("customers");
        String email = normalized(record.getCustomerEmail());
        var known = customers.getRecordsFromTableWhereColumnEquals(CUSTOMER.EMAIL, email, 0, 1);
        if (!known.isEmpty()) {
            record.setCustomerId(((CustomerRecord) known.getFirst()).getId());
            return;
        }
        var customer = (CustomerRecord) customers.newInstance();
        customer.setName(isBlank(record.getCustomerName()) ? email : record.getCustomerName());
        customer.setEmail(email);
        customer.setCreatedAt(LocalDateTime.now());
        customers.insertRecord(customer);
        record.setCustomerId(customer.getId());
    }

    /** Guests are recognized by their email address. */
    public void normalizeEmail(CustomerRecord customer) {
        if (customer.getEmail() != null) customer.setEmail(normalized(customer.getEmail()));
    }

    private static String normalized(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    public void addCancellationToken(AppointmentRecord record) {
        record.setCancellationToken(UUID.randomUUID().toString());
    }

    /** The appointment of a guest's personal link, unless it is over or already cancelled. */
    public Optional<AppointmentRecord> changeable(String token) {
        return companyOf(token).flatMap(id -> company.callFor(id, () -> changeableOfCompany(token)));
    }

    /** The token alone identifies the appointment, whoever opens the link. */
    private Optional<Integer> companyOf(String token) {
        return dsl.select(APPOINTMENT.COMPANY_ID).from(APPOINTMENT).where(APPOINTMENT.CANCELLATION_TOKEN.eq(token)).fetchOptional(APPOINTMENT.COMPANY_ID);
    }

    private Optional<AppointmentRecord> changeableOfCompany(String token) {
        return store("appointments").getRecordsFromTableWhereColumnEquals(APPOINTMENT.CANCELLATION_TOKEN, token, 0, 1).stream()
                .map(AppointmentRecord.class::cast)
                .filter(row -> !"CANCELLED".equals(row.getStatus()) && row.getStartTime().isAfter(LocalDateTime.now()))
                .findFirst();
    }

    public boolean cancel(String token) {
        return companyOf(token).map(id -> company.callFor(id, () -> transactions.execute(() -> {
            var appointment = changeableOfCompany(token);
            appointment.ifPresent(record -> {
                record.setStatus("CANCELLED");
                store("appointments").updateRecordById(record);
                notifyStaff(record, text("mail.event.cancelled"), null);
            });
            return appointment.isPresent();
        }))).orElse(false);
    }

    /** Moves the appointment with its specialist and service. Empty if the link can't be used anymore. */
    public Optional<AppointmentRecord> reschedule(String token, Slot slot) {
        return companyOf(token).flatMap(id -> company.callFor(id, () -> transactions.execute(() -> {
            var appointment = changeableOfCompany(token);
            appointment.ifPresent(record -> {
                if (!otherSlots(record, slot.start().toLocalDate()).contains(slot)) {
                    throw HookValidationException.ofKey("booking.errors.taken");
                }
                var previous = record.getStartTime();
                record.setStartTime(slot.start());
                record.setEndTime(slot.end());
                record.setRoomId(slot.room());
                store("appointments").updateRecordById(record);
                notifyStaff(record, text("mail.event.moved"), previous);
            });
            return appointment;
        })));
    }

    public void availabilityCheck(AppointmentRecord record) {
        if ("CANCELLED".equals(record.getStatus())) return;
        var start = record.getStartTime();
        var end = record.getEndTime();
        if (start == null || end == null) return;
        if (!end.isAfter(start)) {
            throw HookValidationException.forFieldKey(APPOINTMENT.END_TIME, "appointment.errors.end-before-start");
        }

        var errors = HookValidationException.builder();
        var opening = opening();
        if (!opening.coversDays(start, end) && !keepsItsTime(record)) {
            errors.fieldErrorKey(APPOINTMENT.START_TIME, "appointment.errors.closed-day");
        } else if (!withinHours(start, end, opening.opensAt(), opening.closesAt()) && !keepsItsTime(record)) {
            errors.fieldErrorKey(APPOINTMENT.START_TIME, "appointment.errors.closed-hours",
                    timeOrDefault(opening.opensAt(), LocalTime.MIN).toString(), timeOrDefault(opening.closesAt(), LocalTime.MAX.withSecond(0).withNano(0)).toString());
        }
        if (record.getRoomId() != null) {
            var room = (RoomRecord) store("rooms").getRecordById(record.getRoomId());
            if (room != null) {
                checkResource(record, APPOINTMENT.ROOM_ID, room.getId(), "room",
                        room.getWorkingHoursStart(), room.getWorkingHoursEnd(), errors);
            }
        }
        absence(record.getPersonId(), start.toLocalDate(), end.toLocalDate()).filter(absence -> !keepsItsTime(record))
                .ifPresent(absence -> errors.fieldErrorKey(absence.getPersonId() == null ? APPOINTMENT.START_TIME : APPOINTMENT.PERSON_ID,
                        "appointment.errors.absent", absence.getFirstDay().toString(), absence.getLastDay().toString(), absence.getReason()));
        if (record.getPersonId() != null) {
            var person = (PersonRecord) store("persons").getRecordById(record.getPersonId());
            if (person != null) {
                checkResource(record, APPOINTMENT.PERSON_ID, person.getId(), "person",
                        person.getWorkingHoursStart(), person.getWorkingHoursEnd(), errors);
            }
        }
        if (errors.hasErrors()) throw errors.build();
    }

    /** When the company takes appointments. Specialists and rooms can have shorter hours. Times are null without a limit. */
    private record Opening(Set<DayOfWeek> days, LocalTime opensAt, LocalTime closesAt) {
        boolean coversDays(LocalDateTime start, LocalDateTime end) {
            return start.toLocalDate().datesUntil(end.toLocalDate().plusDays(1)).limit(7).allMatch(day -> days.contains(day.getDayOfWeek()));
        }
    }

    @SuppressWarnings("unchecked")
    private Opening opening() {
        return settings().map(settings -> new Opening((Set<DayOfWeek>) settings.getOpeningDays(), settings.getOpensAt(), settings.getClosesAt()))
                .orElseGet(() -> new Opening(EnumSet.allOf(DayOfWeek.class), null, null));
    }

    public void checkOpeningHours(SettingsRecord settings) {
        if (settings.getOpensAt() != null && settings.getClosesAt() != null && !settings.getClosesAt().isAfter(settings.getOpensAt())) {
            throw HookValidationException.forFieldKey(SETTINGS.CLOSES_AT, "route.settings.errors.closes-before-opening");
        }
    }

    private static LocalTime later(LocalTime a, LocalTime b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalTime earlier(LocalTime a, LocalTime b) {
        return a.isBefore(b) ? a : b;
    }

    /** The first absence of the person or holiday within these days. */
    private Optional<AbsenceRecord> absence(Integer personId, LocalDate from, LocalDate to) {
        return absences(personId, from, to).stream().findFirst();
    }

    private List<AbsenceRecord> absences(Integer personId, LocalDate from, LocalDate to) {
        return store("absences").getRecordsFromTableWhereFiltersEqual(
                        List.of(new PeriodRouteFilter<>(ABSENCE.FIRST_DAY, ABSENCE.LAST_DAY, from.atStartOfDay(), to.atStartOfDay())), 0, Integer.MAX_VALUE)
                .stream().map(AbsenceRecord.class::cast)
                .filter(absence -> absence.getPersonId() == null || absence.getPersonId().equals(personId)).toList();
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
            throw HookValidationException.forFieldKey(ABSENCE.LAST_DAY, "route.absences.errors.last-before-first");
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
                               int id, String kind, LocalTime open, LocalTime close, HookValidationException.Builder errors) {
        if (!withinHours(record.getStartTime(), record.getEndTime(), open, close)) {
            errors.fieldErrorKey(field, "appointment.errors." + kind + "-closed",
                    open != null ? open.toString() : "", close != null ? close.toString() : "");
        } else if (overlaps(busy(field.eq(id), record.getStartTime(), record.getEndTime()), record.getId(), record.getStartTime(), record.getEndTime())) {
            errors.fieldErrorKey(field, "appointment.errors." + kind + "-taken");
        }
    }

    private List<AppointmentRecord> appointmentsWithin(LocalDateTime from, LocalDateTime to) {
        return store("appointments").getRecordsFromTableWhereFiltersEqual(
                        List.of(new PeriodRouteFilter<>(APPOINTMENT.START_TIME, APPOINTMENT.END_TIME, from, to)), 0, Integer.MAX_VALUE)
                .stream().map(AppointmentRecord.class::cast).filter(row -> !"CANCELLED".equals(row.getStatus())).toList();
    }

    private static boolean overlaps(List<AppointmentRecord> appointments, Integer excludedId, LocalDateTime start, LocalDateTime end) {
        return appointments.stream().anyMatch(row -> !Objects.equals(row.getId(), excludedId)
                && row.getStartTime().isBefore(end) && row.getEndTime().isAfter(start));
    }

    private static boolean withinHours(LocalDateTime start, LocalDateTime end, LocalTime open, LocalTime close) {
        if (open == null && close == null) return true;
        return start.toLocalDate().equals(end.toLocalDate())
                && !start.toLocalTime().isBefore(timeOrDefault(open, LocalTime.MIN))
                && !end.toLocalTime().isAfter(timeOrDefault(close, LocalTime.MAX));
    }

    private static LocalTime timeOrDefault(LocalTime value, LocalTime fallback) {
        return value != null ? value : fallback;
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
            throw HookValidationException.forFieldKey(APPOINTMENT.RECURRENCE_INTERVAL, "appointment.errors.recurrence");
        }

        var appointments = store("appointments");
        var opening = opening();
        record.setRecurrenceGroupId(record.getId());
        appointments.updateRecordById(record);
        while (start.isBefore(endDate)) {
            var occurrence = (AppointmentRecord) appointments.newInstance();
            occurrence.from(record);
            occurrence.setId(null);
            occurrence.setStartTime(start);
            occurrence.setEndTime(end);
            occurrence.setRecurrenceFrequency("NONE");
            if (opening.coversDays(start, end) && absence(record.getPersonId(), start.toLocalDate(), end.toLocalDate()).isEmpty()) {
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

        var template = template("CANCELLED".equals(record.getStatus())
                ? SettingsRecord::getCancellationEmailTemplateId : SettingsRecord::getDefaultEmailTemplateId);
        var mail = new Mail(recipient, text("mail.update.subject"),
                "<p>" + escape(text("mail.update.text", record.getStartTime().toString(), record.getStatus())) + "</p>");
        var filled = template == null ? mail : fill(mail, template, placeholders(record, customer));
        transactions.afterCommit(() -> send(filled));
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
        values.put("previous_time", previousTime == null ? null : text("mail.time", previousTime.toLocalDate().toString(), previousTime.toLocalTime().toString()));
        var mail = fill(new Mail(person.getEmail(), "", ""), template, values);
        transactions.afterCommit(() -> send(mail));
    }

    /** Others read the emails, so they don't use the language of the current user. */
    private String text(String key, Object... parameters) {
        return translations.getObject().getTranslation(key, Locale.ENGLISH, parameters);
    }

    private record Mail(String recipient, String subject, String html) {}

    /** The subject is plain text and the body HTML, so that values of guests must not add markup to it. */
    private static Mail fill(Mail mail, EmailTemplatesRecord template, Map<String, Object> values) {
        var htmlValues = new HashMap<String, Object>();
        values.forEach((name, value) -> htmlValues.put(name, value == null ? null : escape(value.toString())));
        htmlValues.computeIfPresent("manage_url", (name, url) -> "<a href=\"" + url + "\">" + url + "</a>");
        return new Mail(mail.recipient(),
                template.getSubject() == null ? mail.subject() : replacePlaceholders(template.getSubject(), values),
                template.getBody() == null ? mail.html() : replacePlaceholders(template.getBody(), htmlValues));
    }

    private static String escape(String text) {
        return HtmlUtils.htmlEscape(text, "UTF-8");
    }

    private void send(Mail mail) {
        try {
            var mailServer = emailSender.getIfAvailable();
            if (mailServer != null) {
                var message = mailServer.createMimeMessage();
                var content = new MimeMessageHelper(message, "UTF-8");
                content.setFrom(sender);
                content.setTo(mail.recipient());
                content.setSubject(mail.subject());
                content.setText(mail.html(), true);
                mailServer.send(message);
            } else {
                log.info("Mock appointment email: {}", mail.subject());
            }
        } catch (MessagingException | RuntimeException failure) {
            log.error("Failed to send appointment email", failure);
        }
    }

    /** Each company has one record. */
    private Optional<SettingsRecord> settings() {
        return store("settings").getRecordsFromTable(0, 1).stream().map(SettingsRecord.class::cast).findFirst();
    }

    private EmailTemplatesRecord template(Function<SettingsRecord, Integer> setting) {
        Integer id = settings().map(setting).orElse(null);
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
        values.put("manage_url", publicUrl + "/" + company.current().getSlug() + "/my-appointment?token=" + record.getCancellationToken());
        return values;
    }

    private static String replacePlaceholders(String text, Map<String, Object> values) {
        for (var value : values.entrySet()) {
            text = text.replace("{{" + value.getKey() + "}}", Objects.toString(value.getValue(), "–"));
        }
        return text;
    }

    @SuppressWarnings("unchecked")
    private VortexDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexDataStore<TableField<?, ?>, TableRecord<?>>)
                config.getObject().configuration().routes().get(route).dataStoreInstance();
    }
}
