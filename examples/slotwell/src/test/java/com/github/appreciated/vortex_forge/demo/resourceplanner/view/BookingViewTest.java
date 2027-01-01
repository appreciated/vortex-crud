package com.github.appreciated.vortex_forge.demo.resourceplanner.view;

import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.core.context.SecurityContextHolder;
import org.jooq.DSLContext;
import com.github.appreciated.vortex_forge.demo.resourceplanner.Staff;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.CurrentCompany;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.Staff.HARBOR;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.Staff.LINDENHOF;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.ABSENCE;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.SETTINGS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class BookingViewTest {
    @Autowired VortexConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config;
    @Autowired AppointmentBusinessService bookings;
    @Autowired CurrentCompany companies;
    @Autowired DSLContext dsl;
    @Autowired ReflectionService<TableField<?, ?>> fields;

    @BeforeEach
    void startAsStaff() {
        Staff.clearCalendars(dsl);
        Staff.signInAtHarbor();
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void sameSlotCanOnlyBeBookedOnce() {
        var first = visitor("1");
        var second = visitor("1");
        for (var view : new BookingView[]{first, second}) {
            button(view, "09:00").click();
            find(view, TextField.class).setValue("Demo Guest");
            find(view, EmailField.class).setValue("guest@example.org");
            find(view, Checkbox.class).setValue(true);
            button(view, "!{booking.confirm}!").click();
        }
        var appointments = config.configuration().routes().get("appointments").dataStoreInstance();
        var rows = appointments.getRecordsFromTable(0, Integer.MAX_VALUE).stream()
                .filter(row -> "guest@example.org".equals(fields.getString(row, APPOINTMENT.CUSTOMER_EMAIL))).toList();
        assertEquals(1, rows.size());
        var row = rows.getFirst();
        assertEquals(LocalDate.now().plusDays(1).atTime(10, 0), fields.getValue(row, APPOINTMENT.END_TIME));
        assertNotNull(fields.getValue(row, APPOINTMENT.ROOM_ID));
        assertTrue(children(second).anyMatch(c -> c instanceof Span s && s.getText().contains("booking.errors.taken")));
    }

    @Test
    void guestsCancelWithTheirLinkAndFreeTheSlot() {
        var date = LocalDate.now().plusDays(30);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        var slot = bookings.availableSlots(HARBOR, 1, person.getId(), date).getFirst();
        String token = bookings.bookGuest(HARBOR, 1, person.getId(), slot, "Guest", "guest-cancel@example.org").getCancellationToken();
        assertFalse(bookings.availableSlots(HARBOR, 1, person.getId(), date).contains(slot));

        assertFalse(bookings.cancel("another-token"));
        assertTrue(bookings.cancel(token));
        assertTrue(bookings.availableSlots(HARBOR, 1, person.getId(), date).contains(slot));
        assertFalse(bookings.cancel(token));
    }

    @Test
    void movingAnAppointmentFreesItsOldTimeAndRespectsOthers() {
        var date = LocalDate.now().plusDays(31);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        var slots = bookings.availableSlots(HARBOR, 1, person.getId(), date);
        var first = slots.getFirst();
        String token = bookings.bookGuest(HARBOR, 1, person.getId(), first, "Guest", "guest-move@example.org").getCancellationToken();
        bookings.bookGuest(HARBOR, 1, person.getId(), slots.getLast(), "Other guest", "guest-other@example.org");
        assertThrows(HookValidationException.class, () -> bookings.reschedule(token, slots.getLast()));

        // Overlaps the own appointment, which doesn't block it
        var overlapping = bookings.otherSlots(bookings.changeable(token).orElseThrow(), date).getFirst();
        assertTrue(overlapping.start().isBefore(first.end()));
        assertEquals(overlapping.start(), bookings.reschedule(token, overlapping).orElseThrow().getStartTime());
        assertEquals(overlapping.end(), bookings.changeable(token).orElseThrow().getEndTime());
        assertTrue(bookings.reschedule("another-token", first).isEmpty());
    }

    @Test
    void onlyDaysWithFreeTimesAreShown() {
        var holiday = LocalDate.now().plusDays(1);
        var full = holiday.plusDays(1);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        dsl.insertInto(ABSENCE).set(ABSENCE.COMPANY_ID, HARBOR).set(ABSENCE.FIRST_DAY, holiday).set(ABSENCE.LAST_DAY, holiday).set(ABSENCE.REASON, "Holiday").execute();
        dsl.insertInto(APPOINTMENT).set(APPOINTMENT.COMPANY_ID, HARBOR).set(APPOINTMENT.APPOINTMENT_TYPE_ID, 1).set(APPOINTMENT.PERSON_ID, person.getId())
                .set(APPOINTMENT.STATUS, "CONFIRMED").set(APPOINTMENT.START_TIME, full.atTime(0, 0)).set(APPOINTMENT.END_TIME, full.atTime(23, 0)).execute();

        var days = bookings.nextAvailableDays(HARBOR, 1, person.getId(), holiday, 3);
        assertEquals(java.util.List.of(full.plusDays(1), full.plusDays(2), full.plusDays(3)), java.util.List.copyOf(days.keySet()));
        days.forEach((day, slots) -> assertEquals(bookings.availableSlots(HARBOR, 1, person.getId(), day), slots));

        // The absence of everybody is longer than one query covers
        dsl.update(ABSENCE).set(ABSENCE.LAST_DAY, holiday.plusDays(40)).execute();
        assertEquals(holiday.plusDays(41), bookings.nextAvailableDays(HARBOR, 1, person.getId(), holiday, 1).firstKey());
    }

    @Test
    @SuppressWarnings("unchecked")
    void closedDaysOfTheCompanyAreNotOffered() {
        var tomorrow = LocalDate.now().plusDays(1);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        dsl.update(SETTINGS).set(SETTINGS.OPENING_DAYS, java.util.EnumSet.of(tomorrow.getDayOfWeek())).where(SETTINGS.COMPANY_ID.eq(HARBOR)).execute();
        assertEquals(java.util.List.of(tomorrow, tomorrow.plusWeeks(1), tomorrow.plusWeeks(2)),
                java.util.List.copyOf(bookings.nextAvailableDays(HARBOR, 1, person.getId(), tomorrow, 3).keySet()));

        // Other companies decide on their own days
        var service = bookings.activeTypes(LINDENHOF, "", 0, 1).getFirst().getId();
        var colleague = bookings.specialists(LINDENHOF, service).getFirst().getId();
        assertEquals(tomorrow.plusDays(1), bookings.nextAvailableDays(LINDENHOF, service, colleague, tomorrow.plusDays(1), 1).firstKey());

        var appointments = (com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore<TableField<?, ?>, TableRecord<?>>)
                config.configuration().routes().get("appointments").dataStoreInstance();
        var series = new AppointmentRecord();
        series.setAppointmentTypeId(1);
        series.setPersonId(person.getId());
        series.setStatus("CONFIRMED");
        series.setStartTime(tomorrow.plusDays(1).atTime(10, 0));
        series.setEndTime(tomorrow.plusDays(1).atTime(11, 0));
        assertThrows(HookValidationException.class, () -> appointments.insertRecord(series));

        series.setStartTime(tomorrow.atTime(10, 0));
        series.setEndTime(tomorrow.atTime(11, 0));
        series.setRecurrenceFrequency("DAILY");
        series.setRecurrenceInterval(1);
        series.setRecurrenceEndDate(tomorrow.plusDays(8).atStartOfDay());
        appointments.insertRecord(series);
        assertEquals(2, appointments.getRecordsFromTableWhereColumnEquals(APPOINTMENT.RECURRENCE_GROUP_ID, series.getId(), 0, 100).size());

        // Booked before the day was closed, so it can still be completed
        dsl.update(SETTINGS).set(SETTINGS.OPENING_DAYS, java.util.EnumSet.noneOf(java.time.DayOfWeek.class)).where(SETTINGS.COMPANY_ID.eq(HARBOR)).execute();
        series.setStatus("COMPLETED");
        assertDoesNotThrow(() -> appointments.updateRecordById(series));
        assertTrue(bookings.nextAvailableDays(HARBOR, 1, person.getId(), tomorrow, 1).isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void timesHaveToFitTheOpeningAndTheSpecialist() {
        var date = LocalDate.now().plusDays(12);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        var allSlots = bookings.availableSlots(HARBOR, 1, person.getId(), date);
        dsl.update(SETTINGS).set(SETTINGS.OPENS_AT, LocalTime.of(11, 0)).set(SETTINGS.CLOSES_AT, LocalTime.of(22, 0))
                .where(SETTINGS.COMPANY_ID.eq(HARBOR)).execute();

        // Opens after the specialist starts, and closes after they have finished
        var slots = bookings.availableSlots(HARBOR, 1, person.getId(), date);
        assertEquals(LocalTime.of(11, 0), slots.getFirst().start().toLocalTime());
        assertEquals(allSlots.getLast(), slots.getLast());

        var routes = config.configuration().routes();
        var appointments = (com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore<TableField<?, ?>, TableRecord<?>>)
                routes.get("appointments").dataStoreInstance();
        var early = new AppointmentRecord();
        early.setAppointmentTypeId(1);
        early.setPersonId(person.getId());
        early.setStatus("CONFIRMED");
        early.setStartTime(date.atTime(10, 0));
        early.setEndTime(date.atTime(11, 0));
        assertThrows(HookValidationException.class, () -> appointments.insertRecord(early));

        var settingsStore = (com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore<TableField<?, ?>, TableRecord<?>>)
                routes.get("settings").dataStoreInstance();
        var settings = (com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.SettingsRecord) settingsStore.getRecordsFromTable(0, 1).getFirst();
        settings.setClosesAt(LocalTime.of(10, 0));
        assertThrows(HookValidationException.class, () -> settingsStore.updateRecordById(settings));
    }

    @Test
    void unknownServiceDoesNotOfferSlots() {
        assertFalse(children(visitor("9999")).anyMatch(Button.class::isInstance));
    }

    @Test
    @SuppressWarnings("unchecked")
    void guestAndStaffShareTheSameReservationRule() throws Exception {
        var date = LocalDate.now().plusDays(10);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        var slot = bookings.availableSlots(HARBOR, 1, person.getId(), date).getFirst();
        var appointments = (com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore<TableField<?, ?>, TableRecord<?>>)
                config.configuration().routes().get("appointments").dataStoreInstance();
        var staff = (AppointmentRecord) appointments.newInstance();
        staff.setPersonId(person.getId());
        staff.setAppointmentTypeId(1);
        staff.setRoomId(slot.room());
        staff.setStartTime(slot.start());
        staff.setEndTime(slot.end());
        staff.setStatus("CONFIRMED");

        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var guestResult = executor.submit(() -> tryBook(start,
                    () -> bookings.bookGuest(HARBOR, 1, person.getId(), slot, "Guest", "guest-race@example.org")));
            var staffResult = executor.submit(() -> tryBook(start, () -> companies.callFor(HARBOR, () -> appointments.insertRecord(staff))));
            start.countDown();
            assertTrue(guestResult.get(10, TimeUnit.SECONDS) ^ staffResult.get(10, TimeUnit.SECONDS));
        }
        assertEquals(1, appointments.getRecordsFromTableWhereColumnEquals(APPOINTMENT.PERSON_ID, person.getId(), 0, 1000)
                .stream().map(AppointmentRecord.class::cast).filter(row -> slot.start().equals(row.getStartTime())).count());
    }

    @Test
    @SuppressWarnings("unchecked")
    void aLateConflictRollsBackTheEntireSeries() {
        var date = LocalDate.now().plusDays(20);
        var person = bookings.specialists(HARBOR, 1).getFirst();
        var appointments = (com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore<TableField<?, ?>, TableRecord<?>>)
                config.configuration().routes().get("appointments").dataStoreInstance();
        var blocked = (AppointmentRecord) appointments.newInstance();
        blocked.setAppointmentTypeId(1);
        blocked.setPersonId(person.getId());
        blocked.setStartTime(date.plusDays(2).atTime(10, 0));
        blocked.setEndTime(blocked.getStartTime().plusHours(1));
        blocked.setStatus("CONFIRMED");
        appointments.insertRecord(blocked);

        var series = (AppointmentRecord) appointments.newInstance();
        series.from(blocked);
        series.setId(null);
        series.setStartTime(date.atTime(10, 0));
        series.setEndTime(series.getStartTime().plusHours(1));
        series.setRecurrenceFrequency("DAILY");
        series.setRecurrenceInterval(1);
        series.setRecurrenceEndDate(date.plusDays(3).atStartOfDay());
        assertThrows(HookValidationException.class, () -> appointments.insertRecord(series));
        assertNull(series.getId());
        var saved = appointments.getRecordsFromTableWhereColumnEquals(APPOINTMENT.PERSON_ID, person.getId(), 0, 1000)
                .stream().map(AppointmentRecord.class::cast).map(AppointmentRecord::getStartTime)
                .filter(start -> !start.isBefore(date.atStartOfDay()) && start.isBefore(date.plusDays(3).atStartOfDay()))
                .toList();
        assertEquals(java.util.List.of(blocked.getStartTime()), saved);
        blocked.setStatus("CANCELLED");
        appointments.updateRecordById(blocked);
        assertNotNull(appointments.insertRecord(series));
        assertEquals(3, appointments.getRecordsFromTableWhereColumnEquals(APPOINTMENT.RECURRENCE_GROUP_ID, series.getId(), 0, 1000).size());
    }

    private static boolean tryBook(CountDownLatch start, Runnable operation) throws InterruptedException {
        assertTrue(start.await(5, TimeUnit.SECONDS));
        try {
            operation.run();
            return true;
        } catch (HookValidationException rejected) {
            return false;
        }
    }

    private BookingView visitor(String service) {
        var view = new BookingView(bookings, companies);
        var event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location("harbor/booking", QueryParameters.simple(Map.of("service", service))));
        when(event.getRouteParameters()).thenReturn(new RouteParameters("company", "harbor"));
        view.beforeEnter(event);
        return view;
    }

    private static Button button(Component view, String text) {
        return children(view).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }

    private static <T> T find(Component view, Class<T> type) {
        return children(view).filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    private static Stream<Component> children(Component view) {
        return Stream.concat(Stream.of(view), view.getChildren().flatMap(BookingViewTest::children));
    }
}
