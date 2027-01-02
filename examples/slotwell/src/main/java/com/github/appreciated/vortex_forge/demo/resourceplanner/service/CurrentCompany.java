package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.MembershipRecord;
import com.vaadin.flow.server.VaadinSession;
import java.util.stream.Stream;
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
import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.MEMBERSHIP;

/**
 * The company whose records the datastores show. Staff work for one of the companies they are a member of. Guests have none,
 * so their pages name the company of the link for each call.
 */
@Component
public class CurrentCompany {
    private static final ScopedValue<Integer> OF_LINK = ScopedValue.newInstance();
    private static final String CHOSEN = "slotwell.company";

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
        return permissionChecker.getObject().currentUserEntity() instanceof UsersRecord user
                ? membership(user).map(MembershipRecord::getCompanyId).orElse(null) : null;
    }

    /**
     * The company the user works for at the moment, with the role there. That is the one they chose since they signed in,
     * or else the one they joined first. API keys always use the latter, so that switching doesn't change where they write.
     */
    public Optional<MembershipRecord> membership(UsersRecord user) {
        var all = memberships(user);
        return Stream.of(chosen(), user.getHomeCompanyId())
                .flatMap(id -> all.stream().filter(membership -> membership.getCompanyId().equals(id)))
                .findFirst().or(() -> all.stream().findFirst());
    }

    private List<MembershipRecord> memberships(UsersRecord user) {
        return RequestScopedCache.getOrCompute("slotwell.memberships." + user.getId(), () ->
                dsl.selectFrom(MEMBERSHIP).where(MEMBERSHIP.USER_ID.eq(user.getId())).orderBy(MEMBERSHIP.ID).fetch());
    }

    public void forgetMemberships(int userId) {
        RequestScopedCache.evict("slotwell.memberships." + userId);
    }

    private static Object chosen() {
        var session = VaadinSession.getCurrent();
        return session == null ? null : session.getAttribute(CHOSEN);
    }

    /** All companies the signed-in user can switch between. */
    public List<CompanyRecord> ofUser() {
        return permissionChecker.getObject().currentUserEntity() instanceof UsersRecord user
                ? dsl.selectFrom(COMPANY).where(COMPANY.ID.in(memberships(user).stream().map(MembershipRecord::getCompanyId).toList()))
                        .orderBy(COMPANY.NAME, COMPANY.ID).fetch()
                : List.of();
    }

    /** Lasts until the user signs out. Has no effect for a company the user doesn't belong to. */
    public void switchTo(int company) {
        VaadinSession.getCurrent().setAttribute(CHOSEN, company);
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
