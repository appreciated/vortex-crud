package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.core.config.model.I18nValidator;
import java.util.function.Consumer;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.security.CurrentUser;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import org.jooq.UpdatableRecord;
import org.jooq.Condition;
import java.util.function.Supplier;
import com.github.appreciated.vortex_crud.demo.devplatform.security.RepositoryAccess;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection.ListCollectionFactory;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.IssueState;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.PipelineStatus;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.Priority;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState;
import com.github.appreciated.vortex_crud.demo.devplatform.enums.RepositoryVisibility;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.*;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import com.github.appreciated.vortex_crud.demo.devplatform.service.PullRequests;
import com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline.PipelineExecutionService;
import com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline.PipelineWorkflow;
import com.github.appreciated.vortex_crud.demo.devplatform.view.DashboardView;
import com.github.appreciated.vortex_crud.demo.devplatform.view.EnableUserDialog;
import com.github.appreciated.vortex_crud.demo.devplatform.view.OrganizationDetailView;
import com.github.appreciated.vortex_crud.demo.devplatform.view.PullRequestView;
import com.github.appreciated.vortex_crud.demo.devplatform.view.RepositoryDetailViewFactory;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.security.core.view.ApiKeysView;
import com.github.appreciated.vortex_crud.jooq.service.JooqManyToMany;
import com.github.appreciated.vortex_crud.jooq.service.JooqOneToMany;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqWorkflowDataStore;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.*;
import com.github.appreciated.vortex_crud.security.core.strategy.ClassBasedRoleResolutionStrategy;
import com.github.appreciated.vortex_crud.security.core.strategy.JoinTableRoleResolutionStrategy;
import com.github.appreciated.vortex_crud.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.security.core.view.SignUpView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import io.github.dr0idbot.vlucide.LucideIcon;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

import static com.github.appreciated.vortex_crud.demo.devplatform.security.RepositoryAccess.inVisibleRepository;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.max;

