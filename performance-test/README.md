# Performance Tests

The `performance-test` module starts the packaged example applications, reads their configured pages, API resources, and datastores, and measures them under realistic database sizes. OpenTelemetry traces record which SQL statements each request triggers.

Back to the [main README](../README.md).

## Running

```bash
sh ./gradlew :performance-test:fader                      # Measure one example
sh ./gradlew :performance-test:performanceTest            # Measure all examples (~80 minutes)
sh ./gradlew :performance-test:fader -Psizes=50,1000      # Custom database sizes in MB
```

Performance tests are not part of `./gradlew check`.

## What Is Measured

Each example is measured with databases of 100, 250, and 500 MB generated from copies of its sample data (calendars show ~200 entries per week at every size).

Reports are written to `performance-test/build/reports/performance` and highlight:
- Pages or queries that degrade as data grows
- Repeated and slow SQL statements (N+1 queries)
- Foreign-key references without an index
- Runtime errors
- Retained memory after leaving a page (note: for image-heavy pages, retained memory is overstated by up to ~50 KB per visit because the test tracks visited image URLs; the packaged app does not)

With JPA, configure `spring.jpa.properties.hibernate.default_batch_fetch_size=50` so list views do not issue one query per record for each relation.
