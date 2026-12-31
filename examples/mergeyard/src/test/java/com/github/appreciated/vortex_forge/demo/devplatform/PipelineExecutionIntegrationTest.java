package com.github.appreciated.vortex_forge.demo.devplatform;

import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.PipelineStatus;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.NotificationRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineJobRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.service.GitService;
import com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline.LocalProcessStepRunner;
import com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline.PipelineExecutionService;
import com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline.PipelineStepRunner;
import com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline.PodmanStepRunner;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline.PipelineWorkflow;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Path;
import java.util.List;

import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest(properties = {
        "devplatform.pipeline.runner=local"
})
class PipelineExecutionIntegrationTest {

    @Autowired
    private DSLContext dsl;

    @Autowired
    private VortexTransactions transactions;

    @Test
    void aFormSaveCannotResetARunningPipeline() {
        var pipelines = PipelineWorkflow.guard(new JooqDataStore<>(PIPELINE.getRecordType(), dsl),
                new JooqDataStore<>(PIPELINE_JOB.getRecordType(), dsl),
                new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl), transactions);
        var pipeline = pipelines.newInstance();
        pipeline.setRepositoryId(1);
        pipeline.setName("Guarded form save");
        pipeline.setTriggerBranch("main");
        pipeline.setStatus(PipelineStatus.RUNNING);
        pipelines.insertRecord(pipeline);

