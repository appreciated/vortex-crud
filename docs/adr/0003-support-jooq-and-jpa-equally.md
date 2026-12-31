# 3. Support jOOQ and JPA equally

Accepted, 2024-12. [All decisions](README.md)

## Context

Projects have usually settled on one of the two. The core should not depend on either.

## Decision

`core` only knows `VortexCrudDataStore`. The modules `jooq` and `jpa` implement it and add builders. Features of the core work with both.

## Consequences

- The type parameters `ModelClass`, `FieldType` and `RepositoryType` run through the whole core.
- Browser tests are written once in `ui-test-base` and run with both. Both SQLite examples show the same application.
- A feature that only one of the two can offer needs a good reason.
