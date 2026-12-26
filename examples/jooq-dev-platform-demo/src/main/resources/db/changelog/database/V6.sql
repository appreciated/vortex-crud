-- liquibase formatted sql

-- changeset dev-platform-demo:60
CREATE TABLE pipeline (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    name VARCHAR(200) NOT NULL,
    trigger_branch VARCHAR(100) DEFAULT 'main',
    commit_hash VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    triggered_by INTEGER,
    definition_yaml TEXT,
    started_at TEXT,
    finished_at TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    FOREIGN KEY (triggered_by) REFERENCES users(id)
);

-- changeset dev-platform-demo:61
CREATE TABLE pipeline_job (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    pipeline_id INTEGER NOT NULL,
    step_order INTEGER NOT NULL DEFAULT 1,
    stage VARCHAR(64) NOT NULL DEFAULT 'build',
    name VARCHAR(200) NOT NULL,
    container_image VARCHAR(200),
    command TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    exit_code INTEGER,
    duration_ms INTEGER,
    log_output TEXT,
    started_at TEXT,
    finished_at TEXT,
    FOREIGN KEY (pipeline_id) REFERENCES pipeline(id) ON DELETE CASCADE
);

-- changeset dev-platform-demo:62
INSERT INTO pipeline (repository_id, name, trigger_branch, commit_hash, status, triggered_by, definition_yaml, started_at, finished_at) VALUES
(1, 'CI Build & Test', 'main', 'a1b2c3d4', 'SUCCESS', 1, 'steps:
  - name: Compile Sources
    group: build
    image: eclipse-temurin:21-jdk-alpine
    commands:
      - echo Compiling vortex-crud modules...
  - name: Run Unit Tests
    group: test
    image: eclipse-temurin:21-jdk-alpine
    commands:
      - echo Running JUnit 5 test suite...
  - name: Assemble Artifacts
    group: package
    image: eclipse-temurin:21-jdk-alpine
    commands:
      - echo Packaging release JARs...', '2026-03-01T12:00:00', '2026-03-01T12:01:12'),
(1, 'Nightly Security Audit', 'main', 'a1b2c3d4', 'PENDING', 1, 'steps:
  - name: Dependency Check
    group: audit
    image: alpine:latest
    commands:
      - echo Checking dependencies for CVEs...
  - name: Publish Summary
    group: report
    image: alpine:latest
    commands:
      - echo Publishing audit summary...', NULL, NULL);

-- changeset dev-platform-demo:63
INSERT INTO pipeline_job (pipeline_id, step_order, stage, name, container_image, command, status, exit_code, duration_ms, log_output, started_at, finished_at) VALUES
(1, 1, 'build', 'Compile Sources', 'eclipse-temurin:21-jdk-alpine', 'echo Compiling vortex-crud modules...', 'SUCCESS', 0, 1240, 'Compiling vortex-crud modules...\nBUILD SUCCESSFUL', '2026-03-01T12:00:00', '2026-03-01T12:00:02'),
(1, 2, 'test', 'Run Unit Tests', 'eclipse-temurin:21-jdk-alpine', 'echo Running JUnit 5 test suite...', 'SUCCESS', 0, 3420, 'Running JUnit 5 test suite...\nAll tests passed.', '2026-03-01T12:00:02', '2026-03-01T12:00:06'),
(1, 3, 'package', 'Assemble Artifacts', 'eclipse-temurin:21-jdk-alpine', 'echo Packaging release JARs...', 'SUCCESS', 0, 890, 'Packaging release JARs...\nDone.', '2026-03-01T12:00:06', '2026-03-01T12:00:07'),
(2, 1, 'audit', 'Dependency Check', 'alpine:latest', 'echo Checking dependencies for CVEs...', 'PENDING', NULL, NULL, NULL, NULL, NULL),
(2, 2, 'report', 'Publish Summary', 'alpine:latest', 'echo Publishing audit summary...', 'PENDING', NULL, NULL, NULL, NULL, NULL);
