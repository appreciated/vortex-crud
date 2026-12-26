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
    api(project(":core"))
    api(libs.spring.boot.starter.data.jpa)
    api(libs.spring.boot.starter.json)
    api(libs.jackson.databind)
    api(libs.jackson.datatype.jsr310)

    testImplementation(project(":ui-test-base"))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.sqlite.jdbc)
    testImplementation(libs.hibernate.community.dialects)
}
