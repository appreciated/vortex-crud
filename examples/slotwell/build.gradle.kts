plugins {
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.vaadin)
    alias(libs.plugins.jooq.codegen)
}

vaadin {
    optimizeBundle = false
}

val liquibaseRuntime = configurations.create("liquibaseRuntime")

dependencies {
    implementation(project(":jooq")) {
        exclude(group = "com.vaadin", module = "copilot")
    }
    implementation(libs.vaadin.dev.server)
    implementation(libs.lucide.icons)
    implementation(project(":charts:vega-lite"))
    implementation(project(":api:rest"))
    implementation(project(":api:graphql"))
    implementation(project(":security:userstore-local"))
    implementation(libs.spring.boot.liquibase)
    implementation(libs.postgresql)
    implementation(libs.spring.boot.starter.mail)
    developmentOnly(libs.spring.boot.devtools)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(project(":ui-test-base"))

    jooqCodegen(libs.postgresql)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.postgresql)
}

val databaseUrl = "${rootProject.extra["postgresUrl"]}/slotwell"
val generatedSourcesDir = layout.buildDirectory.dir("generated-sources/jooq")

val liquibaseUpdate = tasks.register<JavaExec>("liquibaseUpdate") {
    group = "jooq"
    description = "Runs Liquibase migrations on the PostgreSQL database"
    dependsOn(rootProject.tasks.named("postgres"))
    classpath = liquibaseRuntime
    mainClass.set("liquibase.integration.commandline.LiquibaseCommandLine")
    args(
        "--search-path=${projectDir.resolve("src/main/resources").absolutePath}",
        "update",
        "--changelog-file=db/changelog/db.changelog-master.yaml",
        "--url=$databaseUrl",
        "--username=postgres",
        "--password=postgres"
    )
}

jooq {
    configuration {
        jdbc {
            driver = "org.postgresql.Driver"
            url = databaseUrl
            user = "postgres"
            password = "postgres"
        }
        generator {
            database {
                name = "org.jooq.meta.postgres.PostgresDatabase"
                inputSchema = "public"
                isOutputSchemaToDefault = true
                isIncludeRoutines = false
                excludes = "databasechangelog.*"
                forcedTypes {
                    forcedType {
                        userType = "java.util.Set"
                        converter = "com.github.appreciated.vortex_forge.demo.resourceplanner.service.OpeningDaysConverter"
                        includeExpression = "settings.opening_days"
                    }
                }
            }
            target {
                packageName = "com.github.appreciated.vortex_forge.demo.resourceplanner.jooq"
                directory = generatedSourcesDir.get().asFile.absolutePath
            }
        }
    }
}

sourceSets {
    main {
        java.srcDir(generatedSourcesDir)
    }
}

tasks.named("jooqCodegen") {
    dependsOn(liquibaseUpdate)
}

tasks.named("compileJava") {
    dependsOn("jooqCodegen")
}

tasks.named("test") {
    dependsOn(rootProject.tasks.named("mailpit"))
}
