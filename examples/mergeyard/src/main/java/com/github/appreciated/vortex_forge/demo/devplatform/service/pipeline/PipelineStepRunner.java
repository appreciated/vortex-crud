package com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineJobRecord;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;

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
     * Executes the job inside the given workspace directory with injected environment variables / secrets.
     */
    StepResult execute(PipelineJobRecord job, Path workingDirectory, Map<String, String> environment);

    /**
     * Convenience overload without extra environment variables.
     */
    default StepResult execute(PipelineJobRecord job, Path workingDirectory) {
        return execute(job, workingDirectory, Collections.emptyMap());
    }
}
