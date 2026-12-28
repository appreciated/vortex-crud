package com.github.appreciated.vortex_crud.demo.devplatform.security;

import com.github.appreciated.vortex_crud.demo.devplatform.enums.RepositoryVisibility;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Select;
import org.jooq.TableField;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.time.LocalDateTime;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;
import static org.jooq.impl.DSL.*;

/**
 * Private repositories are only visible to admins, their owner, their collaborators and members of their organization.
 * Everything that belongs to a repository is as visible as the repository.
 */
public final class RepositoryAccess {

    /** Users of an external provider need a sign-in within this time to use the APIs and Git, because they may have left. */
    public static final Duration ACCESS_AFTER_SIGN_IN = Duration.ofDays(30);

    private RepositoryAccess() {
    }

    public static Condition visibleRepositories() {
        var user = SecurityContextHolder.getContext().getAuthentication();
        if (user == null || user instanceof AnonymousAuthenticationToken) {
            return REPOSITORY.VISIBILITY.eq(RepositoryVisibility.PUBLIC);
        }
        return visibleTo(userNamed(user.getName()));
    }

    public static Condition visibleTo(Field<Integer> userId) {
        return isAdmin(userId)
                .or(REPOSITORY.VISIBILITY.in(RepositoryVisibility.PUBLIC, RepositoryVisibility.INTERNAL))
                .or(REPOSITORY.OWNER_ID.eq(userId))
                .or(REPOSITORY.ID.in(select(REPOSITORY_COLLABORATOR.REPOSITORY_ID).from(REPOSITORY_COLLABORATOR)
                        .where(REPOSITORY_COLLABORATOR.USER_ID.eq(userId))))
                .or(REPOSITORY.ORGANIZATION_ID.in(select(ORGANIZATION_MEMBER.ORGANIZATION_ID).from(ORGANIZATION_MEMBER)
                        .where(ORGANIZATION_MEMBER.USER_ID.eq(userId))));
    }

    public static Condition writableBy(Field<Integer> userId) {
        return isAdmin(userId)
                .or(REPOSITORY.OWNER_ID.eq(userId))
                .or(REPOSITORY.ID.in(select(REPOSITORY_COLLABORATOR.REPOSITORY_ID).from(REPOSITORY_COLLABORATOR)
                        .where(REPOSITORY_COLLABORATOR.USER_ID.eq(userId), REPOSITORY_COLLABORATOR.PERMISSION.in("write", "admin"))))
                .or(REPOSITORY.ORGANIZATION_ID.in(select(ORGANIZATION_MEMBER.ORGANIZATION_ID).from(ORGANIZATION_MEMBER)
                        .where(ORGANIZATION_MEMBER.USER_ID.eq(userId), ORGANIZATION_MEMBER.ROLE.in("owner", "admin"))));
    }

    /** A key acts for its owner, so nobody else may see or change it. */
    public static Condition ownSshKeys() {
        var user = SecurityContextHolder.getContext().getAuthentication();
        if (user == null) {
            return falseCondition();
        }
        Field<Integer> userId = userNamed(user.getName());
        return isAdmin(userId).or(USER_SSH_KEY.USER_ID.eq(userId));
    }

    public static Condition hasRecentSignIn() {
        return USERS.EXTERNAL_ID.isNull().or(USERS.LAST_SIGN_IN_AT.gt(LocalDateTime.now().minus(ACCESS_AFTER_SIGN_IN)));
    }

    private static Field<Integer> userNamed(String name) {
        return field(select(USERS.ID).from(USERS).where(USERS.USERNAME.eq(name)));
    }

    /** Assigned in the application or by the external provider at the last sign-in. */
    private static Condition isAdmin(Field<Integer> userId) {
        return userId.in(select(USER_ROLES.USER_ID).from(USER_ROLES).join(ROLES).on(ROLES.ID.eq(USER_ROLES.ROLE_ID)).where(ROLES.NAME.eq("admin")))
                .or(userId.in(select(USERS.ID).from(USERS).where(concat(val(","), USERS.EXTERNAL_ROLES, val(",")).like("%,admin,%"))));
    }

    public static Condition inVisibleRepository(TableField<?, Integer> repositoryId) {
        return repositoryId.in(select(REPOSITORY.ID).from(REPOSITORY).where(visibleRepositories()));
    }

    /** For tables that belong to a repository through another table, such as the jobs of a pipeline. */
    public static Condition inVisibleRepository(TableField<?, Integer> parentReference, TableField<?, Integer> parentId,
                                                TableField<?, Integer> parentRepositoryId) {
        return parentReference.in(visibleIds(parentId, parentRepositoryId));
    }

    public static Condition visibleComments() {
        return COMMENT.ENTITY_TYPE.eq("issue").and(COMMENT.ENTITY_ID.in(visibleIds(ISSUE.ID, ISSUE.REPOSITORY_ID)))
                .or(COMMENT.ENTITY_TYPE.eq("pull_request").and(COMMENT.ENTITY_ID.in(visibleIds(PULL_REQUEST.ID, PULL_REQUEST.REPOSITORY_ID))));
    }

    private static Select<Record1<Integer>> visibleIds(TableField<?, Integer> id, TableField<?, Integer> repositoryId) {
        return select(id).from(id.getTable()).where(inVisibleRepository(repositoryId));
    }
}
