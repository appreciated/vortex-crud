package com.github.appreciated.vortex_crud.demo.resourceplanner;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentDataStore;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class AppointmentBusinessServiceTest {

    @Autowired
    private AppointmentBusinessService businessService;

    @Autowired
    private DSLContext dsl;

    @Autowired
    private VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configuration;

    @Test
    void onlyTheCustomerCanAcceptTheTerms() {
        var store = (AppointmentDataStore) (Object) configuration.get().routes().get("appointments").dataStoreInstance();
        var byStaff = dsl.newRecord(APPOINTMENT);
        byStaff.setStartTime(LocalDateTime.of(2031, 5, 10, 10, 0));
        byStaff.setEndTime(LocalDateTime.of(2031, 5, 10, 11, 0));
        byStaff.setAppointmentTypeId(1);
        byStaff.setCustomerName("Robin Hill");
        byStaff.setStatus("SCHEDULED");
        byStaff.setUserAgreementAccepted(true);
        store.insertRecord(byStaff);
        assertFalse(accepted(byStaff));

        byStaff.setUserAgreementAccepted(true);
        store.updateRecord(byStaff);
        assertFalse(accepted(byStaff));

        var person = businessService.specialists(1).getFirst();
        var slot = businessService.availableSlots(1, person.getId(), LocalDate.now().plusDays(40)).getFirst();
        var byCustomer = businessService.bookGuest(1, person.getId(), slot, "Robin Hill", "robin@example.org");
        assertTrue(accepted(byCustomer));
        byCustomer.setUserAgreementAccepted(false);
        store.updateRecord(byCustomer);
        assertTrue(accepted(byCustomer));
    }

    private boolean accepted(AppointmentRecord record) {
        return dsl.select(APPOINTMENT.USER_AGREEMENT_ACCEPTED).from(APPOINTMENT)
                .where(APPOINTMENT.ID.eq(record.getId())).fetchSingle().value1();
    }

    @Test
    void rejectsEndTimeBeforeStartTime() {
        AppointmentRecord record = dsl.newRecord(APPOINTMENT);
        record.setStartTime(LocalDateTime.of(2026, 5, 10, 14, 0));
        record.setEndTime(LocalDateTime.of(2026, 5, 10, 13, 0));

        HookValidationException ex = assertThrows(
                HookValidationException.class,
                () -> businessService.availabilityCheck(record)
        );
        assertTrue(ex.getFieldErrors().containsKey(APPOINTMENT.END_TIME));
    }

    @Test
    void rejectsAppointmentOutsideWorkingHours() {
        var room = dsl.newRecord(ROOM);
        room.setName("Test Room WH");
        room.setWorkingHoursStart(LocalTime.of(9, 0));
        room.setWorkingHoursEnd(LocalTime.of(17, 0));
        room.setIsActive(true);
        room.store();

        AppointmentRecord record = dsl.newRecord(APPOINTMENT);
        record.setRoomId(room.getId());
        record.setStartTime(LocalDateTime.of(2026, 5, 10, 7, 0));
        record.setEndTime(LocalDateTime.of(2026, 5, 10, 8, 0));

        HookValidationException ex = assertThrows(
                HookValidationException.class,
                () -> businessService.availabilityCheck(record)
        );
        assertTrue(ex.getFieldErrors().containsKey(APPOINTMENT.ROOM_ID));
        assertEquals("appointment.errors.room-closed 09:00 - 17:00", ex.translated((key, hours) -> key + " " + hours[0] + " - " + hours[1])
                .getFieldErrors().get(APPOINTMENT.ROOM_ID));
    }

    @Test
    void rejectsDoubleBookedRoom() {
        var room = dsl.newRecord(ROOM);
        room.setName("Test Room Conflict");
        room.setWorkingHoursStart(LocalTime.of(8, 0));
        room.setWorkingHoursEnd(LocalTime.of(18, 0));
        room.setIsActive(true);
        room.store();

        var type = dsl.newRecord(APPOINTMENT_TYPE);
        type.setName("Consultation");
        type.setDurationMinutes(60);
        type.setIsActive(true);
        type.store();

        AppointmentRecord existing = dsl.newRecord(APPOINTMENT);
        existing.setAppointmentTypeId(type.getId());
        existing.setRoomId(room.getId());
        existing.setStartTime(LocalDateTime.of(2026, 5, 11, 10, 0));
        existing.setEndTime(LocalDateTime.of(2026, 5, 11, 11, 0));
        existing.setStatus("CONFIRMED");
        existing.store();

        AppointmentRecord overlapping = dsl.newRecord(APPOINTMENT);
        overlapping.setRoomId(room.getId());
        overlapping.setStartTime(LocalDateTime.of(2026, 5, 11, 10, 30));
        overlapping.setEndTime(LocalDateTime.of(2026, 5, 11, 11, 30));
        overlapping.setStatus("CONFIRMED");

        HookValidationException ex = assertThrows(
                HookValidationException.class,
                () -> businessService.availabilityCheck(overlapping)
        );
        assertTrue(ex.getFieldErrors().containsKey(APPOINTMENT.ROOM_ID));

        overlapping.setAppointmentTypeId(type.getId());
        var databaseRejection = assertThrows(org.springframework.dao.DataIntegrityViolationException.class, overlapping::store);
        assertTrue(databaseRejection.getMessage().contains("slotwell_room_overlap"));
    }
}
