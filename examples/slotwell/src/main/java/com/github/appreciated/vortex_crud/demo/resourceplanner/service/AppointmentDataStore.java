package com.github.appreciated.vortex_crud.demo.resourceplanner.service;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import org.jooq.DSLContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.function.Supplier;

import static com.github.appreciated.vortex_crud.demo.resourceplanner.jooq.Tables.APPOINTMENT;

/** Applies the same reservation transaction to form saves, guest bookings, and recurring appointments. */
public final class AppointmentDataStore extends JooqDataStore<AppointmentRecord> {
    private final VortexCrudTransactions transactions;

    public AppointmentDataStore(DSLContext dsl, DataStoreHooks<AppointmentRecord> hooks, VortexCrudTransactions transactions) {
        super(AppointmentRecord.class, dsl, hooks);
        this.transactions = transactions;
    }

    @Override
    public Object insertRecord(AppointmentRecord appointment) {
        var draft = newInstance();
        draft.from(appointment);
        Object id = write(() -> super.insertRecord(draft));
        appointment.from(draft);
        return id;
    }

    @Override
    public void updateRecordById(AppointmentRecord appointment) {
        write(() -> {
            super.updateRecordById(appointment);
            return null;
        });
    }

    private <T> T write(Supplier<T> operation) {
        return transactions.execute(() -> {
            try {
                return operation.get();
            } catch (DataIntegrityViolationException failure) {
                if (failure.getMessage().contains("slotwell_room_overlap")) {
                    throw HookValidationException.forField(APPOINTMENT.ROOM_ID, "Room is not available for the selected time.");
                }
                if (failure.getMessage().contains("slotwell_person_overlap")) {
                    throw HookValidationException.forField(APPOINTMENT.PERSON_ID, "Person is not available for the selected time.");
                }
                throw failure;
            }
        });
    }
}
