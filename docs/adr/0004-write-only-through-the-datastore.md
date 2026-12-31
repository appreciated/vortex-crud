# 4. Write only through the datastore

Accepted, 2025-11. [All decisions](README.md)

## Context

Rules in a view don't protect against another view, an action or an API that changes the same record.

## Decision

All writes go through `VortexCrudDataStore`, where hooks, workflows and `visibleRecords` are enforced. Custom pages may read with jOOQ or JPA directly when they need joins or aggregates.

## Consequences

- A rule is defined once and holds for forms, boards, actions, REST and GraphQL.
- Direct reads skip the datastore, so such a page has to apply its access rules itself.
- The datastore stays small. It is no general query API.
- Applications don't need repositories or services for plain CRUD.
