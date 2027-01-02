package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.InvitationRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.MembershipRecord;
import com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.tables.records.UsersRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqTenantDataStore;
import com.vaadin.flow.i18n.I18NProvider;
import org.jooq.DSLContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static com.github.appreciated.vortex_forge.demo.resourceplanner.jooq.Tables.*;

/**
 * Who works for a company. Admins invite others by email. The link in it creates an account, or adds the company to the
 * one that the address already has.
 */
@Component
public class Team {
    private static final Duration VALID = Duration.ofDays(7);
    private static final int MIN_PASSWORD = 8;
    /** BCrypt ignores everything after it. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final DSLContext dsl;
    private final CurrentCompany company;
    private final CurrentUser currentUser;
    private final VortexTransactions transactions;
    private final Mails mails;
    private final ObjectProvider<I18NProvider> translations;
    private final ObjectProvider<PasswordEncoder> passwordEncoder;
    private final String publicUrl;
    private final JooqDataStore<UsersRecord> users;
    private final JooqTenantDataStore<InvitationRecord> invitations;
    private final JooqTenantDataStore<MembershipRecord> members;

    public Team(DSLContext dsl, CurrentCompany company, CurrentUser currentUser, VortexTransactions transactions, Mails mails,
                ObjectProvider<I18NProvider> translations, ObjectProvider<PasswordEncoder> passwordEncoder,
                @Value("${slotwell.public-url}") String publicUrl) {
        this.dsl = dsl;
        this.company = company;
        this.currentUser = currentUser;
        this.transactions = transactions;
        this.mails = mails;
        this.translations = translations;
        this.passwordEncoder = passwordEncoder;
        this.publicUrl = publicUrl;
        users = new JooqDataStore<>(USERS.getRecordType(), dsl);
        invitations = new JooqTenantDataStore<>(INVITATION.getRecordType(), dsl,
                DataStoreHooks.<InvitationRecord>builder().beforeCreate(this::invite).build(), INVITATION.COMPANY_ID, company::id);
        members = new JooqTenantDataStore<>(MEMBERSHIP.getRecordType(), dsl, DataStoreHooks.<MembershipRecord>builder()
                .beforeUpdate(this::keepOwn).beforeDelete(this::keepOwn)
                .afterCreate(this::forget).afterUpdate(this::forget).afterDelete(this::forget).build(), MEMBERSHIP.COMPANY_ID, company::id);
    }

    private void forget(MembershipRecord member) {
        company.forgetMemberships(member.getUserId());
    }

    public JooqTenantDataStore<InvitationRecord> invitations() {
        return invitations;
    }

    public JooqTenantDataStore<MembershipRecord> members() {
        return members;
    }

    /** Otherwise a company could end up without an admin. */
    private void keepOwn(MembershipRecord member) {
        if (member.getUserId().equals(currentUser.<Integer>id())) {
            throw HookValidationException.ofKey("route.members.errors.own");
        }
    }

    private void invite(InvitationRecord invitation) {
        invitation.setEmail(invitation.getEmail().strip().toLowerCase(Locale.ROOT));
        if (dsl.fetchExists(MEMBERSHIP.join(USERS).on(USERS.ID.eq(MEMBERSHIP.USER_ID)),
                MEMBERSHIP.COMPANY_ID.eq(company.id()), USERS.USERNAME.equalIgnoreCase(invitation.getEmail()))) {
            throw HookValidationException.forFieldKey(INVITATION.EMAIL, "route.invitations.errors.member");
        }
        // Inviting somebody again replaces the earlier link
        invitations.getRecordsFromTableWhereColumnEquals(INVITATION.EMAIL, invitation.getEmail(), 0, 1)
                .forEach(earlier -> invitations.deleteRecordById(earlier.getId()));
        String token = UUID.randomUUID().toString();
        invitation.setTokenHash(hash(token));
        invitation.setCreatedAt(LocalDateTime.now());
        invitation.setExpiresAt(LocalDateTime.now().plus(VALID));
        String name = company.current().getName();
        String link = publicUrl + "/invitation?token=" + token;
        transactions.afterCommit(() -> mails.send(invitation.getEmail(), text("mail.invitation.subject", name),
                "<p>" + HtmlUtils.htmlEscape(text("mail.invitation.text", name), "UTF-8") + "</p><p><a href=\"" + link + "\">" + link + "</a></p><p>"
                        + text("mail.invitation.expires", VALID.toDays()) + "</p>"));
    }

    /** Others read the emails, so they don't use the language of the current user. */
    private String text(String key, Object... parameters) {
        return translations.getObject().getTranslation(key, Locale.ENGLISH, parameters);
    }

    /** Empty if the link is wrong, expired or has been used. */
    public Optional<InvitationRecord> invitation(String token) {
        return dsl.fetchOptional(INVITATION, INVITATION.TOKEN_HASH.eq(hash(token)), INVITATION.EXPIRES_AT.gt(LocalDateTime.now()));
    }

    public boolean hasAccount(InvitationRecord invitation) {
        return dsl.fetchExists(USERS, USERS.USERNAME.equalIgnoreCase(invitation.getEmail()));
    }

    public static boolean isAcceptable(String password) {
        return password.length() >= MIN_PASSWORD && password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
    }

    /**
     * @param password of the new account. An existing one keeps its own
     * @return whether the invitation was still open
     */
    public boolean accept(String token, String password) {
        return transactions.execute(() -> {
            // Locked, so that the link works only once
            var open = dsl.selectFrom(INVITATION)
                    .where(INVITATION.TOKEN_HASH.eq(hash(token)), INVITATION.EXPIRES_AT.gt(LocalDateTime.now())).forUpdate().fetchOptional();
            open.ifPresent(invitation -> company.callFor(invitation.getCompanyId(), () -> {
                var user = dsl.fetchOptional(USERS, USERS.USERNAME.equalIgnoreCase(invitation.getEmail()))
                        .orElseGet(() -> createUser(invitation, password));
                var member = members.newInstance();
                member.setUserId(user.getId());
                member.setRole(invitation.getRole());
                members.insertRecord(member);
                invitations.deleteRecordById(invitation.getId());
                return member;
            }));
            return open.isPresent();
        });
    }

    private UsersRecord createUser(InvitationRecord invitation, String password) {
        if (password == null || !isAcceptable(password)) {
            throw HookValidationException.ofKey("invitation.errors.password");
        }
        var user = users.newInstance();
        user.setUsername(invitation.getEmail());
        user.setPasswordHash(passwordEncoder.getObject().encode(password));
        user.setHomeCompanyId(invitation.getCompanyId());
        users.insertRecord(user);
        return user;
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
