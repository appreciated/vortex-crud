package com.github.appreciated.vortex_crud.demo.devplatform.view;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.ReviewVerdict;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.CommentRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestReviewRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService.ChangedFile;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService.Comparison;
import com.github.appreciated.vortex_crud.demo.devplatform.service.PullRequests;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.TextArea;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;

/** The changes of a pull request, its reviews and comments, and the button to merge it. */
public class PullRequestView extends Div {
    private static final int OPENED_FILES = 10;

    private record Entry(String author, LocalDateTime time, ReviewVerdict verdict, String text) {}

    private final DSLContext dsl;
    private final PullRequests pullRequests;
    private final VortexCrudDataStore<TableField<PullRequestRecord, ?>, PullRequestRecord> store;
    private final JooqDataStore<PullRequestReviewRecord> reviews;
    private final VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> comments;
    private PullRequestRecord pullRequest;

    public PullRequestView(PullRequestRecord pullRequest, DSLContext dsl, PullRequests pullRequests,
                           VortexCrudDataStore<TableField<PullRequestRecord, ?>, PullRequestRecord> store,
                           JooqDataStore<PullRequestReviewRecord> reviews,
                           VortexCrudDataStore<TableField<?, ?>, TableRecord<?>> comments) {
        this.pullRequest = pullRequest;
        this.dsl = dsl;
        this.pullRequests = pullRequests;
        this.store = store;
        this.reviews = reviews;
        this.comments = comments;
        addClassName("pull-request");
        show();
    }

    private void show() {
        removeAll();
        var comparison = pullRequests.compare(pullRequest);
        add(header());
        if (pullRequest.getDescription() != null) {
            add(new Paragraph(pullRequest.getDescription()));
        }
        comparison.ifPresent(this::addChanges);
        add(new H2(getTranslation("pull-request.conversation")));
        conversation().map(this::entry).forEach(this::add);
        add(reply(), decision(comparison));
    }

    private Component header() {
        var state = new Span(getTranslation("selects.pull-request-state." + pullRequest.getState().name().toLowerCase()));
        state.addClassNames("state", pullRequest.getState().name().toLowerCase());
        var edit = new Button(getTranslation("button.edit"), LucideIcon.PENCIL.create(), event -> UI.getCurrent().getPage()
                .fetchCurrentURL(url -> UI.getCurrent().navigate(url.getPath().substring(1) + "/edit")));
        var author = dsl.fetchValue(USERS.USERNAME, USERS.ID.eq(pullRequest.getAuthorId()));
        return new Header(new H1(pullRequest.getTitle() + " #" + pullRequest.getPrNumber()), row(state,
                new Span(getTranslation("pull-request.branches", author, pullRequest.getSourceBranch(), pullRequest.getTargetBranch())), edit));
    }

    private void addChanges(Comparison comparison) {
        var commits = new Details(getTranslation("pull-request.commits", comparison.commits().size()));
        commits.addOpenedChangeListener(event -> {
            commits.removeAll();
            if (event.isOpened()) {
                comparison.commits().forEach(commit -> commits.add(row(new Code(commit.hash().substring(0, 7)),
                        new Span(commit.message()), new Span(commit.author()))));
            }
        });
        add(commits, new H2(getTranslation("pull-request.files", comparison.files().size())));
        comparison.files().forEach(file -> add(file(comparison, file, comparison.files().size() <= OPENED_FILES)));
    }

    /** Reads the changes when the file is opened, because a pull request can touch thousands of files. */
    private Component file(Comparison comparison, ChangedFile file, boolean opened) {
        var details = new Details(row(new Code(file.path()),
                new Span(getTranslation("pull-request.change." + file.change().name().toLowerCase()))));
        details.addClassName("file");
        details.setWidthFull();
        details.addOpenedChangeListener(event -> {
            details.removeAll();
            if (event.isOpened()) {
                details.add(diff(pullRequests.diff(pullRequest, comparison, file.path())));
            }
        });
        details.setOpened(opened);
        return details;
    }

    /** One element for each block of added, removed or unchanged lines keeps large changes fast. */
    private Component diff(String text) {
        int start = text.indexOf("\n@@");
        if (start < 0) {
            return new Span(getTranslation("pull-request.no-text"));
        }
        var diff = new Pre();
        var block = new StringBuilder();
        char kind = ' ';
        for (String line : text.substring(start + 1).split("\n")) {
            char next = line.isEmpty() ? ' ' : line.charAt(0);
            if (next != kind && !block.isEmpty()) {
                diff.add(block(kind, block));
                block.setLength(0);
            }
            kind = next;
            block.append(line).append('\n');
        }
        diff.add(block(kind, block));
        return diff;
    }

