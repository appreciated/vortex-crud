package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.AppointmentRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqTenantDataStore;
import org.jooq.DSLContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.function.Supplier;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.APPOINTMENT;

/** Applies the same reservation transaction to form saves, guest bookings, and recurring appointments. */
public final class AppointmentDataStore extends JooqTenantDataStore<AppointmentRecord> {
    private final VortexTransactions transactions;

    public AppointmentDataStore(DSLContext dsl, DataStoreHooks<AppointmentRecord> hooks, VortexTransactions transactions, CurrentCompany company) {
        super(AppointmentRecord.class, dsl, hooks, APPOINTMENT.COMPANY_ID, company::id);
        this.transactions = transactions;
    }

    /** Only customers can accept the terms, so an appointment entered by staff never counts as accepted. */
    @Override
    public Object insertRecord(AppointmentRecord appointment) {
        return insert(appointment, false);
    }

    /** For the public booking page, where the customer has accepted the terms. */
    public Object insertAcceptedByCustomer(AppointmentRecord appointment) {
        return insert(appointment, true);
    }

    private Object insert(AppointmentRecord appointment, boolean accepted) {
        var draft = newInstance();
        draft.from(appointment);
        draft.setUserAgreementAccepted(accepted);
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
                    throw HookValidationException.forFieldKey(APPOINTMENT.ROOM_ID, "appointment.errors.room-taken");
                }
                if (failure.getMessage().contains("slotwell_person_overlap")) {
                    throw HookValidationException.forFieldKey(APPOINTMENT.PERSON_ID, "appointment.errors.person-taken");
                }
                throw failure;
            }
        });
    }
}
