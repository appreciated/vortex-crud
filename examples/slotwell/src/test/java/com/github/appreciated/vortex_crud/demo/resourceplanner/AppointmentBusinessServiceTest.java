package com.github.appreciated.vortex_crud.demo.resourceplanner;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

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
