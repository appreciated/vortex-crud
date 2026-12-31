# 12. Require Java 25

Accepted, 2026-12. [All decisions](README.md)

## Context

JGit 8, which Mergeyard uses, no longer runs on Java 21. The framework had no users yet who would have to upgrade.

## Decision

All modules are compiled for Java 25, and Gradle runs on the same version.

## Consequences

- Applications need Java 25 as well.
- `gradle-daemon-jvm.properties` and the version catalog have to be changed together. With an older Java, the Vaadin plugin leaves styles and fonts out of the frontend without an error.
