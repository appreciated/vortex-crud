package com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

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
    private final Set<Integer> executing = ConcurrentHashMap.newKeySet();
    private final StateWorkflow<PipelineStatus, PipelineRecord> workflow =
            StateWorkflow.<PipelineStatus, PipelineRecord>builder()
                    .transitionsWhen((from, to) -> to == PipelineStatus.RUNNING && from != PipelineStatus.RUNNING,
                            rule -> {})
                    .transitionsWhen((from, to) -> to == PipelineStatus.CANCELLED &&
                                    (from == PipelineStatus.PENDING || from == PipelineStatus.RUNNING),
                            rule -> rule.action(transition -> jobs(transition.context().getId()).forEach(this::cancelJob)))
                    .transition(PipelineStatus.RUNNING, PipelineStatus.SUCCESS,
                            rule -> rule.action(transition -> sendCompletionNotification(transition.context())))
                    .transition(PipelineStatus.RUNNING, PipelineStatus.FAILED,
                            rule -> rule.action(transition -> sendCompletionNotification(transition.context())))
                    .build();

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
        if (!executing.add(pipelineId)) {
            return pipelineStore.getRecordById(pipelineId);
        }
        try {
            synchronized (executing) {
                if (!transition(pipeline, PipelineStatus.RUNNING)) {
                    return pipelineStore.getRecordById(pipelineId);
                }
            }
            return runJobs(pipeline);
        } catch (RuntimeException failure) {
            transition(pipeline, PipelineStatus.FAILED);
            throw failure;
        } finally {
            executing.remove(pipelineId);
        }
    }

    private PipelineRecord runJobs(PipelineRecord pipeline) {
        int pipelineId = pipeline.getId();
        var jobs = jobs(pipelineId);
        if (jobs.isEmpty() && pipeline.getDefinitionYaml() != null && !pipeline.getDefinitionYaml().isBlank()) {
            jobs = syncJobsFromYaml(pipeline);
        }

        Path workspace = gitService.getRepoRoot().resolve("pipeline-workspaces").resolve("pipeline-" + pipelineId);
        Map<String, String> secrets = loadRepositorySecrets(pipeline.getRepositoryId());
        boolean failed = false;

        for (PipelineJobRecord job : jobs) {
            var current = pipelineStore.getRecordById(pipelineId);
            if (current.getStatus() != PipelineStatus.RUNNING) {
                return current;
            }
            var previous = job.getStatus();
            if (failed) {
                job.setStatus(PipelineStatus.SKIPPED);
                job.setExitCode(null);
                job.setDurationMs(0);
                job.setLogOutput("Skipped because a previous job failed.");
                jobStore.updateRecordByIdIfUnchanged(job, PIPELINE_JOB.STATUS, previous);
                continue;
            }

            job.setStatus(PipelineStatus.RUNNING);
            job.setStartedAt(LocalDateTime.now());
            job.setFinishedAt(null);
            if (!jobStore.updateRecordByIdIfUnchanged(job, PIPELINE_JOB.STATUS, previous)) {
                return pipelineStore.getRecordById(pipelineId);
            }
            current = pipelineStore.getRecordById(pipelineId);
            if (current.getStatus() != PipelineStatus.RUNNING) {
                cancelJob(job);
                return current;
            }

            PipelineStepRunner runner = selectRunner(job);
            PipelineStepRunner.StepResult result = runner.execute(job, workspace, secrets);

            job.setExitCode(result.exitCode());
            job.setDurationMs((int) result.durationMs());
            job.setLogOutput("[" + runner.name() + "] " + maskSecrets(result.logOutput(), secrets));
            job.setFinishedAt(LocalDateTime.now());
            job.setStatus(result.isSuccess() ? PipelineStatus.SUCCESS : PipelineStatus.FAILED);
            jobStore.updateRecordByIdIfUnchanged(job, PIPELINE_JOB.STATUS, PipelineStatus.RUNNING);

            if (!result.isSuccess()) {
                failed = true;
            }
        }

        return transition(pipeline, failed ? PipelineStatus.FAILED : PipelineStatus.SUCCESS)
                ? pipeline : pipelineStore.getRecordById(pipelineId);
    }

    public PipelineRecord cancelPipeline(Integer pipelineId) {
        synchronized (executing) {
            PipelineRecord pipeline = pipelineStore.getRecordById(pipelineId);
            if (pipeline == null) {
                return null;
            }
            return transition(pipeline, PipelineStatus.CANCELLED) ? pipeline : pipelineStore.getRecordById(pipelineId);
        }
    }

    private boolean transition(PipelineRecord pipeline, PipelineStatus target) {
        var previous = pipeline.getStatus();
        if (previous == target || !workflow.isTransitionAllowed(previous, target)) {
            return false;
        }
        return workflow.apply(previous, target, pipeline, () -> {
            pipeline.setStatus(target);
            if (target == PipelineStatus.RUNNING) {
                pipeline.setStartedAt(LocalDateTime.now());
                pipeline.setFinishedAt(null);
            } else {
                pipeline.setFinishedAt(LocalDateTime.now());
            }
            return pipelineStore.updateRecordByIdIfUnchanged(pipeline, PIPELINE.STATUS, previous);
        });
    }

    private void cancelJob(PipelineJobRecord job) {
        var previous = job.getStatus();
        if (previous == PipelineStatus.PENDING || previous == PipelineStatus.RUNNING) {
            job.setStatus(PipelineStatus.CANCELLED);
            job.setFinishedAt(LocalDateTime.now());
            jobStore.updateRecordByIdIfUnchanged(job, PIPELINE_JOB.STATUS, previous);
        }
    }

    private List<PipelineJobRecord> jobs(Integer pipelineId) {
        return jobStore.getRecordsFromTableWhereColumnEquals(PIPELINE_JOB.PIPELINE_ID, pipelineId, 0, 500)
                .stream()
                .sorted(Comparator.comparing(j -> j.getStepOrder() != null ? j.getStepOrder() : Integer.MAX_VALUE))
                .toList();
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
