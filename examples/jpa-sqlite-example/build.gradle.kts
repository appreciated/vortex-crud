plugins {
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.vaadin)
}

vaadin {
    optimizeBundle = false
}

dependencies {
    implementation(libs.lucide.icons)
    implementation(project(":jpa")) {
        exclude(group = "com.vaadin", module = "copilot")
    }
    implementation(libs.vaadin.dev.server)
    implementation(project(":security:userstore-local"))
    implementation(project(":api:rest"))
    implementation(project(":api:graphql"))
    implementation(libs.vaadin.aura.theme)
    implementation(libs.sqlite.jdbc)
    implementation(libs.hibernate.community.dialects)
    implementation(libs.spring.boot.liquibase)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(project(":ui-test-base"))
}
