plugins {
    alias(libs.plugins.vaadin)
}

vaadin {
    optimizeBundle = false
    productionMode = true
}

tasks.named("test") {
    dependsOn("vaadinBuildFrontend")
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
