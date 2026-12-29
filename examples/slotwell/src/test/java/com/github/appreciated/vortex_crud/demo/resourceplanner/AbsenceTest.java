package com.github.appreciated.vortex_crud.demo.resourceplanner;

import com.github.appreciated.vortex_crud.core.config.model.NotificationParameters;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AbsenceRecord;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_crud.demo.resourceplanner.service.AppointmentBusinessService;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDate;
import java.util.List;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class AbsenceTest {
    private static final int SARAH = 1;
    private static final int MICHAEL = 2;
    private final LocalDate day = LocalDate.now().plusDays(40);

    @Autowired VortexCrudConfigService<?, ?, ?> config;
    @Autowired AppointmentBusinessService bookings;
    @Autowired DSLContext dsl;

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        dsl.deleteFrom(ABSENCE).execute();
        dsl.deleteFrom(APPOINTMENT).where(APPOINTMENT.START_TIME.ge(day.atStartOfDay())).execute();
    }

    @Test
    void absencesBlockOnePersonAndHolidaysBlockEveryone() {
        absent(SARAH, day, day.plusDays(1));
        assertTrue(bookings.availableSlots(1, SARAH, day).isEmpty());
        assertTrue(bookings.availableSlots(1, SARAH, day.plusDays(1)).isEmpty());
        assertFalse(bookings.availableSlots(1, SARAH, day.plusDays(2)).isEmpty());
        assertFalse(bookings.availableSlots(1, MICHAEL, day).isEmpty());
        assertThrows(HookValidationException.class, () -> store("appointments").insertRecord(appointment(SARAH, day)));

        absent(null, day.plusDays(2), day.plusDays(2));
        assertTrue(bookings.availableSlots(1, MICHAEL, day.plusDays(2)).isEmpty());
        assertThrows(HookValidationException.class, () -> store("appointments").insertRecord(appointment(MICHAEL, day.plusDays(2))));
        assertThrows(HookValidationException.class, () -> absent(SARAH, day, day.minusDays(1)));
    }

    @Test
    void existingAppointmentsAreReportedAndCanBeCompletedOrCancelled() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("max@mustermann.de", null, List.of()));
        var appointments = store("appointments");
        var booked = appointment(SARAH, day);
        appointments.insertRecord(booked);
        appointments.insertRecord(appointment(MICHAEL, day.plusDays(1)));
        absent(SARAH, day, day.plusDays(1));
        String values = dsl.select(NOTIFICATION.MESSAGE_PARAMETERS).from(NOTIFICATION).where(NOTIFICATION.USER_ID.eq(1))
                .orderBy(NOTIFICATION.ID.desc()).limit(1).fetchSingle().value1();
        assertEquals(NotificationParameters.of("Vacation", day, day.plusDays(1), 1), values);

        booked.setStatus("COMPLETED");
        appointments.updateRecordById(booked);
        booked.setStartTime(booked.getStartTime().plusDays(1));
        booked.setEndTime(booked.getEndTime().plusDays(1));
        assertThrows(HookValidationException.class, () -> appointments.updateRecordById(booked));
        booked.setStatus("CANCELLED");
        appointments.updateRecordById(booked);
    }

    @Test
    void seriesLeaveOutDaysOff() {
        absent(null, day.plusDays(1), day.plusDays(1));
        var series = appointment(SARAH, day);
        series.setRecurrenceFrequency("DAILY");
        series.setRecurrenceInterval(1);
        series.setRecurrenceEndDate(day.plusDays(3).atStartOfDay());
        store("appointments").insertRecord(series);
        assertEquals(List.of(day, day.plusDays(2)), dsl.fetch(APPOINTMENT, APPOINTMENT.RECURRENCE_GROUP_ID.eq(series.getId()))
                .map(row -> row.getStartTime().toLocalDate()).stream().sorted().toList());
    }

    private void absent(Integer person, LocalDate firstDay, LocalDate lastDay) {
        var absence = new AbsenceRecord();
        absence.setPersonId(person);
        absence.setFirstDay(firstDay);
        absence.setLastDay(lastDay);
        absence.setReason("Vacation");
        store("absences").insertRecord(absence);
    }

    private static AppointmentRecord appointment(int person, LocalDate date) {
        var appointment = new AppointmentRecord();
        appointment.setAppointmentTypeId(1);
        appointment.setPersonId(person);
        appointment.setStartTime(date.atTime(10, 0));
        appointment.setEndTime(date.atTime(11, 0));
        appointment.setStatus("CONFIRMED");
        return appointment;
    }

    @SuppressWarnings("unchecked")
    private VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> store(String route) {
        return (VortexCrudDataStore<TableField<?, ?>, TableRecord<?>>) config.configuration().routes().get(route).dataStoreInstance();
    }
}
