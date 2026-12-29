package com.github.appreciated.vortex_crud.demo.devplatform.service;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreHooks;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.security.CurrentUser;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_crud.core.workflow.WorkflowDataStore;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.ReviewVerdict;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestReviewRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.security.RepositoryAccess;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService.Comparison;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqWorkflowDataStore;
import org.jooq.DSLContext;
import org.jooq.TableField;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState.*;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;
import static com.github.appreciated.vortex_crud.demo.devplatform.security.RepositoryAccess.inVisibleRepository;
import static org.jooq.impl.DSL.val;

/** Who may review and merge a pull request, and what merging does in Git. */
public class PullRequests {
    private final DSLContext dsl;
    private final GitService git;
    private final CurrentUser currentUser;

    public PullRequests(DSLContext dsl, GitService git, CurrentUser currentUser) {
        this.dsl = dsl;
        this.git = git;
        this.currentUser = currentUser;
    }

    /** Merging happens with the change of the state, so forms and APIs can't mark a pull request as merged without it. */
    public WorkflowDataStore<TableField<PullRequestRecord, ?>, PullRequestRecord, PullRequestState> guard(
            JooqDataStore<PullRequestRecord> pullRequests, VortexCrudTransactions transactions) {
        return JooqWorkflowDataStore.of(pullRequests, PULL_REQUEST.STATE, StateWorkflow.<PullRequestState, PullRequestRecord>builder()
                .transition(OPEN, MERGED, step -> step
                        .check(transition -> {
                            if (!mayWrite(transition.context())) {
                                throw HookValidationException.ofKey("pull-request.errors.no-write-access");
                            }
                            mergeProblem(transition.context(), compare(transition.context())).ifPresent(key -> {
                                throw HookValidationException.ofKey(key);
                            });
                        })
                        .action(transition -> {
                            PullRequestRecord pullRequest = transition.context();
                            pullRequest.setMergedAt(LocalDateTime.now());
                            pullRequest.setMergeCommit(git.merge(slug(pullRequest), pullRequest.getSourceBranch(), pullRequest.getTargetBranch(),
                                    "Merge pull request #" + pullRequest.getPrNumber() + ": " + pullRequest.getTitle(), username()));
                            pullRequests.updateRecordById(pullRequest);
                        }))
                .transition(OPEN, CLOSED)
                .transition(CLOSED, OPEN)
                .build(), transactions);
    }

    public JooqDataStore<PullRequestReviewRecord> reviews() {
        return new JooqDataStore<>(PULL_REQUEST_REVIEW.getRecordType(), dsl, DataStoreHooks.<PullRequestReviewRecord>builder()
                .beforeCreate(this::completeReview).build(),
                () -> inVisibleRepository(PULL_REQUEST_REVIEW.PULL_REQUEST_ID, PULL_REQUEST.ID, PULL_REQUEST.REPOSITORY_ID));
    }

    /** Empty if a branch doesn't exist (anymore). */
    public Optional<Comparison> compare(PullRequestRecord pullRequest) {
        return pullRequest.getMergeCommit() != null
                ? git.compareMerged(slug(pullRequest), pullRequest.getMergeCommit())
                : git.compareBranches(slug(pullRequest), pullRequest.getSourceBranch(), pullRequest.getTargetBranch());
    }

    public String diff(PullRequestRecord pullRequest, Comparison comparison, String path) {
        return git.diff(slug(pullRequest), comparison, path);
    }

    /** The key of the text that says why a pull request can't be merged. */
    public Optional<String> mergeProblem(PullRequestRecord pullRequest, Optional<Comparison> comparison) {
        if (Integer.valueOf(1).equals(pullRequest.getIsDraft())) {
            return Optional.of("pull-request.errors.draft");
        }
        if (comparison.isEmpty()) {
            return Optional.of("pull-request.errors.no-branch");
        }
        if (comparison.get().commits().isEmpty()) {
            return Optional.of("pull-request.errors.no-changes");
        }
        if (!comparison.get().mergeable()) {
            return Optional.of("pull-request.errors.conflicts");
        }
        return changesRequested(pullRequest) ? Optional.of("pull-request.errors.changes-requested") : Optional.empty();
    }

    public boolean mayWrite(PullRequestRecord pullRequest) {
        Integer user = currentUser.id();
        return user != null && dsl.fetchExists(REPOSITORY, REPOSITORY.ID.eq(pullRequest.getRepositoryId()).and(RepositoryAccess.writableBy(val(user))));
    }

    public boolean mayReview(PullRequestRecord pullRequest) {
        return pullRequest.getState() == OPEN && !pullRequest.getAuthorId().equals(currentUser.id()) && mayWrite(pullRequest);
    }

    /** Branches can be missing in an existing pull request, but nobody should start with a typo. */
    public void requireBranches(PullRequestRecord pullRequest) {
        var branches = git.listBranches(slug(pullRequest));
        for (var field : List.of(PULL_REQUEST.SOURCE_BRANCH, PULL_REQUEST.TARGET_BRANCH)) {
            if (!branches.contains(pullRequest.get(field))) {
                throw HookValidationException.forFieldKey(field, "pull-request.errors.unknown-branch", pullRequest.get(field));
            }
        }
    }

    private boolean changesRequested(PullRequestRecord pullRequest) {
        return dsl.select(PULL_REQUEST_REVIEW.VERDICT).distinctOn(PULL_REQUEST_REVIEW.REVIEWER_ID).from(PULL_REQUEST_REVIEW)
                .where(PULL_REQUEST_REVIEW.PULL_REQUEST_ID.eq(pullRequest.getId()))
                .orderBy(PULL_REQUEST_REVIEW.REVIEWER_ID, PULL_REQUEST_REVIEW.ID.desc())
                .fetch(PULL_REQUEST_REVIEW.VERDICT).contains(ReviewVerdict.CHANGES_REQUESTED);
    }

    private void completeReview(PullRequestReviewRecord review) {
        if (!mayReview(dsl.fetchSingle(PULL_REQUEST, PULL_REQUEST.ID.eq(review.getPullRequestId())))) {
            throw HookValidationException.ofKey("pull-request.errors.no-review");
        }
        if (review.getVerdict() == ReviewVerdict.CHANGES_REQUESTED && (review.getContent() == null || review.getContent().isBlank())) {
            throw HookValidationException.ofKey("pull-request.errors.reason-required");
        }
        review.setReviewerId(currentUser.id());
        review.setCreatedAt(LocalDateTime.now());
    }

    private String slug(PullRequestRecord pullRequest) {
        return dsl.fetchValue(REPOSITORY.SLUG, REPOSITORY.ID.eq(pullRequest.getRepositoryId()));
    }

    private String username() {
        return dsl.fetchValue(USERS.USERNAME, USERS.ID.eq(currentUser.<Integer>id()));
    }
}
