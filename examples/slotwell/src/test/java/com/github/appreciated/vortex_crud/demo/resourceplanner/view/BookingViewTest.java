package com.github.appreciated.vortex_crud.demo.resourceplanner.view;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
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
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.APPOINTMENT;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class BookingViewTest {
    @Autowired VortexCrudConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config;
    @Autowired AppointmentBusinessService bookings;
    @Autowired ReflectionService<TableField<?, ?>> fields;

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
        var person = bookings.specialists(1).getFirst();
        var slot = bookings.availableSlots(1, person.getId(), date).getFirst();
        String token = bookings.bookGuest(1, person.getId(), slot, "Guest", "guest-cancel@example.org").getCancellationToken();
        assertFalse(bookings.availableSlots(1, person.getId(), date).contains(slot));

        assertFalse(bookings.cancel("another-token"));
        assertTrue(bookings.cancel(token));
        assertTrue(bookings.availableSlots(1, person.getId(), date).contains(slot));
        assertFalse(bookings.cancel(token));
    }

    @Test
    void movingAnAppointmentFreesItsOldTimeAndRespectsOthers() {
        var date = LocalDate.now().plusDays(31);
        var person = bookings.specialists(1).getFirst();
        var slots = bookings.availableSlots(1, person.getId(), date);
        var first = slots.getFirst();
        String token = bookings.bookGuest(1, person.getId(), first, "Guest", "guest-move@example.org").getCancellationToken();
        bookings.bookGuest(1, person.getId(), slots.getLast(), "Other guest", "guest-other@example.org");
        assertThrows(HookValidationException.class, () -> bookings.reschedule(token, slots.getLast()));

        // Overlaps the own appointment, which doesn't block it
        var overlapping = bookings.otherSlots(bookings.changeable(token).orElseThrow(), date).getFirst();
        assertTrue(overlapping.start().isBefore(first.end()));
        assertEquals(overlapping.start(), bookings.reschedule(token, overlapping).orElseThrow().getStartTime());
        assertEquals(overlapping.end(), bookings.changeable(token).orElseThrow().getEndTime());
        assertTrue(bookings.reschedule("another-token", first).isEmpty());
    }

    @Test
    void unknownServiceDoesNotOfferSlots() {
        assertFalse(children(visitor("9999")).anyMatch(Button.class::isInstance));
    }

    @Test
    @SuppressWarnings("unchecked")
    void guestAndStaffShareTheSameReservationRule() throws Exception {
        var date = LocalDate.now().plusDays(10);
        var person = bookings.specialists(1).getFirst();
        var slot = bookings.availableSlots(1, person.getId(), date).getFirst();
        var appointments = (com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>)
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
                    () -> bookings.bookGuest(1, person.getId(), slot, "Guest", "guest-race@example.org")));
            var staffResult = executor.submit(() -> tryBook(start, () -> appointments.insertRecord(staff)));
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
        var person = bookings.specialists(1).getFirst();
        var appointments = (com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>)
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
        var view = new BookingView(config, bookings);
        var event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location("booking", QueryParameters.simple(Map.of("service", service))));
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
