# 8. Keep texts out of core

Accepted, 2026-12. [All decisions](README.md)

## Context

Core contained fixed English texts. Datastores and workflows reject changes without knowing the language of the user.

## Decision

Core only uses message keys. `HookValidationException.ofKey` carries the key and its parameters, and the view translates it.

## Consequences

- Applications are fully translatable and have to provide the texts of the features they use.
- The startup check and the `SmokeTest` of the examples report missing texts.
- Notifications are stored as a key and shown in the language of the reader.
