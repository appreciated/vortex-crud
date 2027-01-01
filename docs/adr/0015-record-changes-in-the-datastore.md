# 15. Record changes and keep deleted records in the datastore

Accepted, 2027-01. [All decisions](README.md)

## Context

Large applications have to show who changed a record, and users want deleted records back. Changes come from forms, boards, workflows and APIs. Database triggers would see all of them, but don't know the user, and every database needs its own.

## Decision

Datastores run each write and its hooks in one transaction and report the stored values before and after it to `afterChange` hooks. `AuditLog` is such a hook. It writes one entry per change with the changed fields as JSON into a table of the application.

`withTrash` turns the deletion of a record into a timestamp. All reads of the datastore leave the record out, and a second datastore, `trash()`, finds only deleted ones.

## Consequences

- There is no change without an entry. If the entry can't be written, the change fails too.
- Observed datastores read a record before and after each write. Datastores without such a hook don't.
- Queries that write directly are not recorded, and queries that read directly have to leave out deleted records themselves.
- Entries contain personal data. An application that has to erase a person must clean its audit log as well.
