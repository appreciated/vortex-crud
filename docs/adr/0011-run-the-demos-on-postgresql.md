# 11. Run the demos on PostgreSQL

Accepted, 2026-12. [All decisions](README.md)

## Context

SQLite made the demos easy to start, but hid problems with paging, search and concurrent writes that applications have with a database server.

## Decision

The five demos use PostgreSQL, which Gradle starts in a container. The two technical examples stay on SQLite.

## Consequences

- The demos need Podman, Docker or a server of your own.
- The datastore tests can run on both databases. Queries always end with the ID as sort order, because PostgreSQL returns rows in no fixed order otherwise.
- `performance-test` measures the demos with realistic amounts of data.
