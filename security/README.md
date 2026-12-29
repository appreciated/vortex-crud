# vortex-crud Security & Authentication

Optional security modules: `security:core` (login/sign-up views, password hashing, API keys), `security:userstore-local` (users and roles in your DB), and `security:oidc` (OpenID Connect providers).

Back to the [main README](../README.md).

## IAM Configuration

```java
.identityAndAccessManagement(
    LocalIdentityAndAccessManagement.builder()
        .dataStoreConfig(userDataStoreConfig)
        .availableRoles(Roles.builder().roles(List.of("user", "manager", "admin", "guest")).build())
        .defaultReadRoles(List.of("user"))
        .defaultWriteRoles(List.of("admin"))
        .signUpEnabled(true)
        .signUpRole("user") // optional; without it, new users need approval
        .loginView(LoginView.class)
        .signUpView(SignUpView.class)
        .username(JpaFormElement.builder("username", "labels.username").build())
        .password(JpaFormElement.builder("passwordHash", "labels.password").build())
        .build()
)
```

## Role Enums & Contextual Roles

Implement `ApplicationRole` on an enum for compiler-checked role names:

```java
enum AppRole implements ApplicationRole { ADMIN, MANAGER, VIEWER }
// .writeRoles(ApplicationRole.roles(AppRole.ADMIN, AppRole.MANAGER))
// .signUpRole(AppRole.VIEWER.roleName())
```

Enum names default to lowercase strings (`admin`), matching string configs and stored role names. Declare per-record roles (resolved dynamically, e.g. `"owner"`) via `Roles.builder().roles(...).contextualRoles(List.of("owner")).build()`. Startup validates all role references; `signUpRole` and `readOnlyForRoles` require global roles.

## <a name="disable-users">Disable Users</a> & Passwords

- **Disable users**: Set `.disabledField(USERS.DISABLED)` and add it to the user form. Disabled users cannot sign in (password or OIDC), API keys are rejected, and open sessions end on the next request. Re-enabling restores prior credentials unless rotated first (see [Mergeyard](../examples/mergeyard/README.md)).
- **Passwords**: The `.password(...)` field is hashed on form save, never shown back, and left unchanged when empty. Direct datastore writes must hash passwords with the `PasswordEncoder` bean.

## <a name="sign-in-with-openid-connect">Sign in with OpenID Connect</a>

Add `implementation(project(":security:oidc"))`, configure the Spring OAuth2 client (`vortex-crud.oidc.registration`, optional `roles-claim` and `username-claim`), and wire `externalLogin(...)`:

```java
LocalIdentityAndAccessManagement.builder()
    .externalLogin(new ExternalLogin<>(USERS.EXTERNAL_ID, USERS.EXTERNAL_ROLES, USERS.LAST_SIGN_IN_AT, Duration.ofDays(30), Map.of(
        USERS.FIRST_NAME, "given_name",
        USERS.LAST_NAME, "family_name")))
```

Users are provisioned on first sign-in and matched by external ID; roles come from the provider on each sign-in (must exist in `availableRoles`); local login/sign-up views are disabled; API keys remain valid for the configured duration after last sign-in (or until the user is disabled). See [Mergeyard's Keycloak setup](../examples/mergeyard/README.md#sign-in-with-keycloak). For SAML/LDAP, provide a custom `SecurityFilterChain` bean named `securityFilterChain` with `externalLogin(...)`.

## Permissions & Public Views

- **Route**: `.writeRoles(...)`, `.readOnlyRoles(...)`. Menus hide inaccessible routes; submenu pages require access to both submenu and page.
- **Field**: `.readOnlyForRoles(...)` or `.readOnly(true)` on form elements.
- **Form**: `.readOnly(true)`, `.isDeleteButtonHidden(true)`, or record-dependent `.editableWhen(...)`.
- **Record**: Pass a `visibleRecords` condition to [JooqDataStore](../jooq/README.md) or [JpaRepositoryDataStore](../jpa/README.md). Background tasks need a separate datastore without it.
- **Public views**: Standalone guest views need `@AnonymousAllowed` and `Application.publicViews`; `PageRoute` uses `publicAccess(true)`.

> **Note:** User management writes through `VortexCrudDataStore` (see `SignUpView` in `security:core`). Do not implement `UserDetailsService` or custom Spring Data repository methods.
