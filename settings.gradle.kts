pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.vaadin.com/vaadin-prereleases")
    }
}

rootProject.name = "vortex-crud"

include(
    ":core",
    ":ui-test-base",
    ":performance-test",
    ":jpa",
    ":jooq",
    ":security:core",
    ":security:userstore-local",
    ":security:oidc",
    ":examples:jpa-sqlite-example",
    ":examples:jooq-sqlite-example",
    ":examples:jooq-dev-platform-demo",
    ":examples:jooq-project-management-demo",
    ":examples:jooq-ressource-planner-demo",
    ":examples:jooq-music-demo",
    ":examples:jooq-shopping-demo",
    ":charts:vega-lite",
    ":api:rest",
    ":api:graphql",
)
