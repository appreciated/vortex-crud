# 9. Publish APIs explicitly and with versions

Accepted, 2026-12. [All decisions](README.md)

## Context

REST and GraphQL should follow the same rules as the UI, but tables and columns should not become a public contract by accident.

## Decision

Only the fields listed in `apiResources` are published, under their own names and read-only by default. `ApiVersions` translates requests of older clients.

## Consequences

- Columns can be renamed without breaking clients.
- Both APIs share one resource layer on top of the datastores.
- The descriptions are committed and compared in tests, so a changed contract is noticed.
