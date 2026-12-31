package com.github.appreciated.vortex_forge.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.PipelineJobRecord;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Daemonless, rootless OCI container step runner backed by <strong>Podman</strong>.
 * <p>
 * Runs each {@link PipelineJobRecord} inside a fresh ephemeral container ({@code podman run --rm})
 * with the repository workspace mounted at {@code /workspace}, capturing combined stdout/stderr
 * and exit code with zero Docker daemon dependency.
 */
public class PodmanStepRunner implements PipelineStepRunner {

    public static final String DEFAULT_IMAGE = "alpine:latest";

    private final String podmanBinary;
    private final long timeoutSeconds;
    private volatile Boolean podmanAvailable;

    public PodmanStepRunner() {
        this("podman", 300);
    }

    public PodmanStepRunner(String podmanBinary, long timeoutSeconds) {
        this.podmanBinary = podmanBinary;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public String name() {
        return "podman";
    }

    @Override
    public boolean canExecute(PipelineJobRecord job) {
        return job.getCommand() != null
                && !job.getCommand().isBlank()
                && job.getContainerImage() != null
                && !job.getContainerImage().isBlank()
                && isPodmanAvailable();
    }

    public boolean isPodmanAvailable() {
        if (podmanAvailable == null) {
            try {
                Process p = new ProcessBuilder(podmanBinary, "--version")
                        .redirectErrorStream(true)
                        .start();
                boolean done = p.waitFor(5, TimeUnit.SECONDS);
                podmanAvailable = done && p.exitValue() == 0;
            } catch (Exception e) {
                podmanAvailable = false;
            }
        }
        return podmanAvailable;
    }

    @Override
    public StepResult execute(PipelineJobRecord job, Path workingDirectory, java.util.Map<String, String> environment) {
        long start = System.currentTimeMillis();
        try {
            if (workingDirectory != null) {
                Files.createDirectories(workingDirectory);
            }
            String image = (job.getContainerImage() != null && !job.getContainerImage().isBlank())
                    ? job.getContainerImage().trim()
                    : DEFAULT_IMAGE;
            List<String> cmd = buildPodmanCommand(podmanBinary, image, job.getCommand(), workingDirectory, environment);
            return LocalProcessStepRunner.runProcess(cmd, workingDirectory, java.util.Collections.emptyMap(), start, timeoutSeconds);
        } catch (Exception e) {
            return new StepResult(-1, "Podman runner error: " + e.getMessage(), System.currentTimeMillis() - start);
        }
    }

    public static List<String> buildPodmanCommand(String podmanBinary,
                                                  String image,
                                                  String script,
                                                  Path workingDirectory) {
        return buildPodmanCommand(podmanBinary, image, script, workingDirectory, java.util.Collections.emptyMap());
    }

    public static List<String> buildPodmanCommand(String podmanBinary,
                                                  String image,
                                                  String script,
                                                  Path workingDirectory,
                                                  java.util.Map<String, String> environment) {
        List<String> cmd = new ArrayList<>();
        cmd.add(podmanBinary);
        cmd.add("run");
        cmd.add("--rm");
        if (workingDirectory != null) {
            cmd.add("-v");
            cmd.add(workingDirectory.toAbsolutePath() + ":/workspace");
            cmd.add("-w");
            cmd.add("/workspace");
        }
        if (environment != null) {
            for (var entry : environment.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().isBlank() && entry.getValue() != null) {
                    cmd.add("-e");
                    cmd.add(entry.getKey() + "=" + entry.getValue());
                }
            }
        }
        cmd.add(image);
        cmd.add("sh");
        cmd.add("-c");
        cmd.add(script);
        return cmd;
    }
}
