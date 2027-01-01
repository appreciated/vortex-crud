package com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_forge.core.config.model.NotificationParameters;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.core.workflow.WorkflowDataStore;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.PipelineStatus;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.NotificationRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineJobRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqWorkflowDataStore;
import org.jooq.TableField;

import java.time.LocalDateTime;

import static com.github.appreciated.vortex_forge.demo.devplatform.enums.PipelineStatus.*;
import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.PIPELINE;
import static com.github.appreciated.vortex_forge.demo.devplatform.jooq.Tables.PIPELINE_JOB;

public final class PipelineWorkflow {
    private PipelineWorkflow() {}

    /** Guards a pipeline store, so the forms and the execution service follow the same lifecycle. */
    public static WorkflowDataStore<TableField<PipelineRecord, ?>, PipelineRecord, PipelineStatus> guard(
            JooqDataStore<PipelineRecord> pipelines,
            JooqDataStore<PipelineJobRecord> jobs,
            JooqDataStore<NotificationRecord> notifications,
            VortexTransactions transactions) {
        return JooqWorkflowDataStore.of(pipelines, PIPELINE.STATUS, StateWorkflow.<PipelineStatus, PipelineRecord>builder()
                .transitionsWhen((from, to) -> to == RUNNING, step -> {})
                .transitionsWhen((from, to) -> to == CANCELLED && (from == PENDING || from == RUNNING), step -> step
                        .action(transition -> cancelJobs(transition.context(), jobs)))
                .transitionsWhen((from, to) -> from == RUNNING && (to == SUCCESS || to == FAILED), step -> step
                        .action(transition -> notifyTrigger(transition.context(), notifications)))
                .build(), transactions);
    }

    private static void cancelJobs(PipelineRecord pipeline, JooqDataStore<PipelineJobRecord> jobs) {
        jobs.getRecordsFromTableWhereColumnEquals(PIPELINE_JOB.PIPELINE_ID, pipeline.getId(), 0, 500)
                .forEach(job -> cancelJob(job, jobs));
    }

    static void cancelJob(PipelineJobRecord job, JooqDataStore<PipelineJobRecord> jobs) {
        var previous = job.getStatus();
        if (previous == PENDING || previous == RUNNING) {
            job.setStatus(CANCELLED);
            job.setFinishedAt(LocalDateTime.now());
            jobs.updateRecordByIdIfUnchanged(job, PIPELINE_JOB.STATUS, previous);
        }
    }

    private static void notifyTrigger(PipelineRecord pipeline, JooqDataStore<NotificationRecord> notifications) {
        if (pipeline.getTriggeredBy() == null) {
            return;
        }
        NotificationRecord notification = notifications.newInstance();
        notification.setUserId(pipeline.getTriggeredBy());
        notification.setMessage(pipeline.getStatus() == SUCCESS ? "notification.pipeline-succeeded" : "notification.pipeline-failed");
        notification.setMessageParameters(NotificationParameters.of(pipeline.getName(), pipeline.getTriggerBranch()));
        notification.setLink("/repositories/" + pipeline.getRepositoryId() + "/pipelines/" + pipeline.getId());
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now());
        notifications.insertRecord(notification);
    }
}
