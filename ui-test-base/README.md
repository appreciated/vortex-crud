# Shared browser tests

The browser tests of core. The abstract tests hold the logic, and [jpa](../jpa/README.md) and [jooq](../jooq/README.md) extend each of them with their configuration and SQL data. This module isn't published. Back to the [main README](../README.md).

- `tests`: the abstract tests, one per route or field type
- `ReadmeScreenshots`: takes the screenshots of the READMEs

`BaseUITest` and other helpers for your own application are in [vortex-forge-test](../test/README.md).

```bash
sh ./gradlew :jooq:test --tests '*JooqGridTest'
```