    private Span block(char kind, StringBuilder text) {
        var block = new Span(text.toString());
        switch (kind) {
            case '+' -> block.addClassName("added");
            case '-' -> block.addClassName("removed");
            case '@' -> block.addClassName("position");
            default -> { }
        }
        return block;
    }

    private Stream<Entry> conversation() {
        var written = dsl.select(USERS.USERNAME, COMMENT.CREATED_AT, COMMENT.CONTENT).from(COMMENT).leftJoin(USERS).on(USERS.ID.eq(COMMENT.AUTHOR_ID))
                .where(COMMENT.ENTITY_TYPE.eq("pull_request"), COMMENT.ENTITY_ID.eq(pullRequest.getId()))
                .fetch(row -> new Entry(row.value1(), row.value2(), null, row.value3()));
        var reviewed = dsl.select(USERS.USERNAME, PULL_REQUEST_REVIEW.CREATED_AT, PULL_REQUEST_REVIEW.VERDICT, PULL_REQUEST_REVIEW.CONTENT)
                .from(PULL_REQUEST_REVIEW).join(USERS).on(USERS.ID.eq(PULL_REQUEST_REVIEW.REVIEWER_ID))
                .where(PULL_REQUEST_REVIEW.PULL_REQUEST_ID.eq(pullRequest.getId()))
                .fetch(row -> new Entry(row.value1(), row.value2(), row.value3(), row.value4()));
        return Stream.concat(written.stream(), reviewed.stream()).sorted(Comparator.comparing(Entry::time));
    }

    private Component entry(Entry entry) {
        var time = entry.time().format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(getLocale()));
        var head = row(new Span(entry.author()), new Span(time));
        if (entry.verdict() != null) {
            var verdict = new Span(getTranslation("pull-request.verdict." + entry.verdict().name().toLowerCase()));
            verdict.addClassNames("state", entry.verdict().name().toLowerCase());
            head.add(verdict);
        }
        var article = new Article(head);
        if (entry.text() != null && !entry.text().isBlank()) {
            article.add(new Paragraph(entry.text()));
        }
        return article;
    }

    private Component reply() {
        var text = new TextArea(getTranslation("comments.comment"));
        text.setWidthFull();
        text.setMaxLength(5000);
        var buttons = row(new Button(getTranslation("pull-request.comment"), event -> {
            if (!text.isEmpty()) {
                run(() -> {
                    var comment = (CommentRecord) comments.newInstance();
                    comment.setEntityId(pullRequest.getId());
                    comment.setContent(text.getValue());
                    comments.insertRecord(comment);
                });
            }
        }));
        if (pullRequests.mayReview(pullRequest)) {
            for (var verdict : ReviewVerdict.values()) {
                buttons.add(new Button(getTranslation("pull-request.review." + verdict.name().toLowerCase()), event -> run(() -> {
                    var review = reviews.newInstance();
                    review.setPullRequestId(pullRequest.getId());
                    review.setVerdict(verdict);
                    review.setContent(text.getValue());
                    reviews.insertRecord(review);
                })));
            }
        }
        return new Div(text, buttons);
    }

    private Component decision(Optional<Comparison> comparison) {
        if (pullRequest.getState() != PullRequestState.OPEN || !pullRequests.mayWrite(pullRequest)) {
            return new Div();
        }
        var merge = new Button(getTranslation("pull-request.merge"), LucideIcon.GIT_MERGE.create(), event -> run(() -> {
            pullRequest.setState(PullRequestState.MERGED);
            store.updateRecordById(pullRequest);
        }));
        merge.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        var problem = pullRequests.mergeProblem(pullRequest, comparison);
        merge.setEnabled(problem.isEmpty());
        var decision = row(merge, new Span(getTranslation(problem.orElse("pull-request.mergeable"))));
        decision.addClassName("decision");
        return decision;
    }

    /** Shows the stored state afterwards, also when somebody else was faster. */
    private void run(Runnable action) {
        try {
            action.run();
            pullRequest = store.getRecordById(pullRequest.getId());
            show();
        } catch (HookValidationException e) {
            pullRequest = store.getRecordById(pullRequest.getId());
            Notification.show(e.getMessage(this)).addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
    }

    private static Div row(Component... components) {
        var row = new Div(components);
        row.addClassName("row");
        return row;
    }
}
