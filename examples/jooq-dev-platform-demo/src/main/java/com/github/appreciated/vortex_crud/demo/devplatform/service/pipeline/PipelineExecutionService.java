package com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_crud.demo.devplatform.enums.PipelineStatus;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.NotificationRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PipelineJobRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PipelineRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PipelineSecretRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;

/**
 * Executes CI/CD pipelines stored in {@code PIPELINE} and {@code PIPELINE_JOB} using
 * {@link JooqDataStore} directly and a pluggable chain of {@link PipelineStepRunner}s
 * (preferring daemonless {@link PodmanStepRunner} when Podman is available and an OCI image
 * is configured, falling back to {@link LocalProcessStepRunner}).
 */
@Component
public class PipelineExecutionService {

    private final JooqDataStore<PipelineRecord> pipelineStore;
    private final JooqDataStore<PipelineJobRecord> jobStore;
    private final JooqDataStore<PipelineSecretRecord> secretStore;
    private final JooqDataStore<NotificationRecord> notificationStore;
    private final GitService gitService;
    private final List<PipelineStepRunner> runners;

    @Autowired
    public PipelineExecutionService(
            DSLContext dsl,
            GitService gitService,
            @Value("${devplatform.pipeline.runner:auto}") String runnerMode) {
        this(
                new JooqDataStore<>(PIPELINE.getRecordType(), dsl),
                new JooqDataStore<>(PIPELINE_JOB.getRecordType(), dsl),
                new JooqDataStore<>(PIPELINE_SECRET.getRecordType(), dsl),
                new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl),
                gitService,
                createRunners(runnerMode)
        );
    }

    public PipelineExecutionService(
            JooqDataStore<PipelineRecord> pipelineStore,
            JooqDataStore<PipelineJobRecord> jobStore,
            JooqDataStore<NotificationRecord> notificationStore,
            GitService gitService,
            List<PipelineStepRunner> runners) {
        this(pipelineStore, jobStore, null, notificationStore, gitService, runners);
    }

    public PipelineExecutionService(
            JooqDataStore<PipelineRecord> pipelineStore,
            JooqDataStore<PipelineJobRecord> jobStore,
            JooqDataStore<PipelineSecretRecord> secretStore,
            JooqDataStore<NotificationRecord> notificationStore,
            GitService gitService,
            List<PipelineStepRunner> runners) {
        this.pipelineStore = pipelineStore;
        this.jobStore = jobStore;
        this.secretStore = secretStore;
        this.notificationStore = notificationStore;
        this.gitService = gitService;
        this.runners = runners;
    }

    private static List<PipelineStepRunner> createRunners(String runnerMode) {
        if ("podman".equalsIgnoreCase(runnerMode)) {
            return List.of(new PodmanStepRunner());
        }
        if ("local".equalsIgnoreCase(runnerMode)) {
            return List.of(new LocalProcessStepRunner());
        }
        // "auto": prefer Podman when installed & image is set, otherwise fall back to local shell
        return List.of(new PodmanStepRunner(), new LocalProcessStepRunner());
    }

    /**
     * Executes all jobs of the given pipeline sequentially by {@code step_order}.
     * Stops on first failure and marks all remaining jobs {@link PipelineStatus#SKIPPED}.
     */
    public PipelineRecord executePipeline(Integer pipelineId) {
        PipelineRecord pipeline = pipelineStore.getRecordById(pipelineId);
        if (pipeline == null) {
            throw new IllegalArgumentException("Pipeline not found: " + pipelineId);
        }

        List<PipelineJobRecord> jobs = jobStore.getRecordsFromTableWhereColumnEquals(PIPELINE_JOB.PIPELINE_ID, pipelineId, 0, 500)
                .stream()
                .sorted(Comparator.comparing(j -> j.getStepOrder() != null ? j.getStepOrder() : Integer.MAX_VALUE))
                .toList();

        if (jobs.isEmpty() && pipeline.getDefinitionYaml() != null && !pipeline.getDefinitionYaml().isBlank()) {
            jobs = syncJobsFromYaml(pipeline);
        }

        pipeline.setStatus(PipelineStatus.RUNNING);
        pipeline.setStartedAt(LocalDateTime.now());
        pipeline.setFinishedAt(null);
        pipelineStore.updateRecordById(pipeline);

        Path workspace = gitService.getRepoRoot().resolve("pipeline-workspaces").resolve("pipeline-" + pipelineId);
        Map<String, String> secrets = loadRepositorySecrets(pipeline.getRepositoryId());
        boolean failed = false;

        for (PipelineJobRecord job : jobs) {
            if (failed) {
                job.setStatus(PipelineStatus.SKIPPED);
                job.setExitCode(null);
                job.setDurationMs(0);
                job.setLogOutput("Skipped because a previous job failed.");
                jobStore.updateRecordById(job);
                continue;
            }

            job.setStatus(PipelineStatus.RUNNING);
            job.setStartedAt(LocalDateTime.now());
            job.setFinishedAt(null);
            jobStore.updateRecordById(job);

            PipelineStepRunner runner = selectRunner(job);
            PipelineStepRunner.StepResult result = runner.execute(job, workspace, secrets);

            job.setExitCode(result.exitCode());
            job.setDurationMs((int) result.durationMs());
            job.setLogOutput("[" + runner.name() + "] " + maskSecrets(result.logOutput(), secrets));
            job.setFinishedAt(LocalDateTime.now());
            job.setStatus(result.isSuccess() ? PipelineStatus.SUCCESS : PipelineStatus.FAILED);
            jobStore.updateRecordById(job);

            if (!result.isSuccess()) {
                failed = true;
            }
        }

        pipeline.setStatus(failed ? PipelineStatus.FAILED : PipelineStatus.SUCCESS);
        pipeline.setFinishedAt(LocalDateTime.now());
        pipelineStore.updateRecordById(pipeline);

        sendCompletionNotification(pipeline);
        return pipeline;
    }

    public PipelineRecord cancelPipeline(Integer pipelineId) {
        PipelineRecord pipeline = pipelineStore.getRecordById(pipelineId);
        if (pipeline == null) {
            return null;
        }
        pipeline.setStatus(PipelineStatus.CANCELLED);
        pipeline.setFinishedAt(LocalDateTime.now());
        pipelineStore.updateRecordById(pipeline);
        return pipeline;
    }

    /**
     * Parses {@link PipelineRecord#getDefinitionYaml()} as Woodpecker CI YAML and materializes
     * corresponding {@link PipelineJobRecord} rows if none exist yet.
     */
    public List<PipelineJobRecord> syncJobsFromYaml(PipelineRecord pipeline) {
        List<WoodpeckerPipelineParser.ParsedStep> parsed = WoodpeckerPipelineParser.parse(pipeline.getDefinitionYaml());
        List<PipelineJobRecord> created = new java.util.ArrayList<>();
        for (WoodpeckerPipelineParser.ParsedStep step : parsed) {
            PipelineJobRecord job = jobStore.newInstance();
            job.setPipelineId(pipeline.getId());
            job.setStepOrder(step.stepOrder());
            job.setStage(step.stage());
            job.setName(step.name());
            job.setContainerImage(step.containerImage());
            job.setCommand(step.command());
            job.setStatus(PipelineStatus.PENDING);
            jobStore.insertRecord(job);
            created.add(job);
        }
        return created;
    }

    private Map<String, String> loadRepositorySecrets(Integer repositoryId) {
        Map<String, String> secrets = new LinkedHashMap<>();
        if (secretStore == null || repositoryId == null) {
            return secrets;
        }
        List<PipelineSecretRecord> records = secretStore.getRecordsFromTableWhereColumnEquals(
                PIPELINE_SECRET.REPOSITORY_ID, repositoryId, 0, 500);
        for (PipelineSecretRecord record : records) {
            if (record.getName() != null && !record.getName().isBlank() && record.getSecretValue() != null) {
                secrets.put(record.getName().trim(), record.getSecretValue());
            }
        }
        return secrets;
    }

    /**
     * Redacts all configured secret values from log output so secrets never leak into build logs.
     */
    public static String maskSecrets(String logOutput, Map<String, String> secrets) {
        if (logOutput == null || logOutput.isEmpty() || secrets == null || secrets.isEmpty()) {
            return logOutput;
        }
        String masked = logOutput;
        for (String secretValue : secrets.values()) {
            if (secretValue != null && !secretValue.isEmpty()) {
                masked = masked.replace(secretValue, "***");
            }
        }
        return masked;
    }

    private PipelineStepRunner selectRunner(PipelineJobRecord job) {
        for (PipelineStepRunner runner : runners) {
            if (runner.canExecute(job)) {
                return runner;
            }
        }
        return runners.getLast();
    }

    private void sendCompletionNotification(PipelineRecord pipeline) {
        if (pipeline.getTriggeredBy() == null) {
            return;
        }
        NotificationRecord notification = notificationStore.newInstance();
        notification.setUserId(pipeline.getTriggeredBy());
        notification.setTitle("Pipeline " + pipeline.getStatus() + ": " + pipeline.getName());
        notification.setMessage("Branch " + pipeline.getTriggerBranch() + " finished with status " + pipeline.getStatus());
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notificationStore.insertRecord(notification);
    }
}
