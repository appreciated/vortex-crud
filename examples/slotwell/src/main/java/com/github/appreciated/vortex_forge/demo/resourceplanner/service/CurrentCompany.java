package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.service.RequestScopedCache;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.CompanyRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.UsersRecord;
import org.jooq.DSLContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.COMPANY;

/**
 * The company whose records the datastores show. Staff always work for the company of their account. Guests have none,
 * so their pages name the company of the link for each call.
 */
@Component
public class CurrentCompany {
    private static final ScopedValue<Integer> OF_LINK = ScopedValue.newInstance();

    // Looked up on use, because the checker itself needs the configuration
    private final ObjectProvider<VortexRbacPermissionChecker<?, ?, ?>> permissionChecker;
    private final DSLContext dsl;

    public CurrentCompany(ObjectProvider<VortexRbacPermissionChecker<?, ?, ?>> permissionChecker, DSLContext dsl) {
        this.permissionChecker = permissionChecker;
        this.dsl = dsl;
    }

    /** Null if nobody is signed in and no link names one. */
    public Integer id() {
        if (OF_LINK.isBound()) {
            return OF_LINK.get();
        }
        return permissionChecker.getObject().currentUserEntity() instanceof UsersRecord user ? user.getCompanyId() : null;
    }

    /** Whether a public link names the company. Whoever is signed in then acts as a guest and may belong to another one. */
    public boolean isOfLink() {
        return OF_LINK.isBound();
    }

    /** Runs the action for this company, also if somebody of another one is signed in. */
    public <T> T callFor(int company, Supplier<T> action) {
        return ScopedValue.where(OF_LINK, company).call(action::get);
    }

    public CompanyRecord current() {
        Integer id = id();
        if (id == null) {
            throw new IllegalStateException("There is no current company");
        }
        return RequestScopedCache.getOrCompute("slotwell.company." + id, () -> dsl.fetchSingle(COMPANY, COMPANY.ID.eq(id)));
    }

    public Optional<CompanyRecord> bySlug(String slug) {
        return dsl.fetchOptional(COMPANY, COMPANY.SLUG.eq(slug));
    }

    public List<CompanyRecord> page(int offset, int limit) {
        return dsl.selectFrom(COMPANY).orderBy(COMPANY.NAME, COMPANY.ID).offset(offset).limit(limit).fetch();
    }
}
