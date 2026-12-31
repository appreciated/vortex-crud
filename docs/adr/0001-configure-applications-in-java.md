# 1. Configure applications in Java

Accepted, 2024-12. [All decisions](README.md)

## Context

Early versions described applications in HOCON files, and the first concept also planned configuration stored in the database. Fields and tables were plain names there.

## Decision

Applications are configured in Java with builders. A `VortexCrudConfigurationProvider` returns the `Application`, which is built once at startup.

## Consequences

- The compiler and the IDE check the configuration, and with jOOQ also the tables and columns.
- Callbacks such as filters and form logic are plain Java.
- A change needs a restart. Everything that depends on the user or the time has to be a callback.
- Users can only change what an application stores as data, such as custom fields and editable workflows.
