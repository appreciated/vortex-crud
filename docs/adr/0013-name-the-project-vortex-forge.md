# 13. Name the project Vortex Forge

Accepted, 2026-12. [All decisions](README.md)

## Context

The project was called vortex-crud. It speeds up CRUD applications, but its purpose is broader: it simplifies editing relational data, with workflows, boards, calendars, APIs and custom pages. Vortex alone is already the name of several Java libraries.

## Decision

The project is called Vortex Forge. Modules and packages use `vortex-forge` and `vortex_forge`, and classes only start with `Vortex`, such as `VortexDataStore`.

## Consequences

- The packages of versions up to 0.7.1, published as `vortex-crud`, were deleted. There are no aliases for the old names, because nobody used the framework yet.
- The database script of Mergeyard still contains the old name in its sample data, because Liquibase refuses changed scripts on existing databases.
