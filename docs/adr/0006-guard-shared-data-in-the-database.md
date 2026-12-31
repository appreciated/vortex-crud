# 6. Guard shared data in the database

Accepted, 2026-12. [All decisions](README.md)

## Context

Two users can buy the last item or book the same appointment at the same moment. A check in Java before the write doesn't prevent that.

## Decision

`VortexCrudTransactions` lets writes to several datastores commit together. Shared rules are enforced with constraints or with conditional updates (`updateRecordByIdIfUnchanged`).

## Consequences

- A conditional update tells whether it changed the record, and the caller has to handle the case that it did not.
- Validators such as `FormValidator.unique` only give early feedback.
- Applications don't put `@Transactional` on CRUD operations.
