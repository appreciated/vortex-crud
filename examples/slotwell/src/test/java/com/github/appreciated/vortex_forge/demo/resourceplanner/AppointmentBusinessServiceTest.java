package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.CustomerRecord;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.demo.resourceplanner.service.AppointmentBusinessService;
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

import static com.github.appreciated.vortex_forge.demo.resourceplanner.Staff.HARBOR;
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class AppointmentBusinessServiceTest {

    @Autowired
    private AppointmentBusinessService businessService;

    @Autowired
    private DSLContext dsl;

    @Autowired
    private VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configuration;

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
    void onlyTheCustomerCanAcceptTheTerms() {
        var customers = configuration.get().routes().get("customers").dataStoreInstance();
        var byStaff = dsl.newRecord(CUSTOMER);
        byStaff.setName("Robin Hill");
        byStaff.setEmail("robin@example.org");
        byStaff.setTermsAcceptedAt(LocalDateTime.now());
        ((VortexDataStore<?, Object>) customers).insertRecord(byStaff);
        assertNull(acceptedAt(byStaff.getId()));

        var person = businessService.specialists(HARBOR, 1).getFirst();
        var slot = businessService.availableSlots(HARBOR, 1, person.getId(), LocalDate.now().plusDays(40)).getFirst();
        var booked = businessService.bookGuest(HARBOR, 1, person.getId(), slot, "Robin Hill", "robin@example.org");
        assertEquals(byStaff.getId(), booked.getCustomerId());
        var acceptedAt = acceptedAt(byStaff.getId());
        assertNotNull(acceptedAt);

        var customer = (CustomerRecord) customers.getRecordById(byStaff.getId());
        customer.setTermsAcceptedAt(null);
        ((VortexDataStore<?, Object>) customers).updateRecordById(customer);
        assertEquals(acceptedAt, acceptedAt(byStaff.getId()));
    }

    private LocalDateTime acceptedAt(Integer customer) {
        return dsl.fetchValue(CUSTOMER.TERMS_ACCEPTED_AT, CUSTOMER.ID.eq(customer));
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
        room.setCompanyId(HARBOR);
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
        room.setCompanyId(HARBOR);
        room.store();

        var type = dsl.newRecord(APPOINTMENT_TYPE);
        type.setName("Consultation");
        type.setDurationMinutes(60);
        type.setIsActive(true);
        type.setCompanyId(HARBOR);
        type.store();

        AppointmentRecord existing = dsl.newRecord(APPOINTMENT);
        existing.setCompanyId(HARBOR);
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

        overlapping.setCompanyId(HARBOR);
        overlapping.setAppointmentTypeId(type.getId());
        var databaseRejection = assertThrows(org.springframework.dao.DataIntegrityViolationException.class, overlapping::store);
        assertTrue(databaseRejection.getMessage().contains("slotwell_room_overlap"));
    }
}
