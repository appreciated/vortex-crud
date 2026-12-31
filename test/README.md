# Test helpers

`vortex-forge-test` contains helpers for the tests of your application. Back to the [main README](../README.md).

```kotlin
testImplementation("com.github.appreciated.vortex-forge:vortex-forge-test:X.Y.Z")
```

| Helper | Purpose |
| --- | --- |
| `BaseUITest` | Starts the application and opens it in Chromium with Playwright |
| `PlaywrightTraceExtension` | Keeps a Playwright trace when a browser test fails, already active in `BaseUITest` |
| `OwnDatabase` | Gives a test its own empty PostgreSQL database and drops it afterwards |
| `ApiContract` | Compares the API description with the committed one |
| `SourceTexts` | Finds missing translations of keys used in custom pages, emails and SQL |

## Browser tests

```java
@ContextConfiguration(initializers = OwnDatabase.class)
class ProjectsTest extends BaseUITest {
    @Test
    void showsProjects() {
        navigateTo("projects");
        waitForElementContainingText("vaadin-grid-cell-content", "Website");
    }
}
```

The application runs in production mode, so build the frontend first (`vaadinBuildFrontend`). Set `ui-test.headless=false` to watch the browser. If the application requires a login, sign in first.

`OwnDatabase` needs the right to create databases on the server of `spring.datasource.url`.

## API contracts

```java
ApiContract.verifyJson(Path.of("src/test/api/openapi.json"), openApiJson);
ApiContract.verify(Path.of("src/test/api/schema.graphqls"), graphQlSchema);
```

The test fails when the API changes. Run it with `UPDATE_API_CONTRACT=true` to accept an intended change. How to support older clients is described under [API versions](../api/README.md#api-versions).

## Missing texts

```java
assertEquals(Set.of(), SourceTexts.missing("my_i18n", Locale.ENGLISH, Locale.GERMAN));
```

`ConfigurationI18nValidator` of core checks the texts of the configuration. `SourceTexts` covers the keys in your own code.
