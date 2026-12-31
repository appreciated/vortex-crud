pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.vaadin.com/vaadin-prereleases")
    }
}

rootProject.name = "vortex-forge"

include(
    ":core",
    ":test",
    ":ui-test-base",
    ":performance-test",
    ":jpa",
    ":jooq",
    ":security:core",
    ":security:userstore-local",
    ":security:oidc",
    ":examples:jpa-sqlite-example",
    ":examples:jooq-sqlite-example",
    ":examples:mergeyard",
    ":examples:relayboard",
    ":examples:slotwell",
    ":examples:fader",
    ":examples:ridgeline",
    ":charts:vega-lite",
    ":api:rest",
    ":api:graphql",
)
