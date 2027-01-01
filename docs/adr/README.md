# Architecture Decision Records

Why Vortex Forge is built the way it is. Back to the [main README](../../README.md).

Records 1 to 12 were written afterwards, on 2026-12-31, from the code and the Git history. Their dates tell when the change was made.

| | Decision | Date |
| --- | --- | --- |
| 1 | [Configure applications in Java](0001-configure-applications-in-java.md) | 2024-12 |
| 2 | [Reference factories and datastores as instances](0002-reference-factories-and-datastores-as-instances.md) | 2025-12 |
| 3 | [Support jOOQ and JPA equally](0003-support-jooq-and-jpa-equally.md) | 2024-12 |
| 4 | [Write only through the datastore](0004-write-only-through-the-datastore.md) | 2025-11 |
| 5 | [Bind workflows to the datastore](0005-bind-workflows-to-the-datastore.md) | 2026-12 |
| 6 | [Guard shared data in the database](0006-guard-shared-data-in-the-database.md) | 2026-12 |
| 7 | [Check the configuration at startup](0007-check-the-configuration-at-startup.md) | 2026-07 |
| 8 | [Keep texts out of core](0008-keep-texts-out-of-core.md) | 2026-12 |
| 9 | [Publish APIs explicitly and with versions](0009-publish-apis-explicitly-and-with-versions.md) | 2026-12 |
| 10 | [Sign in API clients with keys only](0010-sign-in-api-clients-with-keys-only.md) | 2026-12 |
| 11 | [Run the demos on PostgreSQL](0011-run-the-demos-on-postgresql.md) | 2026-12 |
| 12 | [Require Java 25](0012-require-java-25.md) | 2026-12 |
| 13 | [Name the project Vortex Forge](0013-name-the-project-vortex-forge.md) | 2026-12 |
| 14 | [Separate tenants in the datastore](0014-separate-tenants-in-the-datastore.md) | 2027-01 |
| 15 | [Record changes and keep deleted records in the datastore](0015-record-changes-in-the-datastore.md) | 2027-01 |

## Add a decision

Write a record when a decision is hard to change later or surprises people who read the code. Copy an existing file, use the next number, and keep the three sections to a few sentences. Don't rewrite old records: when a decision changes, add a new one and link it from the old one.
