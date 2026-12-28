package com.github.appreciated.vortex_crud.demo.devplatform.security;

import com.github.appreciated.vortex_crud.demo.devplatform.enums.RepositoryVisibility;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Select;
import org.jooq.TableField;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;
import static org.jooq.impl.DSL.*;

/**
 * Private repositories are only visible to admins, their owner, their collaborators and members of their organization.
 * Everything that belongs to a repository is as visible as the repository.
 */
public final class RepositoryAccess {

    private RepositoryAccess() {
    }

    public static Condition visibleRepositories() {
        var user = SecurityContextHolder.getContext().getAuthentication();
        if (user == null || user instanceof AnonymousAuthenticationToken) {
            return REPOSITORY.VISIBILITY.eq(RepositoryVisibility.PUBLIC);
        }
        if (user.getAuthorities().stream().anyMatch(role -> "admin".equals(role.getAuthority()))) {
            return noCondition();
        }
        return visibleTo(field(select(USERS.ID).from(USERS).where(USERS.USERNAME.eq(user.getName()))));
    }

    public static Condition visibleTo(Field<Integer> userId) {
        return REPOSITORY.VISIBILITY.in(RepositoryVisibility.PUBLIC, RepositoryVisibility.INTERNAL)
                .or(REPOSITORY.OWNER_ID.eq(userId))
                .or(REPOSITORY.ID.in(select(REPOSITORY_COLLABORATOR.REPOSITORY_ID).from(REPOSITORY_COLLABORATOR)
                        .where(REPOSITORY_COLLABORATOR.USER_ID.eq(userId))))
                .or(REPOSITORY.ORGANIZATION_ID.in(select(ORGANIZATION_MEMBER.ORGANIZATION_ID).from(ORGANIZATION_MEMBER)
                        .where(ORGANIZATION_MEMBER.USER_ID.eq(userId))));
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
