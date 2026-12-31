# 5. Bind workflows to the datastore

Accepted, 2026-12. [All decisions](README.md)

## Context

Status changes were checked in single routes, so other ways to change the status could bypass them.

## Decision

A `StateWorkflow` holds the transitions with their checks and actions. `JooqWorkflowDataStore` and `JpaWorkflowDataStore` bind it to the field and enforce it on every update.

## Consequences

- Kanban boards show the allowed columns from the same definition.
- The change and its actions share a transaction. Emails have to be sent after the commit.
- `DynamicStateWorkflow` reads transitions from a table when users edit them.
