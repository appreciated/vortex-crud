plugins {
    alias(libs.plugins.vaadin)
}

val runUiTests = providers.gradleProperty("runUiTests").map(String::toBoolean).getOrElse(true)

vaadin {
    optimizeBundle = false
    productionMode = runUiTests
}

tasks.named<Jar>("jar") {
    exclude("META-INF/VAADIN/**")
}

tasks.named<Test>("test") {
    if (runUiTests) {
        dependsOn("vaadinBuildFrontend")
    } else {
        exclude("**/SecurityIntegrationTest*")
    }
}

dependencies {
    api(project(":security:core"))

    testImplementation(project(":ui-test-base"))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.junit.platform.suite)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.security.test)
}
