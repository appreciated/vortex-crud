# 7. Check the configuration at startup

Accepted, 2026-07. [All decisions](README.md)

## Context

Mistakes in the configuration, such as unknown fields, roles or texts, only showed up when somebody opened the page.

## Decision

Validators check the whole configuration at startup, and the application refuses to start with invalid fields. Errors at runtime surface instead of turning into empty results.

## Consequences

- Most mistakes are found by a single test that starts the application.
- A new option that can be configured wrongly needs a check.
- Keys that core uses itself are declared with `@UsesI18nKeys`, because the check can't find them otherwise.
