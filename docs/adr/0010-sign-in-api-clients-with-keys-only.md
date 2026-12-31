# 10. Sign in API clients with keys only

Accepted, 2026-12. [All decisions](README.md)

## Context

API clients could sign in with the password of a user. Programs would then have to store passwords.

## Decision

APIs accept only `Authorization: Bearer <key>`. Users create their keys in `ApiKeysView`, and the database holds only hashes.

## Consequences

- Passwords and browser sessions don't work for the API.
- A key has the rights of its user and can be revoked alone.
- An application with `apiResources` has to configure `apiKeys(...)`, or it doesn't start.
- OIDC tokens are on the [roadmap](../../ROADMAP.md).