        pipeline.setStatus(PipelineStatus.PENDING);
        assertThrows(HookValidationException.class, () -> pipelines.updateRecord(pipeline));
        assertEquals(PipelineStatus.RUNNING, pipelines.getRecordById(pipeline.getId()).getStatus());
    }

    @Test
    void aLateStepResultCannotOverwriteCancellation(@TempDir Path tempWorkspace) {
        var pipelines = new JooqDataStore<>(PIPELINE.getRecordType(), dsl);
        var jobs = new JooqDataStore<>(PIPELINE_JOB.getRecordType(), dsl);
        var notifications = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        var runner = mock(PipelineStepRunner.class);
        when(runner.canExecute(any())).thenReturn(true);
        var service = new PipelineExecutionService(pipelines, jobs, notifications,
                new GitService(tempWorkspace), transactions, List.of(runner));

        var pipeline = pipelines.newInstance();
        pipeline.setRepositoryId(1);
        pipeline.setTriggeredBy(1);
        pipeline.setName("Cancellation regression");
        pipeline.setTriggerBranch("main");
        pipeline.setStatus(PipelineStatus.PENDING);
        pipelines.insertRecord(pipeline);
        for (int stepOrder : List.of(1, 2)) {
            var job = jobs.newInstance();
            job.setPipelineId(pipeline.getId());
            job.setStepOrder(stepOrder);
            job.setName("Test step " + stepOrder);
            job.setCommand("unused by the mock runner");
            job.setStatus(PipelineStatus.PENDING);
            jobs.insertRecord(job);
        }
        when(runner.execute(any(), any(), any())).thenAnswer(invocation -> {
            assertEquals(PipelineStatus.CANCELLED, service.cancelPipeline(pipeline.getId()).getStatus());
            return new PipelineStepRunner.StepResult(0, "late result", 5);
        });

        assertEquals(PipelineStatus.CANCELLED, service.executePipeline(pipeline.getId()).getStatus());
        assertEquals(PipelineStatus.CANCELLED, pipelines.getRecordById(pipeline.getId()).getStatus());
        assertTrue(jobs.getRecordsFromTableWhereColumnEquals(PIPELINE_JOB.PIPELINE_ID, pipeline.getId(), 0, 10)
                .stream().allMatch(job -> job.getStatus() == PipelineStatus.CANCELLED));
        verify(runner).execute(any(), any(), any());
    }

    @Test
    void executesMultiStepPipelineCapturesLogsAndNotifies(@TempDir Path tempWorkspace) {
        JooqDataStore<PipelineRecord> pipelineStore = new JooqDataStore<>(PIPELINE.getRecordType(), dsl);
        JooqDataStore<PipelineJobRecord> jobStore = new JooqDataStore<>(PIPELINE_JOB.getRecordType(), dsl);
        JooqDataStore<NotificationRecord> notifStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        PipelineExecutionService service = new PipelineExecutionService(
                pipelineStore, jobStore, notifStore, new GitService(tempWorkspace), transactions, List.of(new LocalProcessStepRunner())
        );

        PipelineRecord pipeline = pipelineStore.newInstance();
        pipeline.setRepositoryId(1);
        pipeline.setName("E2E Build Pipeline");
        pipeline.setTriggerBranch("main");
        pipeline.setStatus(PipelineStatus.PENDING);
        pipeline.setTriggeredBy(1);
        pipelineStore.insertRecord(pipeline);

        PipelineJobRecord step1 = jobStore.newInstance();
        step1.setPipelineId(pipeline.getId());
        step1.setStepOrder(1);
        step1.setStage("build");
        step1.setName("Compile");
        step1.setContainerImage("eclipse-temurin:21-jdk");
        step1.setCommand("echo hello-from-step-1");
        step1.setStatus(PipelineStatus.PENDING);
        jobStore.insertRecord(step1);

        PipelineJobRecord step2 = jobStore.newInstance();
        step2.setPipelineId(pipeline.getId());
        step2.setStepOrder(2);
        step2.setStage("test");
        step2.setName("Test");
        step2.setCommand("echo hello-from-step-2");
        step2.setStatus(PipelineStatus.PENDING);
        jobStore.insertRecord(step2);

        PipelineRecord result = service.executePipeline(pipeline.getId());

        assertEquals(PipelineStatus.SUCCESS, result.getStatus());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getFinishedAt());

        PipelineJobRecord updated1 = jobStore.getRecordById(step1.getId());
        PipelineJobRecord updated2 = jobStore.getRecordById(step2.getId());
        assertEquals(PipelineStatus.SUCCESS, updated1.getStatus());
        assertEquals(0, updated1.getExitCode());
        assertTrue(updated1.getLogOutput().contains("hello-from-step-1"));

        assertEquals(PipelineStatus.SUCCESS, updated2.getStatus());
        assertEquals(0, updated2.getExitCode());
        assertTrue(updated2.getLogOutput().contains("hello-from-step-2"));

        List<NotificationRecord> notifications = notifStore.getRecordsFromTableWhereColumnEquals(NOTIFICATION.USER_ID, 1, 0, 50);
        assertTrue(notifications.stream().anyMatch(n -> "notification.pipeline-succeeded".equals(n.getMessage()) && n.getMessageParameters().contains("E2E Build Pipeline")));
    }

    @Test
    void failingStepShortCircuitsRemainingJobsAsSkipped(@TempDir Path tempWorkspace) {
        JooqDataStore<PipelineRecord> pipelineStore = new JooqDataStore<>(PIPELINE.getRecordType(), dsl);
        JooqDataStore<PipelineJobRecord> jobStore = new JooqDataStore<>(PIPELINE_JOB.getRecordType(), dsl);
        JooqDataStore<NotificationRecord> notifStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        PipelineExecutionService service = new PipelineExecutionService(
                pipelineStore, jobStore, notifStore, new GitService(tempWorkspace), transactions, List.of(new LocalProcessStepRunner())
        );

        PipelineRecord pipeline = pipelineStore.newInstance();
        pipeline.setRepositoryId(1);
        pipeline.setName("Failing Pipeline");
        pipeline.setTriggerBranch("feature/broken");
        pipeline.setStatus(PipelineStatus.PENDING);
        pipelineStore.insertRecord(pipeline);

        PipelineJobRecord failingStep = jobStore.newInstance();
        failingStep.setPipelineId(pipeline.getId());
        failingStep.setStepOrder(1);
        failingStep.setStage("test");
        failingStep.setName("Broken Test");
        failingStep.setCommand("exit 42");
        failingStep.setStatus(PipelineStatus.PENDING);
        jobStore.insertRecord(failingStep);

        PipelineJobRecord skippedStep = jobStore.newInstance();
        skippedStep.setPipelineId(pipeline.getId());
        skippedStep.setStepOrder(2);
        skippedStep.setStage("deploy");
        skippedStep.setName("Deploy");
        skippedStep.setCommand("echo should-not-run");
        skippedStep.setStatus(PipelineStatus.PENDING);
        jobStore.insertRecord(skippedStep);

        PipelineRecord result = service.executePipeline(pipeline.getId());

        assertEquals(PipelineStatus.FAILED, result.getStatus());
        assertEquals(PipelineStatus.FAILED, jobStore.getRecordById(failingStep.getId()).getStatus());
        assertEquals(42, jobStore.getRecordById(failingStep.getId()).getExitCode());
        assertEquals(PipelineStatus.SKIPPED, jobStore.getRecordById(skippedStep.getId()).getStatus());
    }

    @Test
    void podmanStepRunnerBuildsDaemonlessRootlessOciCommand(@TempDir Path workspace) {
        List<String> cmd = PodmanStepRunner.buildPodmanCommand(
                "podman",
                "eclipse-temurin:21-jdk",
                "./gradlew test",
                workspace
        );

        assertEquals(List.of(
                "podman", "run", "--rm",
                "-v", workspace.toAbsolutePath() + ":/workspace",
                "-w", "/workspace",
                "eclipse-temurin:21-jdk",
                "sh", "-c", "./gradlew test"
        ), cmd);
    }

    @Test
    void parsesAndExecutesWoodpeckerYamlEndToEnd(@TempDir Path tempWorkspace) {
        JooqDataStore<PipelineRecord> pipelineStore = new JooqDataStore<>(PIPELINE.getRecordType(), dsl);
        JooqDataStore<PipelineJobRecord> jobStore = new JooqDataStore<>(PIPELINE_JOB.getRecordType(), dsl);
        JooqDataStore<NotificationRecord> notifStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        PipelineExecutionService service = new PipelineExecutionService(
                pipelineStore, jobStore, notifStore, new GitService(tempWorkspace), transactions, List.of(new LocalProcessStepRunner())
        );

        String woodpeckerYaml = """
                steps:
                  - name: build
                    image: eclipse-temurin:21-jdk
                    commands:
                      - echo woodpecker-build-ok
                  - name: verify
                    group: test
                    image: alpine:latest
                    commands:
                      - echo woodpecker-verify-ok
                """;

        PipelineRecord pipeline = pipelineStore.newInstance();
        pipeline.setRepositoryId(1);
        pipeline.setName("Woodpecker YAML Pipeline");
        pipeline.setTriggerBranch("main");
        pipeline.setStatus(PipelineStatus.PENDING);
        pipeline.setDefinitionYaml(woodpeckerYaml);
        pipelineStore.insertRecord(pipeline);

        PipelineRecord result = service.executePipeline(pipeline.getId());

        assertEquals(PipelineStatus.SUCCESS, result.getStatus());
        List<PipelineJobRecord> jobs = jobStore.getRecordsFromTableWhereColumnEquals(PIPELINE_JOB.PIPELINE_ID, pipeline.getId(), 0, 20);
        assertEquals(2, jobs.size());
        assertEquals("eclipse-temurin:21-jdk", jobs.get(0).getContainerImage());
        assertTrue(jobs.get(0).getLogOutput().contains("woodpecker-build-ok"));
        assertEquals("test", jobs.get(1).getStage());
        assertTrue(jobs.get(1).getLogOutput().contains("woodpecker-verify-ok"));
    }

    @Test
    void rejectsInvalidWoodpeckerYamlWithStructuredFieldError() {
        var ex = assertThrows(
                com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException.class,
                () -> com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline.WoodpeckerPipelineParser.parse("steps:\n  - name: empty-step\n")
        );
        assertTrue(ex.getFieldErrors().containsKey(PIPELINE.DEFINITION_YAML));
    }

    @Test
    void injectsRepositorySecretsAndMasksThemInBuildLogs(@TempDir Path tempWorkspace) {
        JooqDataStore<PipelineRecord> pipelineStore = new JooqDataStore<>(PIPELINE.getRecordType(), dsl);
        JooqDataStore<PipelineJobRecord> jobStore = new JooqDataStore<>(PIPELINE_JOB.getRecordType(), dsl);
        JooqDataStore<com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineSecretRecord> secretStore =
                new JooqDataStore<>(PIPELINE_SECRET.getRecordType(), dsl);
        JooqDataStore<NotificationRecord> notifStore = new JooqDataStore<>(NOTIFICATION.getRecordType(), dsl);
        PipelineExecutionService service = new PipelineExecutionService(
                pipelineStore, jobStore, secretStore, notifStore, new GitService(tempWorkspace), transactions, List.of(new LocalProcessStepRunner())
        );

        var secret = secretStore.newInstance();
        secret.setRepositoryId(1);
        secret.setName("MY_API_SECRET");
        secret.setSecretValue("super-secret-value-999");
        secretStore.insertRecord(secret);

        boolean isWindows = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
        String printEnvCmd = isWindows ? "echo token=%MY_API_SECRET%" : "echo token=$MY_API_SECRET";

        PipelineRecord pipeline = pipelineStore.newInstance();
        pipeline.setRepositoryId(1);
        pipeline.setName("Secret Masking Pipeline");
        pipeline.setTriggerBranch("main");
        pipeline.setStatus(PipelineStatus.PENDING);
        pipelineStore.insertRecord(pipeline);

        PipelineJobRecord step = jobStore.newInstance();
        step.setPipelineId(pipeline.getId());
        step.setStepOrder(1);
        step.setStage("deploy");
        step.setName("Deploy with Secret");
        step.setCommand(printEnvCmd);
        step.setStatus(PipelineStatus.PENDING);
        jobStore.insertRecord(step);

        PipelineRecord result = service.executePipeline(pipeline.getId());
        assertEquals(PipelineStatus.SUCCESS, result.getStatus());

        PipelineJobRecord updated = jobStore.getRecordById(step.getId());
        assertFalse(updated.getLogOutput().contains("super-secret-value-999"), "Secret must be masked in logs");
        assertTrue(updated.getLogOutput().contains("token=***"), "Expected masked secret placeholder in: " + updated.getLogOutput());

        List<String> podmanCmd = PodmanStepRunner.buildPodmanCommand(
                "podman", "alpine:latest", "env", tempWorkspace,
                java.util.Map.of("MY_API_SECRET", "super-secret-value-999")
        );
        assertTrue(podmanCmd.contains("-e"));
        assertTrue(podmanCmd.contains("MY_API_SECRET=super-secret-value-999"));
    }
}
