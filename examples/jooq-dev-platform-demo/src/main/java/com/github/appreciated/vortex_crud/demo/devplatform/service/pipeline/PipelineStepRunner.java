package com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PipelineJobRecord;

import java.nio.file.Path;

/**
 * Pluggable strategy for executing a single CI/CD {@link PipelineJobRecord}.
 * <p>
 * Implementations include {@link PodmanStepRunner} (daemonless rootless OCI containers)
 * and {@link LocalProcessStepRunner} (host shell fallback for environments without Podman).
 */
public interface PipelineStepRunner {

    record StepResult(int exitCode, String logOutput, long durationMs) {
        public boolean isSuccess() {
            return exitCode == 0;
        }
    }

    /**
     * Human-readable runner identifier (e.g. {@code "podman"}, {@code "local"}).
     */
    String name();

    /**
     * Whether this runner is available and can execute the given job.
     */
    boolean canExecute(PipelineJobRecord job);

    /**
     * Executes the job inside the given workspace directory and returns its exit code,
     * combined stdout/stderr output, and elapsed duration in milliseconds.
     */
    StepResult execute(PipelineJobRecord job, Path workingDirectory);
}