@Service
public class DevPlatformConfiguration implements VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;
    private final GitService gitService;
    private final PipelineExecutionService pipelineExecutionService;
    private final VortexCrudTransactions transactions;
    private final CurrentUser currentUser;
    private final boolean keycloakLogin;
    private final String cloneAddress;
    private final boolean s3Enabled;
    private final String s3Endpoint;
    private final String s3Region;
    private final String s3AccessKey;
    private final String s3SecretKey;
    private final String s3Bucket;

    public DevPlatformConfiguration(
            DSLContext dsl,
            GitService gitService,
            PipelineExecutionService pipelineExecutionService,
            VortexCrudTransactions transactions,
            CurrentUser currentUser,
            Environment environment,
            @Value("${devplatform.s3.enabled:false}") boolean s3Enabled,
            @Value("${devplatform.s3.endpoint:http://localhost:9000}") String s3Endpoint,
            @Value("${devplatform.s3.region:us-east-1}") String s3Region,
            @Value("${devplatform.s3.access-key:vortexadmin}") String s3AccessKey,
            @Value("${devplatform.s3.secret-key:vortexsecret}") String s3SecretKey,
            @Value("${devplatform.s3.bucket:vortex-releases}") String s3Bucket) {
        this.dsl = dsl;
        this.gitService = gitService;
        this.pipelineExecutionService = pipelineExecutionService;
        this.transactions = transactions;
        this.currentUser = currentUser;
        this.keycloakLogin = environment.matchesProfiles("keycloak");
        this.cloneAddress = environment.getProperty("devplatform.ssh.enabled", Boolean.class, false)
                ? "ssh://git@localhost:" + environment.getProperty("devplatform.ssh.port", "2222") + "/" : null;
        this.s3Enabled = s3Enabled;
        this.s3Endpoint = s3Endpoint;
        this.s3Region = s3Region;
        this.s3AccessKey = s3AccessKey;
        this.s3SecretKey = s3SecretKey;
        this.s3Bucket = s3Bucket;
    }

    private com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider createReleaseAssetResourceProvider() {
        if (s3Enabled) {
            return new com.github.appreciated.vortex_crud.demo.devplatform.service.S3ResourceProvider(
                    s3Endpoint, s3Region, s3AccessKey, s3SecretKey, s3Bucket, "releases");
        }
        return new com.github.appreciated.vortex_crud.core.file_provider.LocalFileResourceProvider("uploads/releases");
    }

    @Override
    public com.github.appreciated.vortex_crud.core.config.model.Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        // Data Stores
        JooqDataStore<UsersRecord> usersStore = new JooqDataStore<>(USERS.getRecordType(), dsl, DataStoreHooks.<UsersRecord>builder()
                .beforeUpdate(user -> {
                    if (Boolean.TRUE.equals(user.getDisabled()) && user.getId().equals(currentUser.id())) {
                        throw HookValidationException.forFieldKey(USERS.DISABLED, "route.users.errors.disable-self");
                    }
                })
                .build());
        JooqDataStore<RolesRecord> rolesStore = new JooqDataStore<>(ROLES.getRecordType(), dsl);
        JooqDataStore<UserRolesRecord> userRolesStore = new JooqDataStore<>(USER_ROLES.getRecordType(), dsl);
        JooqDataStore<NotificationRecord> notificationStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        JooqDataStore<RepositoryRecord> repositoryStore = new JooqDataStore<>(REPOSITORY.getRecordType(), dsl,
                DataStoreHooks.<RepositoryRecord>builder().beforeCreate(this::completeNewRepository)
                .afterCreate(repository -> gitService.initBareRepository(repository.getId(), repository.getDefaultBranch())).build(), RepositoryAccess::visibleRepositories);
        JooqDataStore<RepositoryStarRecord> repositoryStarStore = new JooqDataStore<>(REPOSITORY_STAR.getRecordType(), dsl);
        JooqDataStore<WikiPageRecord> wikiPageStore = visible(WIKI_PAGE.getRecordType(), () -> inVisibleRepository(WIKI_PAGE.REPOSITORY_ID));
        JooqDataStore<GitCommitRecord> gitCommitStore = visible(GIT_COMMIT.getRecordType(), () -> inVisibleRepository(GIT_COMMIT.REPOSITORY_ID));
        JooqDataStore<GitBranchRecord> gitBranchStore = visible(GIT_BRANCH.getRecordType(), () -> inVisibleRepository(GIT_BRANCH.REPOSITORY_ID));

        // Notification Hooks
        DataStoreHooks<IssueRecord> issueHooks = DataStoreHooks.<IssueRecord>builder()
                .beforeCreate(this::completeNewIssue)
                .beforeCreate(this::requireMilestoneOfItsRepository)
                .beforeUpdate(this::requireMilestoneOfItsRepository)
                .afterCreate(record -> {
                    try {
                        String title = record.get(ISSUE.TITLE);
                        Integer repoId = record.get(ISSUE.REPOSITORY_ID);
                        Integer assigneeId = record.get(ISSUE.ASSIGNEE_ID);
                        var repo = dsl.selectFrom(REPOSITORY).where(REPOSITORY.ID.eq(repoId)).fetchOne();
                        if (repo != null) {
                            if (assigneeId != null) {
                                var notif = dsl.newRecord(NOTIFICATION);
                                notif.setUserId(assigneeId);
                                notif.setMessage("notification.issue-assigned");
                                notif.setMessageParameters(NotificationParameters.of(title, repo.getName()));
                                notif.setIsRead(0);
                                notif.setCreatedAt(LocalDateTime.now());
                                notif.store();
                            }
                            Integer ownerId = repo.getOwnerId();
                            if (ownerId != null && !ownerId.equals(assigneeId)) {
                                var notif = dsl.newRecord(NOTIFICATION);
                                notif.setUserId(ownerId);
                                notif.setMessage("notification.issue-created");
                                notif.setMessageParameters(NotificationParameters.of(title, repo.getName()));
                                notif.setIsRead(0);
                                notif.setCreatedAt(LocalDateTime.now());
                                notif.store();
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .build();

        var pullRequests = new PullRequests(dsl, gitService, currentUser);
        DataStoreHooks<PullRequestRecord> prHooks = DataStoreHooks.<PullRequestRecord>builder()
                .beforeCreate(pullRequest -> {
                    completeNewPullRequest(pullRequest);
                    pullRequests.requireBranches(pullRequest);
                })
                .beforeCreate(this::requireMilestoneOfItsRepository)
                .beforeUpdate(this::requireMilestoneOfItsRepository)
                .afterCreate(record -> {
                    try {
                        String title = record.get(PULL_REQUEST.TITLE);
                        Integer repoId = record.get(PULL_REQUEST.REPOSITORY_ID);
                        Integer assigneeId = record.get(PULL_REQUEST.ASSIGNEE_ID);
                        var repo = dsl.selectFrom(REPOSITORY).where(REPOSITORY.ID.eq(repoId)).fetchOne();
                        if (repo != null) {
                            if (assigneeId != null) {
                                var notif = dsl.newRecord(NOTIFICATION);
                                notif.setUserId(assigneeId);
                                notif.setMessage("notification.pull-request-assigned");
                                notif.setMessageParameters(NotificationParameters.of(title, repo.getName()));
                                notif.setIsRead(0);
                                notif.setCreatedAt(LocalDateTime.now());
                                notif.store();
                            }
                            Integer ownerId = repo.getOwnerId();
                            if (ownerId != null && !ownerId.equals(assigneeId)) {
                                var notif = dsl.newRecord(NOTIFICATION);
                                notif.setUserId(ownerId);
                                notif.setMessage("notification.pull-request-created");
                                notif.setMessageParameters(NotificationParameters.of(title, repo.getName()));
                                notif.setIsRead(0);
                                notif.setCreatedAt(LocalDateTime.now());
                                notif.store();
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .build();

        var issueStore = JooqWorkflowDataStore.of(new JooqDataStore<>(ISSUE.getRecordType(), dsl, issueHooks, () -> inVisibleRepository(ISSUE.REPOSITORY_ID)), ISSUE.STATE,
                StateWorkflow.<IssueState, IssueRecord>builder()
                        .transition(IssueState.OPEN, IssueState.IN_PROGRESS)
                        .transition(IssueState.OPEN, IssueState.CLOSED)
                        .transition(IssueState.IN_PROGRESS, IssueState.OPEN)
                        .transition(IssueState.IN_PROGRESS, IssueState.CLOSED)
                        .transition(IssueState.CLOSED, IssueState.OPEN)
                        .build(), transactions);
        var pullRequestStore = pullRequests.guard(new JooqDataStore<>(PULL_REQUEST.getRecordType(), dsl, prHooks, () -> inVisibleRepository(PULL_REQUEST.REPOSITORY_ID)), transactions);
        var reviewStore = pullRequests.reviews();
        JooqDataStore<OrganizationRecord> organizationStore = new JooqDataStore<>(ORGANIZATION.getRecordType(), dsl);
        JooqDataStore<MilestoneRecord> milestoneStore = visible(MILESTONE.getRecordType(), () -> inVisibleRepository(MILESTONE.REPOSITORY_ID));
        JooqDataStore<LabelRecord> labelStore = visible(LABEL.getRecordType(), () -> inVisibleRepository(LABEL.REPOSITORY_ID));
        JooqDataStore<IssueLabelRecord> issueLabelStore = visible(ISSUE_LABEL.getRecordType(), () -> inVisibleRepository(ISSUE_LABEL.ISSUE_ID, ISSUE.ID, ISSUE.REPOSITORY_ID));
        JooqDataStore<PullRequestLabelRecord> pullRequestLabelStore = visible(PULL_REQUEST_LABEL.getRecordType(), () -> inVisibleRepository(PULL_REQUEST_LABEL.PULL_REQUEST_ID, PULL_REQUEST.ID, PULL_REQUEST.REPOSITORY_ID));
        JooqDataStore<OrganizationMemberRecord> organizationMemberStore = new JooqDataStore<>(ORGANIZATION_MEMBER.getRecordType(), dsl);
        JooqDataStore<RepositoryCollaboratorRecord> repositoryCollaboratorStore = visible(REPOSITORY_COLLABORATOR.getRecordType(), () -> inVisibleRepository(REPOSITORY_COLLABORATOR.REPOSITORY_ID));
        JooqDataStore<CustomFieldDefinitionRecord> customFieldDefinitionStore = new JooqDataStore<>(CUSTOM_FIELD_DEFINITION.getRecordType(), dsl);
        JooqDataStore<ReleaseRecord> releaseStore = visible(RELEASE.getRecordType(), () -> inVisibleRepository(RELEASE.REPOSITORY_ID));
        JooqDataStore<ReleaseAssetRecord> releaseAssetStore = visible(RELEASE_ASSET.getRecordType(), () -> inVisibleRepository(RELEASE_ASSET.RELEASE_ID, RELEASE.ID, RELEASE.REPOSITORY_ID));
        DataStoreHooks<PipelineRecord> pipelineHooks = DataStoreHooks.<PipelineRecord>builder()
                .beforeCreate(record -> {
                    if (record.getDefinitionYaml() != null && !record.getDefinitionYaml().isBlank()) {
                        com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline.WoodpeckerPipelineParser.parse(record.getDefinitionYaml());
                    }
                    if (record.getStatus() == null) {
                        record.setStatus(PipelineStatus.PENDING);
                    }
                })
                .beforeUpdate(record -> {
                    if (record.getDefinitionYaml() != null && !record.getDefinitionYaml().isBlank()) {
                        com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline.WoodpeckerPipelineParser.parse(record.getDefinitionYaml());
                    }
                })
                .afterCreate(record -> {
                    if (record.getDefinitionYaml() != null && !record.getDefinitionYaml().isBlank()) {
                        pipelineExecutionService.syncJobsFromYaml(record);
                    }
                })
                .build();
        JooqDataStore<PipelineJobRecord> pipelineJobStore = visible(PIPELINE_JOB.getRecordType(), () -> inVisibleRepository(PIPELINE_JOB.PIPELINE_ID, PIPELINE.ID, PIPELINE.REPOSITORY_ID));
        var pipelineStore = PipelineWorkflow.guard(new JooqDataStore<>(PIPELINE.getRecordType(), dsl, pipelineHooks, () -> inVisibleRepository(PIPELINE.REPOSITORY_ID)),
                pipelineJobStore, notificationStore, transactions);
        JooqDataStore<PipelineSecretRecord> pipelineSecretStore = visible(PIPELINE_SECRET.getRecordType(), () -> inVisibleRepository(PIPELINE_SECRET.REPOSITORY_ID));

        DataStoreHooks<UserSshKeyRecord> sshKeyHooks = DataStoreHooks.<UserSshKeyRecord>builder()
                .beforeCreate(record -> {
                    record.setUserId(currentUser.id());
                    validateAndFingerprintSshKey(record);
                })
                .beforeUpdate(record -> validateAndFingerprintSshKey(record))
                .build();
        JooqDataStore<UserSshKeyRecord> userSshKeyStore = new JooqDataStore<>(USER_SSH_KEY.getRecordType(), dsl, sshKeyHooks, RepositoryAccess::ownSshKeys);

        // Configs
        var usersConfig = JooqDataStoreConfig.of(USERS)
                .dataStoreInstance(usersStore)
                .fields(Map.of(
                        USERS.ID, JooqNumericIdField.builder().build(),
                        USERS.USERNAME, JooqEmailField.builder().required(true).build(),
                        USERS.PASSWORD_HASH, JooqPasswordField.builder().required(true).validators(List.of(I18nValidator.maxLength(72))).build(),
                        USERS.CREATED_AT, JooqDateTimePickerField.builder().build(),
                        USERS.DISABLED, JooqCheckboxField.builder().build()))
                .build();

        var userSshKeyConfig = JooqDataStoreConfig.of(USER_SSH_KEY)
                .dataStoreInstance(userSshKeyStore)
                .fields(Map.of(
                        USER_SSH_KEY.ID, JooqNumericIdField.builder().build(),
                        USER_SSH_KEY.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(USER_SSH_KEY.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).required(true).build(),
                        USER_SSH_KEY.TITLE, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build(),
                        USER_SSH_KEY.PUBLIC_KEY, JooqTextAreaField.builder().required(true).build(),
                        USER_SSH_KEY.FINGERPRINT, JooqTextField.builder().build(),
                        USER_SSH_KEY.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        JooqDataStore<UserApiKeyRecord> userApiKeyStore = new JooqDataStore<>(USER_API_KEY.getRecordType(), dsl);
        var userApiKeyConfig = JooqDataStoreConfig.of(USER_API_KEY)
                .dataStoreInstance(userApiKeyStore)
                .fields(Map.of(
                        USER_API_KEY.ID, JooqNumericIdField.builder().build(),
                        USER_API_KEY.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(USER_API_KEY.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).required(true).build(),
                        USER_API_KEY.TITLE, JooqTextField.builder().required(true).build(),
                        USER_API_KEY.KEY_HASH, JooqPasswordField.builder().build(),
                        USER_API_KEY.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var pipelineConfig = JooqDataStoreConfig.of(PIPELINE)
                .dataStoreInstance(pipelineStore)
                .fields(Map.ofEntries(
                        Map.entry(PIPELINE.ID, JooqNumericIdField.builder().build()),
                        Map.entry(PIPELINE.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(PIPELINE.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).required(true).build()),
                        Map.entry(PIPELINE.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build()),
                        Map.entry(PIPELINE.TRIGGER_BRANCH, JooqTextField.builder().build()),
                        Map.entry(PIPELINE.COMMIT_HASH, JooqTextField.builder().build()),
                        Map.entry(PIPELINE.STATUS, JooqSelectField.builder().values("pipeline-status").build()),
                        Map.entry(PIPELINE.TRIGGERED_BY, JooqReferenceField.builder().dataStore(usersStore).field(PIPELINE.TRIGGERED_BY).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(PIPELINE.DEFINITION_YAML, JooqTextAreaField.builder().build()),
                        Map.entry(PIPELINE.STARTED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PIPELINE.FINISHED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PIPELINE.CREATED_AT, JooqDateTimePickerField.builder().build())))
                .build();

        var pipelineJobConfig = JooqDataStoreConfig.of(PIPELINE_JOB)
                .dataStoreInstance(pipelineJobStore)
                .fields(Map.ofEntries(
                        Map.entry(PIPELINE_JOB.ID, JooqNumericIdField.builder().build()),
                        Map.entry(PIPELINE_JOB.PIPELINE_ID, JooqReferenceField.builder().dataStore(pipelineStore).field(PIPELINE_JOB.PIPELINE_ID).searchField(PIPELINE.NAME).children(List.of(PIPELINE.NAME)).build()),
                        Map.entry(PIPELINE_JOB.STEP_ORDER, JooqIntegerField.builder().required(true).build()),
                        Map.entry(PIPELINE_JOB.STAGE, JooqTextField.builder().required(true).build()),
                        Map.entry(PIPELINE_JOB.NAME, JooqTextField.builder().required(true).build()),
                        Map.entry(PIPELINE_JOB.CONTAINER_IMAGE, JooqTextField.builder().build()),
                        Map.entry(PIPELINE_JOB.COMMAND, JooqTextAreaField.builder().required(true).build()),
                        Map.entry(PIPELINE_JOB.STATUS, JooqSelectField.builder().values("pipeline-status").build()),
                        Map.entry(PIPELINE_JOB.EXIT_CODE, JooqIntegerField.builder().build()),
                        Map.entry(PIPELINE_JOB.DURATION_MS, JooqIntegerField.builder().build()),
                        Map.entry(PIPELINE_JOB.LOG_OUTPUT, JooqTextAreaField.builder().build()),
                        Map.entry(PIPELINE_JOB.STARTED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PIPELINE_JOB.FINISHED_AT, JooqDateTimePickerField.builder().build())))
                .build();

        var pipelineSecretConfig = JooqDataStoreConfig.of(PIPELINE_SECRET)
                .dataStoreInstance(pipelineSecretStore)
                .fields(Map.of(
                        PIPELINE_SECRET.ID, JooqNumericIdField.builder().build(),
                        PIPELINE_SECRET.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(PIPELINE_SECRET.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).required(true).build(),
                        PIPELINE_SECRET.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(128))).build(),
                        PIPELINE_SECRET.SECRET_VALUE, JooqPasswordField.builder().required(true).build(),
                        PIPELINE_SECRET.DESCRIPTION, JooqTextAreaField.builder().build(),
                        PIPELINE_SECRET.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var notificationConfig = JooqDataStoreConfig.of(NOTIFICATION)
                .dataStoreInstance(notificationStore)
                .fields(Map.of(
                        NOTIFICATION.ID, JooqNumericIdField.builder().build(),
                        NOTIFICATION.MESSAGE, JooqTextField.builder().build(),
                        NOTIFICATION.MESSAGE_PARAMETERS, JooqTextAreaField.builder().build(),
                        NOTIFICATION.LINK, JooqTextField.builder().build(),
                        NOTIFICATION.IS_READ, JooqSelectField.builder().values("yes-no").build(),
                        NOTIFICATION.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var wikiPageConfig = JooqDataStoreConfig.of(WIKI_PAGE)
                .dataStoreInstance(wikiPageStore)
                .fields(Map.of(
                        WIKI_PAGE.ID, JooqNumericIdField.builder().build(),
                        WIKI_PAGE.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(WIKI_PAGE.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build(),
                        WIKI_PAGE.TITLE, JooqTextField.builder().required(true).build(),
                        WIKI_PAGE.CONTENT, JooqMarkDownField.builder().build(),
                        WIKI_PAGE.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var gitCommitConfig = JooqDataStoreConfig.of(GIT_COMMIT)
                .dataStoreInstance(gitCommitStore)
                .fields(Map.of(
                        GIT_COMMIT.ID, JooqNumericIdField.builder().build(),
                        GIT_COMMIT.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(GIT_COMMIT.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build(),
                        GIT_COMMIT.HASH, JooqTextField.builder().build(),
                        GIT_COMMIT.MESSAGE, JooqTextAreaField.builder().build(),
                        GIT_COMMIT.AUTHOR_NAME, JooqTextField.builder().build(),
                        GIT_COMMIT.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var gitBranchConfig = JooqDataStoreConfig.of(GIT_BRANCH)
                .dataStoreInstance(gitBranchStore)
                .fields(Map.of(
                        GIT_BRANCH.ID, JooqNumericIdField.builder().build(),
                        GIT_BRANCH.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(GIT_BRANCH.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build(),
                        GIT_BRANCH.NAME, JooqTextField.builder().build(),
                        GIT_BRANCH.HEAD_COMMIT_ID, JooqReferenceField.builder().dataStore(gitCommitStore).field(GIT_BRANCH.HEAD_COMMIT_ID).searchField(GIT_COMMIT.HASH).children(List.of(GIT_COMMIT.HASH)).build()))
                .build();

        var organizationMemberConfig = JooqDataStoreConfig.of(ORGANIZATION_MEMBER)
                .dataStoreInstance(organizationMemberStore)
                .fields(Map.of(
                        ORGANIZATION_MEMBER.ID, JooqNumericIdField.builder().build(),
                        ORGANIZATION_MEMBER.ORGANIZATION_ID, JooqReferenceField.builder().dataStore(organizationStore).field(ORGANIZATION_MEMBER.ORGANIZATION_ID).searchField(ORGANIZATION.NAME).children(List.of(ORGANIZATION.NAME)).build(),
                        ORGANIZATION_MEMBER.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(ORGANIZATION_MEMBER.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        ORGANIZATION_MEMBER.ROLE, JooqSelectField.builder().values("organization-roles").build(),
                        ORGANIZATION_MEMBER.JOINED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var repositoryCollaboratorConfig = JooqDataStoreConfig.of(REPOSITORY_COLLABORATOR)
                .dataStoreInstance(repositoryCollaboratorStore)
                .fields(Map.of(
                        REPOSITORY_COLLABORATOR.ID, JooqNumericIdField.builder().build(),
                        REPOSITORY_COLLABORATOR.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(REPOSITORY_COLLABORATOR.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build(),
                        REPOSITORY_COLLABORATOR.USER_ID, JooqReferenceField.builder().dataStore(usersStore).field(REPOSITORY_COLLABORATOR.USER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        REPOSITORY_COLLABORATOR.PERMISSION, JooqSelectField.builder().values("repository-permissions").build(),
                        REPOSITORY_COLLABORATOR.INVITED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var organizationConfig = JooqDataStoreConfig.of(ORGANIZATION)
                .dataStoreInstance(organizationStore)
                .fields(Map.of(
                        ORGANIZATION.ID, JooqNumericIdField.builder().build(),
                        ORGANIZATION.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build(),
                        ORGANIZATION.DISPLAY_NAME, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(100))).build(),
                        ORGANIZATION.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(1000))).build(),
                        ORGANIZATION.WEBSITE, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(255))).build(),
                        ORGANIZATION.CREATED_AT, JooqDateTimePickerField.builder().build(),
                        ORGANIZATION.IS_ACTIVE, JooqCheckboxField.builder().build(),
                        ORGANIZATION.CUSTOM_FIELDS, JooqTextAreaField.builder().build()))
                .build();

        var repositoryConfig = JooqDataStoreConfig.of(REPOSITORY)
                .dataStoreInstance(repositoryStore)
                .fields(Map.ofEntries(
                        Map.entry(REPOSITORY.ID, JooqNumericIdField.builder().build()),
                        Map.entry(REPOSITORY.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(REPOSITORY.SLUG, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100),
                                new I18nValidator<String>(value -> value.matches("[a-z0-9][a-z0-9._-]*"), "route.repositories.errors.slug"))).build()),
                        Map.entry(REPOSITORY.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(2000))).build()),
                        Map.entry(REPOSITORY.OWNER_ID, JooqReferenceField.builder().dataStore(usersStore).field(REPOSITORY.OWNER_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(REPOSITORY.ORGANIZATION_ID, JooqReferenceField.builder().dataStore(organizationStore).field(REPOSITORY.ORGANIZATION_ID).searchField(ORGANIZATION.NAME).children(List.of(ORGANIZATION.NAME)).build()),
                        Map.entry(REPOSITORY.VISIBILITY, JooqSelectField.builder().values("repository-visibility").build()),
                        Map.entry(REPOSITORY.DEFAULT_BRANCH, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(REPOSITORY.IS_ARCHIVED, JooqCheckboxField.builder().build()),
                        Map.entry(REPOSITORY.STAR_COUNT, JooqIntegerField.builder().build()),
                        Map.entry(REPOSITORY.FORK_COUNT, JooqIntegerField.builder().build()),
                        Map.entry(REPOSITORY.LANGUAGE, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(50))).build()),
                        Map.entry(REPOSITORY.TOPICS, JooqTextAreaField.builder().build()),
                        Map.entry(REPOSITORY.README_CONTENT, JooqMarkDownField.builder().build()),
                        Map.entry(REPOSITORY.CREATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(REPOSITORY.UPDATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(REPOSITORY.CUSTOM_FIELDS, JooqTextAreaField.builder().build())))
                .build();

        var milestoneConfig = JooqDataStoreConfig.of(MILESTONE)
                .dataStoreInstance(milestoneStore)
                .fields(Map.of(
                        MILESTONE.ID, JooqNumericIdField.builder().build(),
                        MILESTONE.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(MILESTONE.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build(),
                        MILESTONE.TITLE, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build(),
                        MILESTONE.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(1000))).build(),
                        MILESTONE.STATE, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(20))).build(),
                        MILESTONE.DUE_DATE, JooqDateField.builder().build(),
                        MILESTONE.CREATED_AT, JooqDateTimePickerField.builder().build(),
                        MILESTONE.CLOSED_AT, JooqDateTimePickerField.builder().build(),
                        MILESTONE.CUSTOM_FIELDS, JooqTextAreaField.builder().build()))
                .build();

        var issueConfig = JooqDataStoreConfig.of(ISSUE)
                .dataStoreInstance(issueStore)
                .fields(Map.ofEntries(
                        Map.entry(ISSUE.ID, JooqNumericIdField.builder().build()),
                        Map.entry(ISSUE.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(ISSUE.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build()),
                        Map.entry(ISSUE.ISSUE_NUMBER, JooqIntegerField.builder().required(true).build()),
                        Map.entry(ISSUE.TITLE, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(300))).build()),
                        Map.entry(ISSUE.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(5000))).build()),
                        Map.entry(ISSUE.STATE, JooqSelectField.builder().values("issue-state").build()),
                        Map.entry(ISSUE.ISSUE_TYPE, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(50))).build()),
                        Map.entry(ISSUE.PRIORITY, JooqSelectField.builder().values("priority").build()),
                        Map.entry(ISSUE.AUTHOR_ID, JooqReferenceField.builder().dataStore(usersStore).field(ISSUE.AUTHOR_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(ISSUE.ASSIGNEE_ID, JooqReferenceField.builder().dataStore(usersStore).field(ISSUE.ASSIGNEE_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(ISSUE.MILESTONE_ID, JooqReferenceField.builder().dataStore(milestoneStore).field(ISSUE.MILESTONE_ID).searchField(MILESTONE.TITLE).children(List.of(MILESTONE.TITLE)).dependsOn(ISSUE.REPOSITORY_ID).matching(MILESTONE.REPOSITORY_ID).build()),
                        Map.entry(ISSUE.CLOSED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(ISSUE.CREATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(ISSUE.UPDATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(ISSUE.CUSTOM_FIELDS, JooqTextAreaField.builder().build())))
                .build();

        var pullRequestConfig = JooqDataStoreConfig.of(PULL_REQUEST)
                .dataStoreInstance(pullRequestStore)
                .fields(Map.ofEntries(
                        Map.entry(PULL_REQUEST.ID, JooqNumericIdField.builder().build()),
                        Map.entry(PULL_REQUEST.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(PULL_REQUEST.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build()),
                        Map.entry(PULL_REQUEST.PR_NUMBER, JooqIntegerField.builder().required(true).build()),
                        Map.entry(PULL_REQUEST.TITLE, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(300))).build()),
                        Map.entry(PULL_REQUEST.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(5000))).build()),
                        Map.entry(PULL_REQUEST.STATE, JooqSelectField.builder().values("pull-request-state").build()),
                        Map.entry(PULL_REQUEST.SOURCE_BRANCH, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build()),
                        Map.entry(PULL_REQUEST.TARGET_BRANCH, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build()),
                        Map.entry(PULL_REQUEST.AUTHOR_ID, JooqReferenceField.builder().dataStore(usersStore).field(PULL_REQUEST.AUTHOR_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(PULL_REQUEST.ASSIGNEE_ID, JooqReferenceField.builder().dataStore(usersStore).field(PULL_REQUEST.ASSIGNEE_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(PULL_REQUEST.MILESTONE_ID, JooqReferenceField.builder().dataStore(milestoneStore).field(PULL_REQUEST.MILESTONE_ID).searchField(MILESTONE.TITLE).children(List.of(MILESTONE.TITLE)).dependsOn(PULL_REQUEST.REPOSITORY_ID).matching(MILESTONE.REPOSITORY_ID).build()),
                        Map.entry(PULL_REQUEST.IS_DRAFT, JooqSelectField.builder().values("yes-no").build()),
                        Map.entry(PULL_REQUEST.MERGED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PULL_REQUEST.CLOSED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PULL_REQUEST.CREATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PULL_REQUEST.UPDATED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(PULL_REQUEST.CUSTOM_FIELDS, JooqTextAreaField.builder().build())))
                .build();

        var labelConfig = JooqDataStoreConfig.of(LABEL)
                .dataStoreInstance(labelStore)
                .fields(Map.of(
                        LABEL.ID, JooqNumericIdField.builder().build(),
                        LABEL.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(LABEL.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build(),
                        LABEL.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(50))).build(),
                        LABEL.COLOR, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(20))).build(),
                        LABEL.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(I18nValidator.maxLength(500))).build(),
                        LABEL.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var customFieldDefinitionConfig = JooqDataStoreConfig.of(CUSTOM_FIELD_DEFINITION)
                .dataStoreInstance(customFieldDefinitionStore)
                .fields(Map.ofEntries(
                        Map.entry(CUSTOM_FIELD_DEFINITION.ID, JooqNumericIdField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, JooqSelectField.builder().required(true).values("custom-field-entity-types").build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, JooqSelectField.builder().required(true).values("custom-field-types").build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.FIELD_ORDER, JooqIntegerField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.IS_REQUIRED, JooqCheckboxField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.OPTIONS, JooqTextAreaField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.DESCRIPTION, JooqTextAreaField.builder().build()),
                        Map.entry(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, JooqCheckboxField.builder().build())))
                .build();

        var releaseAssetConfig = JooqDataStoreConfig.of(RELEASE_ASSET)
                .dataStoreInstance(releaseAssetStore)
                .fields(Map.of(
                        RELEASE_ASSET.ID, JooqNumericIdField.builder().build(),
                        RELEASE_ASSET.RELEASE_ID, JooqReferenceField.builder().dataStore(releaseStore).field(RELEASE_ASSET.RELEASE_ID).searchField(RELEASE.NAME).children(List.of(RELEASE.NAME)).build(),
                        RELEASE_ASSET.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(255))).build(),
                        RELEASE_ASSET.FILE_PATH, JooqFileField.builder().resourceProvider(createReleaseAssetResourceProvider()).build(),
                        RELEASE_ASSET.DOWNLOAD_COUNT, JooqIntegerField.builder().build(),
                        RELEASE_ASSET.UPLOADED_AT, JooqDateTimePickerField.builder().build()))
                .build();

        var releaseConfig = JooqDataStoreConfig.of(RELEASE)
                .dataStoreInstance(releaseStore)
                .fields(Map.ofEntries(
                        Map.entry(RELEASE.ID, JooqNumericIdField.builder().build()),
                        Map.entry(RELEASE.REPOSITORY_ID, JooqReferenceField.builder().dataStore(repositoryStore).field(RELEASE.REPOSITORY_ID).searchField(REPOSITORY.NAME).children(List.of(REPOSITORY.NAME)).build()),
                        Map.entry(RELEASE.TAG_NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(RELEASE.NAME, JooqTextField.builder().required(true).validators(List.of(I18nValidator.maxLength(200))).build()),
                        Map.entry(RELEASE.BODY, JooqMarkDownField.builder().build()),
                        Map.entry(RELEASE.TARGET_BRANCH, JooqTextField.builder().validators(List.of(I18nValidator.maxLength(100))).build()),
                        Map.entry(RELEASE.IS_DRAFT, JooqCheckboxField.builder().build()),
                        Map.entry(RELEASE.IS_PRERELEASE, JooqCheckboxField.builder().build()),
                        Map.entry(RELEASE.AUTHOR_ID, JooqReferenceField.builder().dataStore(usersStore).field(RELEASE.AUTHOR_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build()),
                        Map.entry(RELEASE.PUBLISHED_AT, JooqDateTimePickerField.builder().build()),
                        Map.entry(RELEASE.CREATED_AT, JooqDateTimePickerField.builder().build())))
                .build();

        var issueCommentConfig = commentConfig("issue", usersStore);
        var pullRequestCommentConfig = commentConfig("pull_request", usersStore);

        var issueLabelConfig = JooqDataStoreConfig.of(ISSUE_LABEL)
                .dataStoreInstance(issueLabelStore)
                .fields(Map.of(
                        ISSUE_LABEL.ID, JooqNumericIdField.builder().build(),
                        ISSUE_LABEL.ISSUE_ID, JooqReferenceField.builder().dataStore(issueStore).field(ISSUE_LABEL.ISSUE_ID).searchField(ISSUE.TITLE).children(List.of(ISSUE.TITLE)).build(),
                        ISSUE_LABEL.LABEL_ID, JooqReferenceField.builder().dataStore(labelStore).field(ISSUE_LABEL.LABEL_ID).searchField(LABEL.NAME).children(List.of(LABEL.NAME)).build()))
                .build();

        var pullRequestLabelConfig = JooqDataStoreConfig.of(PULL_REQUEST_LABEL)
                .dataStoreInstance(pullRequestLabelStore)
                .fields(Map.of(
                        PULL_REQUEST_LABEL.ID, JooqNumericIdField.builder().build(),
                        PULL_REQUEST_LABEL.PULL_REQUEST_ID, JooqReferenceField.builder().dataStore(pullRequestStore).field(PULL_REQUEST_LABEL.PULL_REQUEST_ID).searchField(PULL_REQUEST.TITLE).children(List.of(PULL_REQUEST.TITLE)).build(),
                        PULL_REQUEST_LABEL.LABEL_ID, JooqReferenceField.builder().dataStore(labelStore).field(PULL_REQUEST_LABEL.LABEL_ID).searchField(LABEL.NAME).children(List.of(LABEL.NAME)).build()))
                .build();

        // Label Form Configuration
        var labelForm = JooqFormRoute.builder()
                .titleField(LABEL.NAME)
                .fields(List.of(
                        JooqFormElement.of(LABEL.NAME, "route.labels.labels.name").build(),
                        JooqFormElement.of(LABEL.COLOR, "route.labels.labels.color").build(),
                        JooqFormElement.of(LABEL.DESCRIPTION, "route.labels.labels.description").build()))
                .build();

        // Issue Form Configuration
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> issueForm = JooqFormRoute.builder()
                .titleField(ISSUE.TITLE)
                .fields(List.of(
                        JooqFormElement.of(ISSUE.TITLE, "route.issues.labels.title").build(),
                        JooqFormElement.of(ISSUE.REPOSITORY_ID, "route.issues.labels.repository").build(),
                        JooqFormElement.of(ISSUE.DESCRIPTION, "route.issues.labels.description").build(),
                        JooqFormElement.of(ISSUE.STATE, "route.issues.labels.state").build(),
                        JooqFormElement.of(ISSUE.ISSUE_TYPE, "route.issues.labels.type").build(),
                        JooqFormElement.of(ISSUE.PRIORITY, "route.issues.labels.priority").build(),
                        JooqFormElement.of(ISSUE.ASSIGNEE_ID, "route.issues.labels.assignee").build(),
                        JooqFormElement.of(ISSUE.MILESTONE_ID, "route.issues.labels.milestone").build(),
                        JooqCollection.builder()
                                .field(LABEL.NAME)
                                .label("route.issues.labels.labels")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new ConnectDialogFactory<>())
                                .dataStoreConfig(labelConfig)
                                .manyToMany(new JooqManyToMany(
                                        ISSUE_LABEL.ISSUE_ID,
                                        ISSUE_LABEL.LABEL_ID,
                                        LABEL.ID,
                                        ISSUE_LABEL))
                                .children(List.of(LABEL.NAME, LABEL.COLOR))
                                .emptyMessage("route.issues.labels.labels-empty-message")
                                .titleField(LABEL.NAME)
                                .build(),
                        JooqCollection.builder()
                                .label("route.issues.labels.comments")
                                .field(COMMENT.CONTENT)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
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
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "issue", ISSUE.CUSTOM_FIELDS))
                .build();

        // Pull Request Form Configuration
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> pullRequestForm = JooqFormRoute.builder()
                .titleField(PULL_REQUEST.TITLE)
                .fields(List.of(
                        JooqFormElement.of(PULL_REQUEST.TITLE, "route.pull-requests.labels.title").build(),
                        JooqFormElement.of(PULL_REQUEST.REPOSITORY_ID, "route.pull-requests.labels.repository").build(),
                        JooqFormElement.of(PULL_REQUEST.DESCRIPTION, "route.pull-requests.labels.description").build(),
                        JooqFormElement.of(PULL_REQUEST.STATE, "route.pull-requests.labels.state").build(),
                        JooqFormElement.of(PULL_REQUEST.SOURCE_BRANCH, "route.pull-requests.labels.source_branch").build(),
                        JooqFormElement.of(PULL_REQUEST.TARGET_BRANCH, "route.pull-requests.labels.target_branch").build(),
                        JooqFormElement.of(PULL_REQUEST.ASSIGNEE_ID, "route.pull-requests.labels.assignee").build(),
                        JooqFormElement.of(PULL_REQUEST.IS_DRAFT, "route.pull-requests.labels.is_draft").build(),
                        JooqCollection.builder()
                                .label("route.pull-requests.labels.comments")
                                .field(COMMENT.CONTENT)
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new FormDialogFactory<>())
                                .dataStoreConfig(pullRequestCommentConfig)
                                .oneToMany(new JooqOneToMany(COMMENT.ENTITY_ID))
                                .children(List.of(COMMENT.AUTHOR_ID, COMMENT.CONTENT))
                                .emptyMessage("comments.empty-message")
                                .form(JooqFormRoute.builder()
                                        .titleField(COMMENT.CONTENT)
                                        .editableWhen(comment -> Objects.equals(comment.get(COMMENT.AUTHOR_ID), currentUser.id()))
                                        .fields(List.of(JooqFormElement.of(COMMENT.CONTENT, "comments.comment").build()))
                                        .build())
                                .build(),
                        JooqCollection.builder()
                                .field(LABEL.NAME)
                                .label("route.pull-requests.labels.labels")
                                .listFactory(new ListCollectionFactory<>())
                                .dialogFactory(new ConnectDialogFactory<>())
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

        var pullRequestPage = CustomViewFactoryRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(pullRequestConfig)
                .viewFactory(record -> new PullRequestView((PullRequestRecord) record, dsl, pullRequests, pullRequestStore, reviewStore, pullRequestCommentConfig.dataStoreInstance()))
                .title("route.pull-requests.title")
                .routes(Map.of("edit", pullRequestForm))
                .form(pullRequestForm)
                .build();

        // Repository Form Configuration
        var repositoryForm = JooqFormRoute.builder()
                .iconFactory(LucideIcon.SETTINGS::create)
                .titleField(REPOSITORY.NAME)
                .fields(List.of(
                        JooqFormElement.of(REPOSITORY.NAME, "route.repositories.labels.name").build(),
                        JooqFormElement.of(REPOSITORY.SLUG, "route.repositories.labels.slug").build(),
                        JooqFormElement.of(REPOSITORY.DESCRIPTION, "route.repositories.labels.description").build(),
                        JooqFormElement.of(REPOSITORY.VISIBILITY, "route.repositories.labels.visibility").build(),
                        JooqFormElement.of(REPOSITORY.DEFAULT_BRANCH, "route.repositories.labels.default_branch").build(),
                        JooqFormElement.of(REPOSITORY.LANGUAGE, "route.repositories.labels.language").build(),
                        JooqFormElement.of(REPOSITORY.TOPICS, "route.repositories.labels.topics").build(),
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

        // Organization Form Configuration
        var organizationForm = JooqFormRoute.builder()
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

        // User Form Configuration
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> userForm = JooqFormRoute.builder()
                .titleField(USERS.USERNAME)
                .formLogic((binder, components, entity, context) -> {
                    var user = (UsersRecord) entity;
                    if (Boolean.TRUE.equals(user.getDisabled()) && components.get(USERS.DISABLED) instanceof Checkbox disabled) {
                        disabled.addValueChangeListener(event -> {
                            if (event.isFromClient() && !event.getValue()) {
                                new EnableUserDialog(user.getUsername(), discardCredentials -> {
                                    enableUser(usersStore, user.getId(), discardCredentials);
                                    UI.getCurrent().getPage().reload();
                                }, () -> disabled.setValue(true)).open();
                            }
                        });
                    }
                })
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

        // SSH Key Form Configuration
        var userSshKeyForm = JooqFormRoute.builder()
                .titleField(USER_SSH_KEY.TITLE)
                .fields(List.of(
                        JooqFormElement.of(USER_SSH_KEY.TITLE, "route.ssh-keys.labels.title").build(),
                        JooqFormElement.of(USER_SSH_KEY.PUBLIC_KEY, "route.ssh-keys.labels.public_key").build(),
                        JooqFormElement.of(USER_SSH_KEY.FINGERPRINT, "route.ssh-keys.labels.fingerprint").readOnly(true).build(),
                        JooqFormElement.of(USER_SSH_KEY.CREATED_AT, "route.ssh-keys.labels.created_at").readOnly(true).build()))
                .build();

        // Pipeline Form Configuration
        var pipelineForm = JooqFormRoute.builder()
                .titleField(PIPELINE.NAME)
                .actions(List.of(
                        pipelineAction("route.pipelines.actions.run", LucideIcon.PLAY, ButtonVariant.LUMO_PRIMARY, pipelineExecutionService::executePipeline),
                        pipelineAction("route.pipelines.actions.cancel", LucideIcon.SQUARE, ButtonVariant.LUMO_ERROR, pipelineExecutionService::cancelPipeline)))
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

        // Milestone Form Configuration
        var milestoneForm = JooqFormRoute.builder()
                .titleField(MILESTONE.TITLE)
                .fields(List.of(
                        JooqFormElement.of(MILESTONE.TITLE, "route.milestones.labels.title").build(),
                        JooqFormElement.of(MILESTONE.DESCRIPTION, "route.milestones.labels.description").build(),
                        JooqFormElement.of(MILESTONE.STATE, "route.milestones.labels.state").build(),
                        JooqFormElement.of(MILESTONE.DUE_DATE, "route.milestones.labels.due_date").build()))
                .dynamicFields(dynamicFields(customFieldDefinitionConfig, "milestone", MILESTONE.CUSTOM_FIELDS))
                .build();

        // Custom Field Definition Form Configuration
        var customFieldDefinitionForm = JooqFormRoute.builder()
                .titleField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .fields(List.of(
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, "route.custom-fields.labels.entity_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_NAME, "route.custom-fields.labels.field_name").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, "route.custom-fields.labels.field_label").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, "route.custom-fields.labels.field_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_ORDER, "route.custom-fields.labels.field_order").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_REQUIRED, "route.custom-fields.labels.is_required").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.OPTIONS, "route.custom-fields.labels.options").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.DESCRIPTION, "route.custom-fields.labels.description").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, "route.custom-fields.labels.is_active").build()))
                .build();

        // Release Form Configuration
        var releaseForm = JooqFormRoute.builder()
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

        // Repository Child Routes (project-scoped routes)
        var repositoryIssuesRoute = JooqKanbanRoute.builder()
                .parentRouteName("repositories")
                .parentRouteField(ISSUE.REPOSITORY_ID)
                .dataStoreConfig(issueConfig)
                .iconFactory(LucideIcon.BUG::create)
                .title("route.issues.title")
                .titleField(ISSUE.TITLE)
                .descriptionField(ISSUE.DESCRIPTION)
                .columnField(ISSUE.STATE)
                .searchField(ISSUE.TITLE)
                .writeRoles(List.of("admin", "developer", "contributor"))
                .form(issueForm)
                .build();

        var repositoryPullRequestsRoute = JooqListRoute.builder()
                .parentRouteName("repositories")
                .parentRouteField(PULL_REQUEST.REPOSITORY_ID)
                .dataStoreConfig(pullRequestConfig)
                .iconFactory(LucideIcon.GIT_PULL_REQUEST::create)
                .title("route.pull-requests.title")
                .searchField(PULL_REQUEST.TITLE)
                .columns(List.of(
                        JooqFormElement.of(PULL_REQUEST.TITLE, "route.pull-requests.labels.title").build(),
                        JooqFormElement.of(PULL_REQUEST.STATE, "route.pull-requests.labels.state").build(),
                        JooqFormElement.of(PULL_REQUEST.SOURCE_BRANCH, "route.pull-requests.labels.source_branch").build(),
                        JooqFormElement.of(PULL_REQUEST.TARGET_BRANCH, "route.pull-requests.labels.target_branch").build()))
                .writeRoles(List.of("admin", "developer", "contributor"))
                .form(pullRequestPage)
                .build();

        var repositoryMilestonesRoute = JooqListRoute.builder()
                .parentRouteName("repositories")
                .parentRouteField(MILESTONE.REPOSITORY_ID)
                .dataStoreConfig(milestoneConfig)
                .iconFactory(LucideIcon.FLAG::create)
                .title("route.milestones.title")
                .searchField(MILESTONE.TITLE)
                .columns(List.of(
                        JooqFormElement.of(MILESTONE.TITLE, "route.milestones.labels.title").build(),
                        JooqFormElement.of(MILESTONE.STATE, "route.milestones.labels.state").build(),
                        JooqFormElement.of(MILESTONE.DUE_DATE, "route.milestones.labels.due_date").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(milestoneForm)
                .build();

        var repositoryLabelsRoute = JooqListRoute.builder()
                .parentRouteName("repositories")
                .parentRouteField(LABEL.REPOSITORY_ID)
                .dataStoreConfig(labelConfig)
                .iconFactory(LucideIcon.TAGS::create)
                .title("route.labels.title")
                .searchField(LABEL.NAME)
                .columns(List.of(
                        JooqFormElement.of(LABEL.NAME, "route.labels.labels.name").build(),
                        JooqFormElement.of(LABEL.COLOR, "route.labels.labels.color").build(),
                        JooqFormElement.of(LABEL.DESCRIPTION, "route.labels.labels.description").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(labelForm)
                .build();

        var repositoryReleasesRoute = JooqListRoute.builder()
                .parentRouteName("repositories")
                .parentRouteField(RELEASE.REPOSITORY_ID)
                .dataStoreConfig(releaseConfig)
                .iconFactory(LucideIcon.PACKAGE::create)
                .title("route.releases.title")
                .searchField(RELEASE.NAME)
                .columns(List.of(
                        JooqFormElement.of(RELEASE.TAG_NAME, "route.releases.labels.tag_name").build(),
                        JooqFormElement.of(RELEASE.NAME, "route.releases.labels.name").build(),
                        JooqFormElement.of(RELEASE.TARGET_BRANCH, "route.releases.labels.target_branch").build(),
                        JooqFormElement.of(RELEASE.IS_PRERELEASE, "route.releases.labels.is_prerelease").build(),
                        JooqFormElement.of(RELEASE.PUBLISHED_AT, "route.releases.labels.published_at").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(releaseForm)
                .build();

        var pipelineSecretForm = JooqFormRoute.builder()
                .titleField(PIPELINE_SECRET.NAME)
                .fields(List.of(
                        JooqFormElement.of(PIPELINE_SECRET.REPOSITORY_ID, "route.pipeline-secrets.labels.repository").build(),
                        JooqFormElement.of(PIPELINE_SECRET.NAME, "route.pipeline-secrets.labels.name").build(),
                        JooqFormElement.of(PIPELINE_SECRET.SECRET_VALUE, "route.pipeline-secrets.labels.secret_value").build(),
                        JooqFormElement.of(PIPELINE_SECRET.DESCRIPTION, "route.pipeline-secrets.labels.description").build(),
                        JooqFormElement.of(PIPELINE_SECRET.CREATED_AT, "route.pipeline-secrets.labels.created_at").readOnly(true).build()))
                .build();

        var repositorySecretsRoute = JooqListRoute.builder()
                .parentRouteName("repositories")
                .parentRouteField(PIPELINE_SECRET.REPOSITORY_ID)
                .dataStoreConfig(pipelineSecretConfig)
                .iconFactory(LucideIcon.LOCK::create)
                .title("route.pipeline-secrets.title")
                .searchField(PIPELINE_SECRET.NAME)
                .columns(List.of(
                        JooqFormElement.of(PIPELINE_SECRET.NAME, "route.pipeline-secrets.labels.name").build(),
                        JooqFormElement.of(PIPELINE_SECRET.DESCRIPTION, "route.pipeline-secrets.labels.description").build(),
                        JooqFormElement.of(PIPELINE_SECRET.CREATED_AT, "route.pipeline-secrets.labels.created_at").build()))
                .writeRoles(List.of("admin"))
                .form(pipelineSecretForm)
                .build();

        var repositoryPipelinesRoute = JooqListRoute.builder()
                .parentRouteName("repositories")
                .parentRouteField(PIPELINE.REPOSITORY_ID)
                .dataStoreConfig(pipelineConfig)
                .iconFactory(LucideIcon.WORKFLOW::create)
                .title("route.pipelines.title")
                .searchField(PIPELINE.NAME)
                .columns(List.of(
                        JooqFormElement.of(PIPELINE.NAME, "route.pipelines.labels.name").build(),
                        JooqFormElement.of(PIPELINE.TRIGGER_BRANCH, "route.pipelines.labels.trigger_branch").build(),
                        JooqFormElement.of(PIPELINE.STATUS, "route.pipelines.labels.status").build(),
                        JooqFormElement.of(PIPELINE.STARTED_AT, "route.pipelines.labels.started_at").build(),
                        JooqFormElement.of(PIPELINE.FINISHED_AT, "route.pipelines.labels.finished_at").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(pipelineForm)
                .build();

        // Routes Configuration
        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();

        routes.put("dashboard", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .title("route.dashboard.title")
                        .iconFactory(LucideIcon.LAYOUT_DASHBOARD::create)
                .defaultRoute(true)
                .section((context, query) -> new DashboardView(currentUser.id(), dsl, context.reflectionService()))
                .build());

        routes.put("search", SearchRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .title("route.search.title")
                .iconFactory(LucideIcon.SEARCH::create)
                .hiddenInMenu(true)  // Only accessible via search panel
                .build());

        repositoryForm.title("route.settings.title");
        organizationForm.title("route.settings.title");

        LinkedHashMap<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> repositorySettingsRoutes = new LinkedHashMap<>();
        repositorySettingsRoutes.put("general", repositoryForm
                .withTitle("route.settings.repository")
                .withIconFactory(LucideIcon.SLIDERS_HORIZONTAL::create));
        repositorySettingsRoutes.put("secrets", repositorySecretsRoute);

        var repositorySettingsRoute = SubmenuRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(repositoryConfig)
                .title("route.settings.title")
                .iconFactory(LucideIcon.SETTINGS::create)
                .routes(repositorySettingsRoutes)
                .build();

        LinkedHashMap<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> repositoryChildRoutes = new LinkedHashMap<>();
        repositoryChildRoutes.put("issues", repositoryIssuesRoute);
        repositoryChildRoutes.put("pull-requests", repositoryPullRequestsRoute);
        repositoryChildRoutes.put("milestones", repositoryMilestonesRoute);
        repositoryChildRoutes.put("releases", repositoryReleasesRoute);
        repositoryChildRoutes.put("pipelines", repositoryPipelinesRoute);
        repositoryChildRoutes.put("labels", repositoryLabelsRoute);
        repositoryChildRoutes.put("settings", repositorySettingsRoute);

        var repositoryDetailRoute = CustomViewFactoryRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(repositoryConfig)
                .viewFactory(new RepositoryDetailViewFactory(dsl, gitService, currentUser, repositoryStore, repositoryStarStore, cloneAddress))
                .title("route.repositories.title")
                .titleField(REPOSITORY.NAME)
                .scopedSidebar(true)
                .routes(repositoryChildRoutes)
                .form(repositoryForm.withWriteRoles(List.of("admin", "developer")))
                .build();

        var organizationRepositoriesRoute = JooqListRoute.builder()
                .parentRouteName("organizations")
                .parentRouteField(REPOSITORY.ORGANIZATION_ID)
                .dataStoreConfig(repositoryConfig)
                .iconFactory(LucideIcon.FOLDER_GIT_2::create)
                .title("route.repositories.title")
                .searchField(REPOSITORY.NAME)
                .columns(List.of(
                        JooqFormElement.of(REPOSITORY.NAME, "route.repositories.labels.name").build(),
                        JooqFormElement.of(REPOSITORY.DESCRIPTION, "route.repositories.labels.description").build(),
                        JooqFormElement.of(REPOSITORY.VISIBILITY, "route.repositories.labels.visibility").build(),
                        JooqFormElement.of(REPOSITORY.LANGUAGE, "route.repositories.labels.language").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(repositoryDetailRoute)
                .build();

        LinkedHashMap<String, RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>>> organizationChildRoutes = new LinkedHashMap<>();
        organizationChildRoutes.put("repositories", organizationRepositoriesRoute);
        organizationChildRoutes.put("edit", organizationForm);

        var organizationDetailRoute = CustomViewFactoryRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(organizationConfig)
                .viewFactory(record -> new OrganizationDetailView((OrganizationRecord) record))
                .title("route.organizations.title")
                .titleField(ORGANIZATION.NAME)
                .scopedSidebar(true)
                .routes(organizationChildRoutes)
                .form(organizationForm)
                .build();

        routes.put("repositories", JooqGridRoute.builder()
                .defaultRoute(false)
                .dataStoreConfig(repositoryConfig)
                .iconFactory(LucideIcon.FOLDER_GIT_2::create)
                .title("route.repositories.title")
                .titleField(REPOSITORY.NAME)
                .searchField(REPOSITORY.NAME)
                .descriptionField(REPOSITORY.DESCRIPTION)
                .writeRoles(List.of("admin", "write")) // Repo permission values
                .form(repositoryDetailRoute)
                .build());

        routes.put("my-issues", JooqKanbanRoute.builder()
                .dataStoreConfig(issueConfig)
                .iconFactory(LucideIcon.BUG::create)
                .title("route.my-issues.title")
                .titleField(ISSUE.TITLE)
                .descriptionField(ISSUE.DESCRIPTION)
                .columnField(ISSUE.STATE)
                .searchField(ISSUE.TITLE)
                .filter(DynamicRouteFilter.<TableField<?, ?>>builder()
                        .field(ISSUE.ASSIGNEE_ID)
                        .valueProvider(currentUser::id)
                        .build())
                .form(issueForm)
                .build());

        routes.put("my-pull-requests", JooqListRoute.builder()
                .dataStoreConfig(pullRequestConfig)
                .iconFactory(LucideIcon.GIT_PULL_REQUEST::create)
                .title("route.my-pull-requests.title")
                .searchField(PULL_REQUEST.TITLE)
                .columns(List.of(
                        JooqFormElement.of(PULL_REQUEST.TITLE, "route.pull-requests.labels.title").build(),
                        JooqFormElement.of(PULL_REQUEST.STATE, "route.pull-requests.labels.state").build(),
                        JooqFormElement.of(PULL_REQUEST.SOURCE_BRANCH, "route.pull-requests.labels.source_branch").build(),
                        JooqFormElement.of(PULL_REQUEST.TARGET_BRANCH, "route.pull-requests.labels.target_branch").build()))
                .filter(DynamicRouteFilter.<TableField<?, ?>>builder()
                        .field(PULL_REQUEST.AUTHOR_ID)
                        .valueProvider(currentUser::id)
                        .build())
                .form(pullRequestPage)
                .build());

        routes.put("my-milestones", JooqListRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(milestoneConfig)
                .iconFactory(LucideIcon.FLAG::create)
                .title("route.my-milestones.title")
                .searchField(MILESTONE.TITLE)
                .columns(List.of(
                        JooqFormElement.of(MILESTONE.TITLE, "route.milestones.labels.title").build(),
                        JooqFormElement.of(MILESTONE.STATE, "route.milestones.labels.state").build(),
                        JooqFormElement.of(MILESTONE.DUE_DATE, "route.milestones.labels.due_date").build()))
                .form(milestoneForm)
                .build());

        routes.put("releases", JooqListRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(releaseConfig)
                .iconFactory(LucideIcon.PACKAGE::create)
                .title("route.releases.title")
                .searchField(RELEASE.NAME)
                .columns(List.of(
                        JooqFormElement.of(RELEASE.TAG_NAME, "route.releases.labels.tag_name").build(),
                        JooqFormElement.of(RELEASE.NAME, "route.releases.labels.name").build(),
                        JooqFormElement.of(RELEASE.TARGET_BRANCH, "route.releases.labels.target_branch").build(),
                        JooqFormElement.of(RELEASE.IS_DRAFT, "route.releases.labels.is_draft").build(),
                        JooqFormElement.of(RELEASE.PUBLISHED_AT, "route.releases.labels.published_at").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(releaseForm)
                .build());

        routes.put("organizations", JooqGridRoute.builder()
                .dataStoreConfig(organizationConfig)
                .iconFactory(LucideIcon.BUILDING::create)
                .title("route.organizations.title")
                .titleField(ORGANIZATION.NAME)
                .searchField(ORGANIZATION.NAME)
                .descriptionField(ORGANIZATION.DESCRIPTION)
                .writeRoles(List.of("admin", "owner")) // Org role values
                .form(organizationDetailRoute)
                .build());

        routes.put("pipelines", JooqListRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(pipelineConfig)
                .iconFactory(LucideIcon.WORKFLOW::create)
                .title("route.pipelines.title")
                .searchField(PIPELINE.NAME)
                .columns(List.of(
                        JooqFormElement.of(PIPELINE.NAME, "route.pipelines.labels.name").build(),
                        JooqFormElement.of(PIPELINE.TRIGGER_BRANCH, "route.pipelines.labels.trigger_branch").build(),
                        JooqFormElement.of(PIPELINE.STATUS, "route.pipelines.labels.status").build(),
                        JooqFormElement.of(PIPELINE.STARTED_AT, "route.pipelines.labels.started_at").build(),
                        JooqFormElement.of(PIPELINE.FINISHED_AT, "route.pipelines.labels.finished_at").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(pipelineForm)
                .build());

        routes.put("pipeline-secrets", JooqListRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(pipelineSecretConfig)
                .iconFactory(LucideIcon.LOCK::create)
                .title("route.pipeline-secrets.title")
                .searchField(PIPELINE_SECRET.NAME)
                .columns(List.of(
                        JooqFormElement.of(PIPELINE_SECRET.NAME, "route.pipeline-secrets.labels.name").build(),
                        JooqFormElement.of(PIPELINE_SECRET.DESCRIPTION, "route.pipeline-secrets.labels.description").build(),
                        JooqFormElement.of(PIPELINE_SECRET.CREATED_AT, "route.pipeline-secrets.labels.created_at").build()))
                .writeRoles(List.of("admin"))
                .form(pipelineSecretForm)
                .build());

        routes.put("ssh-keys", JooqListRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(userSshKeyConfig)
                .iconFactory(LucideIcon.KEY::create)
                .title("route.ssh-keys.title")
                .searchField(USER_SSH_KEY.TITLE)
                .columns(List.of(
                        JooqFormElement.of(USER_SSH_KEY.TITLE, "route.ssh-keys.labels.title").build(),
                        JooqFormElement.of(USER_SSH_KEY.FINGERPRINT, "route.ssh-keys.labels.fingerprint").build(),
                        JooqFormElement.of(USER_SSH_KEY.CREATED_AT, "route.ssh-keys.labels.created_at").build()))
                .writeRoles(List.of("admin", "developer"))
                .form(userSshKeyForm)
                .build());

        routes.put("api-keys", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .hiddenInMenu(true)
                .iconFactory(LucideIcon.KEY::create)
                .title("api-keys.title")
                .section((context, query) -> new ApiKeysView<>(context))
                .build());

        routes.put("custom-fields", JooqListRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(customFieldDefinitionConfig)
                .iconFactory(LucideIcon.SLIDERS_HORIZONTAL::create)
                .title("route.custom-fields.title")
                .searchField(CUSTOM_FIELD_DEFINITION.FIELD_LABEL)
                .columns(List.of(
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.ENTITY_TYPE, "route.custom-fields.labels.entity_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_NAME, "route.custom-fields.labels.field_name").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_LABEL, "route.custom-fields.labels.field_label").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.FIELD_TYPE, "route.custom-fields.labels.field_type").build(),
                        JooqFormElement.of(CUSTOM_FIELD_DEFINITION.IS_ACTIVE, "route.custom-fields.labels.is_active").build()))
                .writeRoles(List.of("admin"))
                .form(customFieldDefinitionForm)
                .build());

        routes.put("users", JooqGridRoute.builder()
                .dataStoreConfig(usersConfig)
                .iconFactory(LucideIcon.USERS::create)
                .title("route.users.title")
                .titleField(USERS.USERNAME)
                .searchField(USERS.USERNAME)
                .hiddenInMenu(true)  // Hidden from menu - only accessible by admins for managing user permissions
                .writeRoles(List.of("admin"))  // Only global admins can manage users and assign permissions
                .form(userForm)
                .build());

        routes.put("profile", JooqSingleFormRoute.builder()
                .iconFactory(LucideIcon.USER::create)
                .dataStoreConfig(usersConfig)
                .title("route.profile.title")
                .hiddenInMenu(true)  // Only accessible via global action (app bar)
                .entityFilterField(USERS.ID)
                .entityFilterValueProvider(currentUser::id)
                .titleField(USERS.USERNAME)
                .fields(List.of(
                        JooqFormElement.of(USERS.USERNAME, "route.profile.labels.username").readOnly(true).build(),
                        JooqFormElement.of(USERS.PASSWORD_HASH, "route.profile.labels.password").build(),
                        JooqFormElement.of(USERS.CREATED_AT, "route.profile.labels.created_at").readOnly(true).build()))
                .build());

        routes.put("settings", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .title("route.settings.title")
                .iconFactory(LucideIcon.SETTINGS::create)
                .section((context, query) -> {
                    var panel = new VerticalLayout();
                    panel.add(new H2(panel.getTranslation("route.settings.account")),
                            new Anchor("profile", panel.getTranslation("route.profile.title")),
                            new Anchor("ssh-keys", panel.getTranslation("route.ssh-keys.title")),
                            new Anchor("api-keys", panel.getTranslation("api-keys.title")));
                    if (context.rbacPermissionChecker().hasUserWriteAccessToRoute(routes.get("users"))) {
                        panel.add(new H2(panel.getTranslation("route.settings.admin")),
                                new Anchor("users", panel.getTranslation("route.users.title")),
                                new Anchor("custom-fields", panel.getTranslation("route.custom-fields.title")));
                    }
                    return panel;
                }).build());

        // Select Options
        var repositoryVisibilities = Selects.fromEnum(RepositoryVisibility.class, "selects.repository-visibility");
        var issueStates = Selects.fromEnum(IssueState.class, "selects.issue-state");
        var pullRequestStates = Selects.fromEnum(PullRequestState.class, "selects.pull-request-state");
        var priorities = Selects.fromEnum(Priority.class, "selects.priority");
        var pipelineStatuses = Selects.fromEnum(PipelineStatus.class, "selects.pipeline-status");

        LinkedHashMap<String, String> repositoryPermissions = new LinkedHashMap<>();
        repositoryPermissions.put("admin", "selects.repository-permissions.admin");
        repositoryPermissions.put("write", "selects.repository-permissions.write");
        repositoryPermissions.put("read", "selects.repository-permissions.read");

        LinkedHashMap<String, String> organizationRoles = new LinkedHashMap<>();
        organizationRoles.put("owner", "selects.organization-roles.owner");
        organizationRoles.put("admin", "selects.organization-roles.admin");
        organizationRoles.put("member", "selects.organization-roles.member");

        LinkedHashMap<Integer, String> yesNo = new LinkedHashMap<>();
        yesNo.put(0, "selects.yes-no.no");
        yesNo.put(1, "selects.yes-no.yes");

        LinkedHashMap<String, String> customFieldEntityTypes = new LinkedHashMap<>();
        customFieldEntityTypes.put("repository", "selects.custom-field-entity-types.repository");
        customFieldEntityTypes.put("organization", "selects.custom-field-entity-types.organization");
        customFieldEntityTypes.put("issue", "selects.custom-field-entity-types.issue");
        customFieldEntityTypes.put("pull_request", "selects.custom-field-entity-types.pull_request");
        customFieldEntityTypes.put("milestone", "selects.custom-field-entity-types.milestone");

        LinkedHashMap<String, String> customFieldTypes = new LinkedHashMap<>();
        customFieldTypes.put("text", "selects.custom-field-types.text");
        customFieldTypes.put("textarea", "selects.custom-field-types.textarea");
        customFieldTypes.put("number", "selects.custom-field-types.number");
        customFieldTypes.put("date", "selects.custom-field-types.date");
        customFieldTypes.put("select", "selects.custom-field-types.select");
        customFieldTypes.put("multiselect", "selects.custom-field-types.multiselect");
        customFieldTypes.put("checkbox", "selects.custom-field-types.checkbox");

        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("dev_i18n")
                .iconSet(icon -> switch (icon) {
                    case SEARCH -> LucideIcon.SEARCH.create();
                    case BELL -> LucideIcon.BELL.create();
                    case THEME_DARK -> LucideIcon.MOON.create();
                    case THEME_LIGHT -> LucideIcon.SUN.create();
                    case BACK -> LucideIcon.ARROW_LEFT.create();
                    case PREVIOUS -> LucideIcon.CHEVRON_LEFT.create();
                    case NEXT -> LucideIcon.CHEVRON_RIGHT.create();
                    case ADD -> LucideIcon.PLUS.create();
                    case DELETE -> LucideIcon.TRASH_2.create();
                    case PREVIEW -> LucideIcon.EYE.create();
                    case PLAY -> LucideIcon.PLAY.create();
                    case DOWNLOAD -> LucideIcon.DOWNLOAD.create();
                    case EDIT -> LucideIcon.PENCIL.create();
                    case SAVE -> LucideIcon.CHECK.create();
                    case CANCEL -> LucideIcon.X.create();
                    case ACCESS_DENIED -> LucideIcon.BAN.create();
                    case HOME -> LucideIcon.HOUSE.create();
                })
                .identityAndAccessManagement(LocalIdentityAndAccessManagement.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(usersConfig)
                        .roleResolutionStrategy(new ClassBasedRoleResolutionStrategy<>(
                                Map.of(
                                        REPOSITORY.getRecordType(), new JoinTableRoleResolutionStrategy<>(
                                                repositoryCollaboratorStore,
                                                REPOSITORY_COLLABORATOR.USER_ID,
                                                REPOSITORY_COLLABORATOR.REPOSITORY_ID,
                                                REPOSITORY_COLLABORATOR.PERMISSION,
                                                USERS.ID,
                                                REPOSITORY.ID
                                        ),
                                        ORGANIZATION.getRecordType(), new JoinTableRoleResolutionStrategy<>(
                                                organizationMemberStore,
                                                ORGANIZATION_MEMBER.USER_ID,
                                                ORGANIZATION_MEMBER.ORGANIZATION_ID,
                                                ORGANIZATION_MEMBER.ROLE,
                                                USERS.ID,
                                                ORGANIZATION.ID
                                        )
                                ),
                                // Global role strategy
                                new JoinTableRoleResolutionStrategy<>(
                                        userRolesStore,
                                        rolesStore,
                                        USER_ROLES.USER_ID,
                                        USER_ROLES.ROLE_ID,
                                        ROLES.NAME,
                                        USERS.ID
                                )
                        ))
                        .availableRoles(Roles.builder().roles(List.of("admin", "developer", "contributor", "viewer"))
                                .contextualRoles(List.of("owner", "write")).build())
                        .defaultReadRoles(List.of("viewer"))
                        .defaultWriteRoles(List.of("admin", "developer"))
                        .externalLogin(keycloakLogin
                                ? new ExternalLogin<>(USERS.EXTERNAL_ID, USERS.EXTERNAL_ROLES, USERS.LAST_SIGN_IN_AT, RepositoryAccess.ACCESS_AFTER_SIGN_IN,
                                        Map.of(USERS.FIRST_NAME, "given_name", USERS.LAST_NAME, "family_name"))
                                : null)
                        .signUpEnabled(true)
                        .disabledField(USERS.DISABLED)
                        .loginView(DemoLoginView.class)
                        .signUpView(SignUpView.class)
                        .username(JooqFormElement.of(USERS.USERNAME, "route.users.labels.username").build())
                        .password(JooqFormElement.of(USERS.PASSWORD_HASH, "route.users.labels.password").build())
                        .signUpFields(List.of())
                        .apiKeys(new ApiKeys<>(userApiKeyConfig, USER_API_KEY.USER_ID, USER_API_KEY.KEY_HASH, USER_API_KEY.TITLE, USER_API_KEY.CREATED_AT))
                        .build())
                .routes(routes)
                .apiVersions(ApiVersions.startingWith("2026-12-28"))
                .apiResources(Map.of(
                        "repositories", JooqApiResource.builder()
                                .dataStoreConfig(repositoryConfig)
                                .fields(List.of(
                                        ApiResourceField.of(REPOSITORY.NAME),
                                        ApiResourceField.of(REPOSITORY.DESCRIPTION),
                                        ApiResourceField.of(REPOSITORY.VISIBILITY),
                                        ApiResourceField.of(REPOSITORY.LANGUAGE),
                                        ApiResourceField.of(REPOSITORY.DEFAULT_BRANCH, "defaultBranch")))
                                .build(),
                        "issues", JooqApiResource.builder()
                                .dataStoreConfig(issueConfig)
                                .fields(List.of(
                                        ApiResourceField.of(ISSUE.REPOSITORY_ID, "repository"),
                                        ApiResourceField.readOnly(ISSUE.ISSUE_NUMBER, "number"),
                                        ApiResourceField.of(ISSUE.TITLE),
                                        ApiResourceField.of(ISSUE.DESCRIPTION),
                                        ApiResourceField.of(ISSUE.STATE),
                                        ApiResourceField.of(ISSUE.PRIORITY),
                                        ApiResourceField.readOnly(ISSUE.AUTHOR_ID, "author"),
                                        ApiResourceField.of(ISSUE.ASSIGNEE_ID, "assignee"),
                                        ApiResourceField.readOnly(ISSUE.CREATED_AT, "createdAt")))
                                .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE))
                                .writeRoles(List.of("admin", "developer", "contributor"))
                                .build(),
                        "pull-requests", JooqApiResource.builder()
                                .dataStoreConfig(pullRequestConfig)
                                .fields(List.of(
                                        ApiResourceField.of(PULL_REQUEST.REPOSITORY_ID, "repository"),
                                        ApiResourceField.of(PULL_REQUEST.PR_NUMBER, "number"),
                                        ApiResourceField.of(PULL_REQUEST.TITLE),
                                        ApiResourceField.of(PULL_REQUEST.STATE),
                                        ApiResourceField.of(PULL_REQUEST.SOURCE_BRANCH, "sourceBranch"),
                                        ApiResourceField.of(PULL_REQUEST.TARGET_BRANCH, "targetBranch"),
                                        ApiResourceField.of(PULL_REQUEST.AUTHOR_ID, "author")))
                                .build()))
                .selects(Selects.builder()
                        .configs(Map.of(
                                "repository-visibility", repositoryVisibilities,
                                "issue-state", issueStates,
                                "pull-request-state", pullRequestStates,
                                "priority", priorities,
                                "pipeline-status", pipelineStatuses,
                                "repository-permissions", repositoryPermissions,
                                "organization-roles", organizationRoles,
                                "yes-no", yesNo,
                                "custom-field-entity-types", customFieldEntityTypes,
                                "custom-field-types", customFieldTypes))
                        .build())
                .notificationPanelConfiguration(NotificationPanelConfiguration.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .dataStoreConfig(notificationConfig)
                        .userField(NOTIFICATION.USER_ID)
                        .timestampField(NOTIFICATION.CREATED_AT)
                        .messageField(NOTIFICATION.MESSAGE)
                        .messageParametersField(NOTIFICATION.MESSAGE_PARAMETERS)
                        .readStatusField(NOTIFICATION.IS_READ)
                        .readStatusValueForRead(1)
                        .readStatusValueForUnread(0)
                        .build())
                .build();
    }

    private DynamicFieldsConfiguration<TableRecord<?>, TableField<?, ?>, TableImpl<?>> dynamicFields(
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> definitionsConfig,
            String entityType,
            TableField<?, String> storageField) {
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

    private <R extends UpdatableRecord<R>> JooqDataStore<R> visible(Class<R> recordType, Supplier<Condition> visibleRecords) {
        return new JooqDataStore<>(recordType, dsl, new DataStoreHooks<>(), visibleRecords);
    }

    /** Otherwise nobody could see a new private repository without an organization. */
    private void completeNewRepository(RepositoryRecord repository) {
        if (repository.getOwnerId() == null) {
            repository.setOwnerId(currentUser.id());
        }
        if (repository.getDefaultBranch() == null || repository.getDefaultBranch().isBlank()) {
            repository.setDefaultBranch("main");
        }
    }

    private void enableUser(JooqDataStore<UsersRecord> usersStore, Integer userId, boolean discardCredentials) {
        // Without the filter for the own keys, which would hide the keys of the user from the administrator
        var sshKeyStore = new JooqDataStore<>(USER_SSH_KEY.getRecordType(), dsl);
        var apiKeyStore = new JooqDataStore<>(USER_API_KEY.getRecordType(), dsl);
        transactions.executeWithoutResult(() -> {
            UsersRecord user = usersStore.getRecordById(userId);
            user.setDisabled(false);
            if (discardCredentials) {
                user.setPasswordHash(null);
                sshKeyStore.getRecordsFromTableWhereColumnEquals(USER_SSH_KEY.USER_ID, userId, 0, Integer.MAX_VALUE).forEach(sshKeyStore::deleteRecord);
                apiKeyStore.getRecordsFromTableWhereColumnEquals(USER_API_KEY.USER_ID, userId, 0, Integer.MAX_VALUE).forEach(apiKeyStore::deleteRecord);
            }
            usersStore.updateRecord(user);
        });
    }

    private void completeNewIssue(IssueRecord issue) {
        if (issue.getRepositoryId() == null) {
            throw HookValidationException.forFieldKey(ISSUE.REPOSITORY_ID, "route.issues.errors.repository-required");
        }
        if (issue.getIssueNumber() == null) {
            issue.setIssueNumber(nextNumber(ISSUE.ISSUE_NUMBER, ISSUE.REPOSITORY_ID, issue.getRepositoryId()));
        }
        if (issue.getAuthorId() == null) {
            issue.setAuthorId(currentUser.id());
        }
        if (issue.getState() == null) {
            issue.setState(IssueState.OPEN);
        }
    }

    private void completeNewPullRequest(PullRequestRecord pullRequest) {
        if (pullRequest.getRepositoryId() == null) {
            throw HookValidationException.forFieldKey(PULL_REQUEST.REPOSITORY_ID, "route.issues.errors.repository-required");
        }
        if (pullRequest.getPrNumber() == null) {
            pullRequest.setPrNumber(nextNumber(PULL_REQUEST.PR_NUMBER, PULL_REQUEST.REPOSITORY_ID, pullRequest.getRepositoryId()));
        }
        if (pullRequest.getAuthorId() == null) {
            pullRequest.setAuthorId(currentUser.id());
        }
        if (pullRequest.getState() == null) {
            pullRequest.setState(PullRequestState.OPEN);
        }
    }

    private void requireMilestoneOfItsRepository(IssueRecord issue) {
        requireMilestone(issue.getMilestoneId(), issue.getRepositoryId(), ISSUE.MILESTONE_ID);
    }

    private void requireMilestoneOfItsRepository(PullRequestRecord pullRequest) {
        requireMilestone(pullRequest.getMilestoneId(), pullRequest.getRepositoryId(), PULL_REQUEST.MILESTONE_ID);
    }

    private void requireMilestone(Integer milestone, Integer repository, TableField<?, Integer> field) {
        if (milestone != null && !dsl.fetchExists(MILESTONE, MILESTONE.ID.eq(milestone).and(MILESTONE.REPOSITORY_ID.eq(repository)))) {
            throw HookValidationException.forFieldKey(field, "route.issues.errors.milestone-of-other-repository");
        }
    }

    private void requireOwnComment(CommentRecord comment) {
        if (!dsl.fetchExists(COMMENT, COMMENT.ID.eq(comment.getId()).and(COMMENT.AUTHOR_ID.eq(currentUser.<Integer>id())))) {
            throw HookValidationException.ofKey("comments.errors.other-user");
        }
    }

    private Integer nextNumber(TableField<?, Integer> number, TableField<?, Integer> repositoryId, Integer repository) {
        // Records created at the same time wait here, so that they don't get the same number
        dsl.select(REPOSITORY.ID).from(REPOSITORY).where(REPOSITORY.ID.eq(repository)).forNoKeyUpdate().fetch();
        return dsl.select(coalesce(max(number), 0).plus(1)).from(number.getTable())
                .where(repositoryId.eq(repository)).fetchSingle().value1();
    }

    /** Issues and pull requests keep their comments in one table and can have the same ids. */
    private DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> commentConfig(String entityType, JooqDataStore<UsersRecord> usersStore) {
        var store = new JooqDataStore<>(COMMENT.getRecordType(), dsl, DataStoreHooks.<CommentRecord>builder()
                .beforeCreate(comment -> {
                    comment.setEntityType(entityType);
                    comment.setAuthorId(currentUser.id());
                    comment.setCreatedAt(LocalDateTime.now());
                })
                .beforeUpdate(this::requireOwnComment)
                .beforeDelete(this::requireOwnComment)
                .build(), () -> RepositoryAccess.visibleComments().and(COMMENT.ENTITY_TYPE.eq(entityType)));
        return JooqDataStoreConfig.of(COMMENT)
                .dataStoreInstance(store)
                .fields(Map.of(
                        COMMENT.ID, JooqNumericIdField.builder().build(),
                        COMMENT.ENTITY_ID, JooqIntegerField.builder().required(true).build(),
                        COMMENT.AUTHOR_ID, JooqReferenceField.builder().dataStore(usersStore).field(COMMENT.AUTHOR_ID).searchField(USERS.USERNAME).children(List.of(USERS.USERNAME)).build(),
                        COMMENT.CONTENT, JooqTextAreaField.builder().required(true).validators(List.of(I18nValidator.maxLength(5000))).build(),
                        COMMENT.CREATED_AT, JooqDateTimePickerField.builder().build()))
                .build();
    }

    private void validateAndFingerprintSshKey(UserSshKeyRecord record) {
        String key = record.getPublicKey() != null ? record.getPublicKey().trim() : "";
        if (!(key.startsWith("ssh-rsa ") || key.startsWith("ssh-ed25519 ") || key.startsWith("ecdsa-sha2-"))) {
            throw HookValidationException.forFieldKey(USER_SSH_KEY.PUBLIC_KEY, "route.ssh-keys.errors.unknown-type");
        }
        record.setPublicKey(key);
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(Base64.getDecoder().decode(key.split("\\s+")[1]));
            record.setFingerprint("SHA256:" + java.util.Base64.getEncoder().withoutPadding().encodeToString(hash));
        } catch (IllegalArgumentException e) {
            throw HookValidationException.forFieldKey(USER_SSH_KEY.PUBLIC_KEY, "route.ssh-keys.errors.invalid-key");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
        if (record.getCreatedAt() == null) {
            record.setCreatedAt(java.time.LocalDateTime.now());
        }
    }

    private static RouteAction<TableField<?, ?>, TableRecord<?>> pipelineAction(String label, LucideIcon icon, ButtonVariant variant, Consumer<Integer> action) {
        return SingleEntityRouteAction.<TableField<?, ?>, TableRecord<?>>builder()
                .componentFactory(() -> {
                    Button button = new Button(icon.create());
                    button.setText(button.getTranslation(label));
                    button.addThemeVariants(variant);
                    return button;
                })
                .handler(context -> {
                    action.accept(context.getFirstSelectedEntity().get(PIPELINE.ID));
                    context.refreshCallback().run();
                })
                .build();
    }
}
