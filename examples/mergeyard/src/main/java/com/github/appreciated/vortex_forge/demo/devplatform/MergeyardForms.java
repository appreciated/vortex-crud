package com.github.appreciated.vortex_forge.demo.devplatform;

import com.github.appreciated.vortex_forge.core.config.model.CustomViewFactoryRoute;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.DynamicFieldsConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.FormLogic;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormSlideFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ChipCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.CommentsCollectionFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.PipelineStatus;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PullRequestRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PullRequestReviewRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.UsersRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.service.PullRequests;
import com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline.PipelineExecutionService;
import com.github.appreciated.vortex_forge.demo.devplatform.view.EnableUserDialog;
import com.github.appreciated.vortex_forge.demo.devplatform.view.PullRequestView;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_forge.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqCollection;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqCustomViewFactoryRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormElement;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormRoute;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.*;

/** Form route definitions for Mergeyard, separated from store and route wiring. */
final class MergeyardForms {

    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> labelForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> issueForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> pullRequestForm;
    final CustomViewFactoryRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> pullRequestPage;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> repositoryForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> organizationForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> userForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> userSshKeyForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> pipelineForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> milestoneForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> customFieldDefinitionForm;
    final FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> releaseForm;

    @SuppressWarnings({"rawtypes", "unchecked"})
    MergeyardForms(
            DSLContext dsl,
            CurrentUser currentUser,
            PullRequests pullRequests,
            PipelineExecutionService pipelineExecutionService,
            VortexDataStore<TableField<PullRequestRecord, ?>, PullRequestRecord> pullRequestStore,
            JooqDataStore<PullRequestReviewRecord> reviewStore,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> labelConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> issueCommentConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> pullRequestCommentConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> pullRequestConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> repositoryCollaboratorConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> wikiPageConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> gitCommitConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> gitBranchConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> organizationMemberConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> pipelineJobConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> releaseAssetConfig,
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> customFieldDefinitionConfig,
            BiConsumer<Integer, Boolean> enableUserAction) {

        labelForm = JooqFormRoute.builder()
                .titleField(LABEL.NAME)
                .dialogFactory(FormSlideFactory.docked())
                .fields(List.of(
                        JooqFormElement.of(LABEL.NAME, "route.labels.labels.name").build(),
                        JooqFormElement.of(LABEL.COLOR, "route.labels.labels.color").build(),
                        JooqFormElement.of(LABEL.DESCRIPTION, "route.labels.labels.description").build()))
                .build();

        issueForm = JooqFormRoute.builder()
                .titleField(ISSUE.TITLE)
                .dialogFactory(FormSlideFactory.docked())
                .fields(List.of(
                        JooqFormElement.of(ISSUE.TITLE, "route.issues.labels.title").span(2).build(),
                        JooqFormElement.of(ISSUE.DESCRIPTION, "route.issues.labels.description").span(2).build(),
                        JooqCollection.builder()
                                .span(2)
                                .label("route.issues.labels.comments")
                                .field(COMMENT.CONTENT)
                                .listFactory(new CommentsCollectionFactory<>(COMMENT.CONTENT, COMMENT.AUTHOR_ID, COMMENT.CREATED_AT))
                                .dataStoreConfig(issueCommentConfig)
                                .oneToMany(new JooqOneToMany(COMMENT.ENTITY_ID))
                                .children(List.of(COMMENT.AUTHOR_ID, COMMENT.CONTENT))
                                .emptyMessage("comments.empty-message")
                                .form(JooqFormRoute.builder()
                                        .titleField(COMMENT.CONTENT)
                                        .editableWhen(comment -> Objects.equals(comment.get(COMMENT.AUTHOR_ID), currentUser.id()))
                                        .fields(List.of(JooqFormElement.of(COMMENT.CONTENT, "comments.comment").build()))
                                        .build())
                                .build()))
                .contextFields(List.of(
                        JooqFormElement.of(ISSUE.STATE, "route.issues.labels.state").build(),
                        JooqFormElement.of(ISSUE.ISSUE_TYPE, "route.issues.labels.type").build(),
                        JooqFormElement.of(ISSUE.PRIORITY, "route.issues.labels.priority").build(),
                        JooqFormElement.of(ISSUE.ASSIGNEE_ID, "route.issues.labels.assignee").build(),
                        JooqFormElement.of(ISSUE.REPOSITORY_ID, "route.issues.labels.repository").build(),
                        JooqFormElement.of(ISSUE.MILESTONE_ID, "route.issues.labels.milestone").build(),
                        JooqCollection.builder()
                                .field(LABEL.NAME)
                                .label("route.issues.labels.labels")
                                .listFactory(new ChipCollectionFactory<>(LABEL.NAME, LABEL.COLOR))
                                .dataStoreConfig(labelConfig)
                                .manyToMany(new JooqManyToMany(
                                        ISSUE_LABEL.ISSUE_ID,
                                        ISSUE_LABEL.LABEL_ID,
                                        LABEL.ID,
                                        ISSUE_LABEL))
                                .children(List.of(LABEL.NAME, LABEL.COLOR))
                                .emptyMessage("route.issues.labels.labels-empty-message")
                                .titleField(LABEL.NAME)
                                .build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "issue", ISSUE.CUSTOM_FIELDS))
                .build();

        pullRequestForm = JooqFormRoute.builder()
                .titleField(PULL_REQUEST.TITLE)
                .fields(List.of(
                        JooqFormElement.of(PULL_REQUEST.TITLE, "route.pull-requests.labels.title").span(2).build(),
                        JooqFormElement.of(PULL_REQUEST.DESCRIPTION, "route.pull-requests.labels.description").span(2).build(),
                        JooqCollection.builder()
                                .span(2)
                                .label("route.pull-requests.labels.comments")
                                .field(COMMENT.CONTENT)
                                .listFactory(new CommentsCollectionFactory<>(COMMENT.CONTENT, COMMENT.AUTHOR_ID, COMMENT.CREATED_AT))
                                .dataStoreConfig(pullRequestCommentConfig)
                                .oneToMany(new JooqOneToMany(COMMENT.ENTITY_ID))
                                .children(List.of(COMMENT.AUTHOR_ID, COMMENT.CONTENT))
                                .emptyMessage("comments.empty-message")
                                .form(JooqFormRoute.builder()
                                        .titleField(COMMENT.CONTENT)
                                        .editableWhen(comment -> Objects.equals(comment.get(COMMENT.AUTHOR_ID), currentUser.id()))
                                        .fields(List.of(JooqFormElement.of(COMMENT.CONTENT, "comments.comment").build()))
                                        .build())
                                .build()))
                .contextFields(List.of(
                        JooqFormElement.of(PULL_REQUEST.STATE, "route.pull-requests.labels.state").build(),
                        JooqFormElement.of(PULL_REQUEST.IS_DRAFT, "route.pull-requests.labels.is_draft").build(),
                        JooqFormElement.of(PULL_REQUEST.SOURCE_BRANCH, "route.pull-requests.labels.source_branch").build(),
                        JooqFormElement.of(PULL_REQUEST.TARGET_BRANCH, "route.pull-requests.labels.target_branch").build(),
                        JooqFormElement.of(PULL_REQUEST.ASSIGNEE_ID, "route.pull-requests.labels.assignee").build(),
                        JooqFormElement.of(PULL_REQUEST.REPOSITORY_ID, "route.pull-requests.labels.repository").build(),
                        JooqCollection.builder()
                                .field(LABEL.NAME)
                                .label("route.pull-requests.labels.labels")
                                .listFactory(new ChipCollectionFactory<>(LABEL.NAME, LABEL.COLOR))
                                .dataStoreConfig(labelConfig)
                                .manyToMany(new JooqManyToMany(
                                        PULL_REQUEST_LABEL.PULL_REQUEST_ID,
                                        PULL_REQUEST_LABEL.LABEL_ID,
                                        LABEL.ID,
                                        PULL_REQUEST_LABEL))
                                .children(List.of(LABEL.NAME, LABEL.COLOR))
                                .emptyMessage("route.pull-requests.labels.labels-empty-message")
                                .titleField(LABEL.NAME)
                                .build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "pull_request", PULL_REQUEST.CUSTOM_FIELDS))
                .build();

        pullRequestPage = JooqCustomViewFactoryRoute.builder()
                .dataStoreConfig(pullRequestConfig)
                .viewFactory(record -> new PullRequestView((PullRequestRecord) record, dsl, pullRequests, pullRequestStore, reviewStore, pullRequestCommentConfig.dataStoreInstance()))
                .title("route.pull-requests.title")
                .routes(Map.of("edit", pullRequestForm))
                .form(pullRequestForm)
                .build();

        repositoryForm = JooqFormRoute.builder()
                .iconFactory(LucideIcon.SETTINGS::create)
                .titleField(REPOSITORY.NAME)
                .fields(List.of(
                        JooqFormElement.of(REPOSITORY.NAME, "route.repositories.labels.name").build(),
                        JooqFormElement.of(REPOSITORY.SLUG, "route.repositories.labels.slug").helperText("route.repositories.labels.slug.helper").build(),
                        JooqFormElement.of(REPOSITORY.DESCRIPTION, "route.repositories.labels.description").build(),
                        JooqFormElement.of(REPOSITORY.VISIBILITY, "route.repositories.labels.visibility").build(),
                        JooqFormElement.of(REPOSITORY.DEFAULT_BRANCH, "route.repositories.labels.default_branch").build(),
                        JooqFormElement.of(REPOSITORY.LANGUAGE, "route.repositories.labels.language").build(),
                        JooqFormElement.of(REPOSITORY.TOPICS, "route.repositories.labels.topics").helperText("route.repositories.labels.topics.helper").build(),
                        JooqFormElement.of(REPOSITORY.README_CONTENT, "route.repositories.labels.readme").build(),
                        JooqCollection.builder()
                                .field(REPOSITORY_COLLABORATOR.USER_ID)
                                .label("route.repositories.labels.collaborators")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(repositoryCollaboratorConfig)
                                .oneToMany(new JooqOneToMany(REPOSITORY_COLLABORATOR.REPOSITORY_ID))
                                .children(List.of(REPOSITORY_COLLABORATOR.USER_ID, REPOSITORY_COLLABORATOR.PERMISSION))
                                .form(JooqFormRoute.builder()
                                        .titleField(REPOSITORY_COLLABORATOR.USER_ID)
                                        .fields(List.of(
                                                JooqFormElement.of(REPOSITORY_COLLABORATOR.USER_ID, "route.repository_collaborators.labels.user").build(),
                                                JooqFormElement.of(REPOSITORY_COLLABORATOR.PERMISSION, "route.repository_collaborators.labels.permission").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .field(WIKI_PAGE.TITLE)
                                .label("route.wiki.title")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(wikiPageConfig)
                                .oneToMany(new JooqOneToMany(WIKI_PAGE.REPOSITORY_ID))
                                .children(List.of(WIKI_PAGE.TITLE, WIKI_PAGE.CREATED_AT))
                                .form(JooqFormRoute.builder()
                                        .titleField(WIKI_PAGE.TITLE)
                                        .fields(List.of(
                                                JooqFormElement.of(WIKI_PAGE.TITLE, "route.wiki.labels.title").build(),
                                                JooqFormElement.of(WIKI_PAGE.CONTENT, "route.wiki.labels.content").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .field(GIT_COMMIT.HASH)
                                .label("route.commits.title")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(gitCommitConfig)
                                .oneToMany(new JooqOneToMany(GIT_COMMIT.REPOSITORY_ID))
                                .children(List.of(GIT_COMMIT.HASH, GIT_COMMIT.MESSAGE, GIT_COMMIT.AUTHOR_NAME, GIT_COMMIT.CREATED_AT))
                                .form(JooqFormRoute.builder()
                                        .titleField(GIT_COMMIT.HASH)
                                        .fields(List.of(
                                                JooqFormElement.of(GIT_COMMIT.HASH, "route.commits.labels.hash").build(),
                                                JooqFormElement.of(GIT_COMMIT.MESSAGE, "route.commits.labels.message").build(),
                                                JooqFormElement.of(GIT_COMMIT.AUTHOR_NAME, "route.commits.labels.author").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .field(GIT_BRANCH.NAME)
                                .label("route.branches.title")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(gitBranchConfig)
                                .oneToMany(new JooqOneToMany(GIT_BRANCH.REPOSITORY_ID))
                                .children(List.of(GIT_BRANCH.NAME))
                                .form(JooqFormRoute.builder()
                                        .titleField(GIT_BRANCH.NAME)
                                        .fields(List.of(
                                                JooqFormElement.of(GIT_BRANCH.NAME, "route.branches.labels.name").build(),
                                                JooqFormElement.of(GIT_BRANCH.HEAD_COMMIT_ID, "route.branches.labels.head_commit").build()
                                        ))
                                        .build())
                                .build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "repository", REPOSITORY.CUSTOM_FIELDS))
                .build();

        organizationForm = JooqFormRoute.builder()
                .iconFactory(LucideIcon.SETTINGS::create)
                .titleField(ORGANIZATION.NAME)
                .fields(List.of(
                        JooqFormElement.of(ORGANIZATION.NAME, "route.organizations.labels.name").build(),
                        JooqFormElement.of(ORGANIZATION.DISPLAY_NAME, "route.organizations.labels.display_name").build(),
                        JooqFormElement.of(ORGANIZATION.DESCRIPTION, "route.organizations.labels.description").build(),
                        JooqFormElement.of(ORGANIZATION.WEBSITE, "route.organizations.labels.website").build(),
                        JooqCollection.builder()
                                .field(ORGANIZATION_MEMBER.USER_ID)
                                .label("route.organizations.labels.members")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(organizationMemberConfig)
                                .oneToMany(new JooqOneToMany(ORGANIZATION_MEMBER.ORGANIZATION_ID))
                                .children(List.of(ORGANIZATION_MEMBER.USER_ID, ORGANIZATION_MEMBER.ROLE))
                                .form(JooqFormRoute.builder()
                                        .titleField(ORGANIZATION_MEMBER.USER_ID)
                                        .fields(List.of(
                                                JooqFormElement.of(ORGANIZATION_MEMBER.USER_ID, "route.organization_members.labels.user").build(),
                                                JooqFormElement.of(ORGANIZATION_MEMBER.ROLE, "route.organization_members.labels.role").build()
                                        ))
                                        .build())
                                .build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "organization", ORGANIZATION.CUSTOM_FIELDS))
                .build();

        userForm = JooqFormRoute.builder()
                .titleField(USERS.USERNAME)
                .formLogic(FormLogic.typed((binder, fields, entity, context) -> {
                    var user = (UsersRecord) entity;
                    if (Boolean.TRUE.equals(user.getDisabled())) {
                        fields.get(USERS.DISABLED, Checkbox.class).ifPresent(disabled ->
                                disabled.addValueChangeListener(event -> {
                                    if (event.isFromClient() && !event.getValue()) {
                                        new EnableUserDialog(user.getUsername(), discardCredentials -> {
                                            enableUserAction.accept(user.getId(), discardCredentials);
                                            UI.getCurrent().getPage().reload();
                                        }, () -> disabled.setValue(true)).open();
                                    }
                                }));
                    }
                }))
                .fields(List.of(
                        JooqFormElement.of(USERS.USERNAME, "route.users.labels.username").build(),
                        JooqFormElement.of(USERS.PASSWORD_HASH, "route.users.labels.password").build(),
                        JooqFormElement.of(USERS.DISABLED, "route.users.labels.disabled").build(),
                        JooqCollection.builder()
                                .field(REPOSITORY_COLLABORATOR.REPOSITORY_ID)
                                .label("route.users.labels.repositories")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(repositoryCollaboratorConfig)
                                .oneToMany(new JooqOneToMany(REPOSITORY_COLLABORATOR.USER_ID))
                                .children(List.of(REPOSITORY_COLLABORATOR.REPOSITORY_ID, REPOSITORY_COLLABORATOR.PERMISSION))
                                .form(JooqFormRoute.builder()
                                        .titleField(REPOSITORY_COLLABORATOR.REPOSITORY_ID)
                                        .fields(List.of(
                                                JooqFormElement.of(REPOSITORY_COLLABORATOR.REPOSITORY_ID, "route.repository_collaborators.labels.repository").build(),
                                                JooqFormElement.of(REPOSITORY_COLLABORATOR.PERMISSION, "route.repository_collaborators.labels.permission").build()
                                        ))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .field(ORGANIZATION_MEMBER.ORGANIZATION_ID)
                                .label("route.users.labels.organizations")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(organizationMemberConfig)
                                .oneToMany(new JooqOneToMany(ORGANIZATION_MEMBER.USER_ID))
                                .children(List.of(ORGANIZATION_MEMBER.ORGANIZATION_ID, ORGANIZATION_MEMBER.ROLE))
                                .form(JooqFormRoute.builder()
                                        .titleField(ORGANIZATION_MEMBER.ORGANIZATION_ID)
                                        .fields(List.of(
                                                JooqFormElement.of(ORGANIZATION_MEMBER.ORGANIZATION_ID, "route.organization_members.labels.organization").build(),
                                                JooqFormElement.of(ORGANIZATION_MEMBER.ROLE, "route.organization_members.labels.role").build()
                                        ))
                                        .build())
                                .build()))
                .build();

        userSshKeyForm = JooqFormRoute.builder()
                .titleField(USER_SSH_KEY.TITLE)
                .fields(List.of(
                        JooqFormElement.of(USER_SSH_KEY.TITLE, "route.ssh-keys.labels.title").build(),
                        JooqFormElement.of(USER_SSH_KEY.PUBLIC_KEY, "route.ssh-keys.labels.public_key").build(),
                        JooqFormElement.of(USER_SSH_KEY.FINGERPRINT, "route.ssh-keys.labels.fingerprint").readOnly(true).build(),
                        JooqFormElement.of(USER_SSH_KEY.CREATED_AT, "route.ssh-keys.labels.created_at").readOnly(true).build()))
                .build();

        pipelineForm = JooqFormRoute.builder()
                .titleField(PIPELINE.NAME)
                .actions(List.of(
                        pipelineAction("route.pipelines.actions.run", LucideIcon.PLAY, ButtonVariant.LUMO_PRIMARY,
                                pipelineExecutionService::executePipeline,
                                r -> r.get(PIPELINE.STATUS) != PipelineStatus.RUNNING),
                        pipelineAction("route.pipelines.actions.cancel", LucideIcon.SQUARE, ButtonVariant.LUMO_ERROR,
                                pipelineExecutionService::cancelPipeline,
                                r -> r.get(PIPELINE.STATUS) == PipelineStatus.RUNNING)))
                .fields(List.of(
                        JooqFormElement.of(PIPELINE.REPOSITORY_ID, "route.pipelines.labels.repository").build(),
                        JooqFormElement.of(PIPELINE.NAME, "route.pipelines.labels.name").build(),
                        JooqFormElement.of(PIPELINE.TRIGGER_BRANCH, "route.pipelines.labels.trigger_branch").build(),
                        JooqFormElement.of(PIPELINE.COMMIT_HASH, "route.pipelines.labels.commit_hash").build(),
                        JooqFormElement.of(PIPELINE.STATUS, "route.pipelines.labels.status").readOnly(true).build(),
                        JooqFormElement.of(PIPELINE.TRIGGERED_BY, "route.pipelines.labels.triggered_by").build(),
                        JooqFormElement.of(PIPELINE.STARTED_AT, "route.pipelines.labels.started_at").readOnly(true).build(),
                        JooqFormElement.of(PIPELINE.FINISHED_AT, "route.pipelines.labels.finished_at").readOnly(true).build(),
                        JooqFormElement.of(PIPELINE.DEFINITION_YAML, "route.pipelines.labels.definition_yaml").span(2).build(),
                        JooqCollection.builder()
                                .field(PIPELINE_JOB.NAME)
                                .label("route.pipelines.labels.jobs")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(pipelineJobConfig)
                                .oneToMany(new JooqOneToMany(PIPELINE_JOB.PIPELINE_ID))
                                .children(List.of(PIPELINE_JOB.STEP_ORDER, PIPELINE_JOB.STAGE, PIPELINE_JOB.NAME, PIPELINE_JOB.STATUS, PIPELINE_JOB.DURATION_MS))
                                .form(JooqFormRoute.builder()
                                        .titleField(PIPELINE_JOB.NAME)
                                        .fields(List.of(
                                                JooqFormElement.of(PIPELINE_JOB.STEP_ORDER, "route.pipeline_jobs.labels.step_order").build(),
                                                JooqFormElement.of(PIPELINE_JOB.STAGE, "route.pipeline_jobs.labels.stage").build(),
                                                JooqFormElement.of(PIPELINE_JOB.NAME, "route.pipeline_jobs.labels.name").build(),
                                                JooqFormElement.of(PIPELINE_JOB.CONTAINER_IMAGE, "route.pipeline_jobs.labels.container_image").build(),
                                                JooqFormElement.of(PIPELINE_JOB.COMMAND, "route.pipeline_jobs.labels.command").build(),
                                                JooqFormElement.of(PIPELINE_JOB.STATUS, "route.pipeline_jobs.labels.status").readOnly(true).build(),
                                                JooqFormElement.of(PIPELINE_JOB.EXIT_CODE, "route.pipeline_jobs.labels.exit_code").readOnly(true).build(),
                                                JooqFormElement.of(PIPELINE_JOB.DURATION_MS, "route.pipeline_jobs.labels.duration_ms").readOnly(true).build(),
                                                JooqFormElement.of(PIPELINE_JOB.LOG_OUTPUT, "route.pipeline_jobs.labels.log_output").readOnly(true).build()
                                        ))
                                        .build())
                                .build()))
                .build();

        milestoneForm = JooqFormRoute.builder()
                .titleField(MILESTONE.TITLE)
                .fields(List.of(
                        JooqFormElement.of(MILESTONE.TITLE, "route.milestones.labels.title").build(),
                        JooqFormElement.of(MILESTONE.DESCRIPTION, "route.milestones.labels.description").build(),
                        JooqFormElement.of(MILESTONE.STATE, "route.milestones.labels.state").build(),
                        JooqFormElement.of(MILESTONE.DUE_DATE, "route.milestones.labels.due_date").build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "milestone", MILESTONE.CUSTOM_FIELDS))
                .build();

        customFieldDefinitionForm = JooqFormRoute.builder()
                .titleField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .fields(List.of(
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, "route.custom-fields.labels.entity_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_NAME, "route.custom-fields.labels.field_name").helperText("route.custom-fields.labels.field_name.helper").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, "route.custom-fields.labels.field_label").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, "route.custom-fields.labels.field_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_ORDER, "route.custom-fields.labels.field_order").helperText("route.custom-fields.labels.field_order.helper").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_REQUIRED, "route.custom-fields.labels.is_required").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.OPTIONS, "route.custom-fields.labels.options").helperText("route.custom-fields.labels.options.helper").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.DESCRIPTION, "route.custom-fields.labels.description").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, "route.custom-fields.labels.is_active").build()))
                .build();

        releaseForm = JooqFormRoute.builder()
                .titleField(RELEASE.NAME)
                .fields(List.of(
                        JooqFormElement.of(RELEASE.REPOSITORY_ID, "route.releases.labels.repository").build(),
                        JooqFormElement.of(RELEASE.TAG_NAME, "route.releases.labels.tag_name").build(),
                        JooqFormElement.of(RELEASE.NAME, "route.releases.labels.name").build(),
                        JooqFormElement.of(RELEASE.TARGET_BRANCH, "route.releases.labels.target_branch").build(),
                        JooqFormElement.of(RELEASE.BODY, "route.releases.labels.body").build(),
                        JooqFormElement.of(RELEASE.IS_DRAFT, "route.releases.labels.is_draft").build(),
                        JooqFormElement.of(RELEASE.IS_PRERELEASE, "route.releases.labels.is_prerelease").build(),
                        JooqFormElement.of(RELEASE.AUTHOR_ID, "route.releases.labels.author").build(),
                        JooqFormElement.of(RELEASE.PUBLISHED_AT, "route.releases.labels.published_at").build(),
                        JooqCollection.builder()
                                .field(RELEASE_ASSET.NAME)
                                .label("route.releases.labels.assets")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(releaseAssetConfig)
                                .oneToMany(new JooqOneToMany(RELEASE_ASSET.RELEASE_ID))
                                .children(List.of(RELEASE_ASSET.NAME, RELEASE_ASSET.DOWNLOAD_COUNT))
                                .form(JooqFormRoute.builder()
                                        .titleField(RELEASE_ASSET.NAME)
                                        .fields(List.of(
                                                JooqFormElement.of(RELEASE_ASSET.NAME, "route.release_assets.labels.name").build(),
                                                JooqFormElement.of(RELEASE_ASSET.FILE_PATH, "route.release_assets.labels.file").build(),
                                                JooqFormElement.of(RELEASE_ASSET.DOWNLOAD_COUNT, "route.release_assets.labels.download_count").build()
                                        ))
                                        .build())
                                .build()))
                .build();
    }

    private static DynamicFieldsConfiguration<TableRecord<?>, TableField<?, ?>, TableImpl<?>> dynamicFields(
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> definitionsConfig,
            String entityType,
            TableField<?, ?> storageField) {
        return DynamicFieldsConfiguration.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .definitionsDataStoreConfig(definitionsConfig)
                .entityType(entityType)
                .entityTypeField(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE)
                .fieldNameField(CUSTOM_FIELD_DEFINITION.FIELD_NAME)
                .fieldLabelField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .fieldTypeField(CUSTOM_FIELD_DEFINITION.FIELD_TYPE)
                .optionsField(CUSTOM_FIELD_DEFINITION.OPTIONS)
                .requiredField(CUSTOM_FIELD_DEFINITION.IS_REQUIRED)
                .orderField(CUSTOM_FIELD_DEFINITION.FIELD_ORDER)
                .activeField(CUSTOM_FIELD_DEFINITION.IS_ACTIVE)
                .storageField(storageField)
                .build();
    }

    private static RouteAction<TableField<?, ?>, TableRecord<?>> pipelineAction(
            String label, LucideIcon icon, ButtonVariant variant, Consumer<Integer> action,
            com.vaadin.flow.function.SerializablePredicate<TableRecord<?>> visibleWhen) {
        return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .componentFactory(() -> {
                    Button button = new Button(icon.create());
                    button.setText(button.getTranslation(label));
                    button.addThemeVariants(variant);
                    return button;
                })
                .visibleWhen(visibleWhen)
                .handler(context -> {
                    action.accept(context.getFirstSelectedEntity().get(PIPELINE.ID));
                    context.refreshCallback().run();
                })
                .build();
    }
}
