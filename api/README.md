# vortex-crud API (REST & GraphQL)

Expose selected datastore fields via `api:rest` and/or `api:graphql` using the same roles, validators, hooks, `filters`, and datastore [workflows](../core/README.md#state-workflows) as the UI.

Back to the [main README](../README.md).

## Publishing Resources

Nothing is exposed unless explicitly listed in `apiResources` (`JooqApiResource` or `JpaApiResource`):

```java
JooqApplication.builder()
    .apiResources(Map.of(
        "projects", JooqApiResource.builder()
            .dataStoreConfig(projectsConfig)
            .fields(List.of(
                ApiResourceField.of(PROJECTS.NAME, "name"),
                ApiResourceField.readOnly(PROJECTS.UPDATED_AT, "updatedAt")))
            .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE))
            .writeRoles(List.of("admin", "manager"))
            .build()))
```

- Fields use explicit public names; passwords and custom field types cannot be published.
- Resources are read-only unless `operations` includes `CREATE`, `UPDATE`, or `DELETE`. Updates patch only the sent fields.

| | REST (`api:rest`) | GraphQL (`api:graphql`) |
| --- | --- | --- |
| **Endpoint** | `/api/rest/<resource>`, `/api/rest/<resource>/<id>` | `POST /api/graphql` |
| **Read** | `GET` with `page`, `size` (≤ 200), `filter.<field>=...` | `<resource>(page, size, filter)`, `<resource>ById(id)` |
| **Write** | `POST`, `PATCH`, `DELETE` | `create<Resource>`, `update<Resource>`, `delete<Resource>` |
| **Schema** | `/api/rest/openapi.json` | `/api/graphql/schema.graphqls` |

## API Keys

API clients authenticate only with `Authorization: Bearer <key>` (never passwords or UI sessions). Configure `apiKeys(...)` on `LocalIdentityAndAccessManagement` (hashes only) and mount `ApiKeysView` in a `PageRoute` (or call `ApiKey.create(...)`). Applications with `apiResources` require IAM and `apiKeys(...)` to start.

## <a name="api-versions">API Versions & Contract Tests</a>

Published resources describe the latest version. Declare breaking changes with `ApiVersions` so older clients (`Api-Version` header; defaults to oldest) are translated automatically:

```java
.apiVersions(ApiVersions.startingWith("2026-12-01")
    .version("2027-01-15", c -> c.renameField("tasks", "assignee", "assignedTo"))
    .version("2027-03-01", c -> c
        .removeField("projects", "budget", ApiFieldType.DECIMAL, p -> null)
        .requireField("tasks", "priority", "MEDIUM")))
```

Verify OpenAPI snapshots in tests with `ApiContract.verifyJson(...)` from [ui-test-base](../ui-test-base/README.md) (update intended changes with `UPDATE_API_CONTRACT=true`; see [examples/jooq-sqlite-example/src/test/api](../examples/jooq-sqlite-example/src/test/api)).
