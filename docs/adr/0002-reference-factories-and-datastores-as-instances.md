# 2. Reference factories and datastores as instances

Accepted, 2025-12. [All decisions](README.md)

## Context

Routes, fields and datastores were first looked up in registries by a key. A missing registration only showed up at runtime.

## Decision

The configuration holds the instances themselves, such as `.dataStoreInstance(store)` or `.listFactory(new ListCollectionFactory<>())`.

## Consequences

- An application replaces a part by passing another object, without registering it.
- The same datastore instance is shared by routes, references and APIs, so its hooks apply everywhere.
- Generic types are long. The `Jooq*` and `Jpa*` builders hide them.
