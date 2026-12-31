package com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineJobRecord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Executes a {@link PipelineJobRecord} directly on the host shell via {@link ProcessBuilder}.
 * Used as a zero-dependency fallback when Podman is not installed or when no container image is specified.
 */
public class LocalProcessStepRunner implements PipelineStepRunner {

    private final long timeoutSeconds;

    public LocalProcessStepRunner() {
        this(60);
    }

    public LocalProcessStepRunner(long timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public String name() {
        return "local";
    }

    @Override
    public boolean canExecute(PipelineJobRecord job) {
        return job.getCommand() != null && !job.getCommand().isBlank();
    }

    @Override
    public StepResult execute(PipelineJobRecord job, Path workingDirectory, java.util.Map<String, String> environment) {
        long start = System.currentTimeMillis();
        try {
            if (workingDirectory != null) {
                Files.createDirectories(workingDirectory);
            }
            List<String> cmd = buildShellCommand(job.getCommand());
            return runProcess(cmd, workingDirectory, environment, start, timeoutSeconds);
        } catch (Exception e) {
            return new StepResult(-1, "Runner error: " + e.getMessage(), System.currentTimeMillis() - start);
        }
    }

    public static List<String> buildShellCommand(String script) {
        boolean isWindows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        return isWindows
                ? List.of("cmd.exe", "/c", script)
                : List.of("sh", "-c", script);
    }

    static StepResult runProcess(List<String> command, Path workingDirectory, java.util.Map<String, String> environment, long startMillis, long timeoutSeconds)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        if (workingDirectory != null) {
            pb.directory(workingDirectory.toFile());
        }
        if (environment != null && !environment.isEmpty()) {
            pb.environment().putAll(environment);
        }
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            return new StepResult(-1, output + "\n[TIMEOUT after " + timeoutSeconds + "s]", System.currentTimeMillis() - startMillis);
        }
        return new StepResult(process.exitValue(), output.trim(), System.currentTimeMillis() - startMillis);
    }
}
