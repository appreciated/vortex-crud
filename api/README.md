# vortex-crud API (REST & GraphQL)

Publish selected datastore fields as REST (`api:rest`) and GraphQL (`api:graphql`) APIs with the same roles, validators, hooks, and workflows as the UI.

Back to the [main README](../README.md).

## Publishing Resources

Add one or both modules and list the resources to expose. Nothing is exposed by default:

```kotlin
implementation(project(":api:rest"))
implementation(project(":api:graphql"))
```

```java
JooqApplication.builder()
    .apiResources(Map.of(
        "projects", JooqApiResource.builder()
            .dataStoreConfig(projectsConfig)
            .fields(List.of(
                ApiResourceField.of(PROJECTS.NAME, "name"),
                ApiResourceField.of(PROJECTS.TAGS_MULTI, "tags"),
                ApiResourceField.readOnly(PROJECTS.UPDATED_AT, "updatedAt")))
            .operations(Set.of(ApiOperation.CREATE, ApiOperation.UPDATE))
            .writeRoles(List.of("admin", "manager"))
            .build()))
```

- **Fields** have a public name so columns can be renamed without breaking clients. Passwords and custom field types cannot be published.
- **Operations** are read-only unless listed. Updates only modify the fields sent.
- **Rules**: roles, required fields, validators, hooks, `filters`, and datastore [workflows](../core/README.md#state-workflows) apply just like in the UI.
- **With JPA**, use `JpaApiResource` and property names instead of columns.

| | REST | GraphQL |
| --- | --- | --- |
| **Address** | `/api/rest/projects`, `/api/rest/projects/1` | `POST /api/graphql` |
| **Read** | `GET`, with `page`, `size` (up to 200) and `filter.name=Alpha` | `projects(page, size, filter)`, `projectsById(id)` |
| **Write** | `POST`, `PATCH`, `DELETE` | `createProjects`, `updateProjects`, `deleteProjects` |
| **Errors** | Status code and problem details, with invalid fields in `errors` | `extensions.code` and `extensions.fields` |
| **Schema** | `/api/rest/openapi.json` | `/api/graphql/schema.graphqls` |

```bash
curl -H "Authorization: Bearer demo-key-max" "http://localhost:8080/api/rest/projects?size=2"
```

## API Keys

API clients only authenticate with an API key (`Authorization: Bearer <key>`), never with a password or UI session. Configure the key table on `LocalIdentityAndAccessManagement` (only hashes are stored):

```java
LocalIdentityAndAccessManagement.builder()
    .apiKeys(new ApiKeys<>(userApiKeyConfig,
        USER_API_KEY.USER_ID, USER_API_KEY.KEY_HASH, USER_API_KEY.TITLE, USER_API_KEY.CREATED_AT))
```

Expose `ApiKeysView` so users can manage their own keys (a new key is shown only once), or create keys programmatically with `ApiKey.create(...)`:

```java
routes.put("api-keys", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
    .title("api-keys.title")
    .section((context, query) -> new ApiKeysView<>(context))
    .build());
```

## <a name="api-versions">API Versions</a>

Published resources always describe the newest version. Declare breaking changes like a changelog so older clients' requests and responses are converted automatically for both REST and GraphQL:

```java
.apiVersions(ApiVersions.startingWith("2026-12-01")
    .version("2027-01-15", changes -> changes
        .renameField("tasks", "assignee", "assignedTo"))
    .version("2027-03-01", changes -> changes
        .removeField("projects", "budget", ApiFieldType.DECIMAL, project -> null)
        .requireField("tasks", "priority", "MEDIUM")))
```

- Clients send their version in the `Api-Version` header; without it, they receive the oldest version.
- New optional fields need no entry.
- Commit OpenAPI snapshots and compare them against the running app using `ApiContract.verifyJson(...)` from [ui-test-base](../ui-test-base/README.md). Accept intentional changes with `UPDATE_API_CONTRACT=true`. See `AbstractApiTest` and [examples/jooq-sqlite-example/src/test/api](../examples/jooq-sqlite-example/src/test/api).
