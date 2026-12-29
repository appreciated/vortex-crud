# vortex-crud Security & Authentication

Optional security modules for authentication, user management, API keys, and role-based access control:

- `security:core`: Security framework integration, login/sign-up views, password hashing, and API key sign-in.
- `security:userstore-local`: Users and roles stored in the application's database.
- `security:oidc`: Sign-in with an OpenID Connect provider (Keycloak, Entra ID, Okta, Authentik, etc.).

Back to the [main README](../README.md).

## Configuration Example

```java
.identityAndAccessManagement(
    LocalIdentityAndAccessManagement.builder()
        .dataStoreConfig(userDataStoreConfig)
        .availableRoles(Roles.builder().roles(List.of("user", "manager", "admin", "guest")).build())
        .defaultReadRoles(List.of("user"))
        .defaultWriteRoles(List.of("admin"))
        .signUpEnabled(true)
        .signUpRole("user") // Optional. Without it, new users have no role and must be approved first
        .loginView(LoginView.class)
        .signUpView(SignUpView.class)
        .username(JpaFormElement.builder("username", "labels.username").build())
        .password(JpaFormElement.builder("passwordHash", "labels.password").build())
        .signUpFields(List.of(
            JpaFormElement.builder("firstName", "labels.firstName")
                .readOnlyForRoles(List.of("guest"))
                .build(),
            JpaFormElement.builder("lastName", "labels.lastName").build()
        ))
        .build()
)
```

## Role Enums and Contextual Roles

Use an enum implementing `ApplicationRole` for compiler-checked role names:

```java
import com.github.appreciated.vortex_crud.core.config.model.ApplicationRole;

enum AppRole implements ApplicationRole {
    ADMIN, MANAGER, VIEWER
}
```

Pass `ApplicationRole.roles(AppRole.ADMIN, AppRole.MANAGER)` to `writeRoles` or any other role-list builder, and `AppRole.VIEWER.roleName()` to `signUpRole`. Enum names default to lowercase strings (`admin`), matching existing string configuration and stored role names.

When IAM is enabled, declare global roles with `availableRoles(Roles.builder().roles(...).build())`. Add `.contextualRoles(List.of("owner"))` for names returned per record by a role resolver (such as a project's owner). Startup checks all role references; `signUpRole` and `readOnlyForRoles` require global roles.

## <a name="disable-users">Disable Users</a>

Administrators can lock out a user by naming a boolean column of the user table and adding it to the user form:

```java
LocalIdentityAndAccessManagement.builder()
    .disabledField(USERS.DISABLED)
```

A disabled user cannot sign in with a password or OpenID Connect, and APIs reject their password and keys. Open sessions end on the next request. Nothing is deleted, so re-enabling the user restores old passwords and keys unless they are rotated first. [Mergeyard](../examples/mergeyard/README.md) handles this via `formLogic` on the user form.

## Passwords in Forms

The column named in `.password(...)` is hashed whenever a form saves it. Forms never show the stored hash, and an empty field keeps the current password. Code writing directly to the datastore must hash passwords with the `PasswordEncoder` bean.

## <a name="sign-in-with-openid-connect">Sign in with OpenID Connect</a>

With `security:oidc`, users sign in at an OIDC provider instead of with a local password:

```kotlin
implementation(project(":security:oidc"))
```

```properties
spring.security.oauth2.client.registration.keycloak.client-id=my-app
spring.security.oauth2.client.registration.keycloak.client-secret=...
spring.security.oauth2.client.registration.keycloak.scope=openid,profile,email
spring.security.oauth2.client.provider.keycloak.issuer-uri=https://login.example.com/realms/my-realm

vortex-crud.oidc.registration=keycloak
# Default: roles
vortex-crud.oidc.roles-claim=realm_access.roles
# Default: preferred_username
vortex-crud.oidc.username-claim=preferred_username
```

Configure `externalLogin(...)` on `LocalIdentityAndAccessManagement`:

```java
LocalIdentityAndAccessManagement.builder()
    .externalLogin(new ExternalLogin<>(USERS.EXTERNAL_ID, USERS.EXTERNAL_ROLES, USERS.LAST_SIGN_IN_AT, Duration.ofDays(30), Map.of(
        USERS.FIRST_NAME, "given_name",
        USERS.LAST_NAME, "family_name")))
```

- **Users** are created on first sign-in and matched by permanent external ID thereafter.
- **Roles** come from the provider on every sign-in (in addition to local roles) and must be declared in `availableRoles`; sign-in is rejected if no matching role is present.
- **Login and sign-up pages** of the framework are disabled, and logout ends the provider session.
- **API clients** still use API keys with the roles of the last sign-in; keys stop working once the last sign-in is older than the configured duration, or immediately if you [disable the user](#disable-users).

[Mergeyard](../examples/mergeyard/README.md#sign-in-with-keycloak) has a complete Keycloak example.

For other providers (such as SAML or LDAP), declare your own `SecurityFilterChain` bean named `securityFilterChain` and set `externalLogin(...)`.

## Granular Permissions

- **Route Level**: `.writeRoles(...)` and `.readOnlyRoles(...)` on routes. Submenu pages require access to both submenu and page. Menus only show accessible routes.
- **Field Level**: `.readOnlyForRoles(...)` or `.readOnly(true)` on form elements.
- **Form Level**: `.readOnly(true)`, `.isDeleteButtonHidden(true)`, or record-dependent `.editableWhen(...)` on `FormRoute`.
- **Record Level**: Pass a `visibleRecords` condition (`Supplier<Condition>` in [jOOQ](../jooq/README.md) or `Specification` in [JPA](../jpa/README.md)) to the datastore so every query, search, and API request is scoped. Background tasks need their own datastore without `visibleRecords`.
- **Public Views**: For a standalone guest view with IAM enabled, use both `@AnonymousAllowed` and `Application.publicViews`. For a `PageRoute`, set `publicAccess(true)`.

## Architectural Note

`vortex-crud` uses `VortexCrudDataStore` for user management. **Do not** create custom `UserDetailsService` implementations or custom Spring Data repository methods. See `SignUpView.java` in `security:core` for a reference implementation.
