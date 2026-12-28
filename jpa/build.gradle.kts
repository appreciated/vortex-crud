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
        exclude("**/test/jpa/ui/**")
    }
}

dependencies {
    api(project(":core"))
    api(libs.spring.boot.starter.data.jpa)
    api(libs.spring.boot.starter.json)
    api(libs.jackson.databind)
    api(libs.jackson.datatype.jsr310)

    testImplementation(project(":ui-test-base"))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.sqlite.jdbc)
    testRuntimeOnly(libs.postgresql)
    testImplementation(libs.hibernate.community.dialects)
}
