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
    implementation(project(":security:userstore-local"))
    implementation(libs.vaadin.dev.server)
    implementation(libs.spring.boot.liquibase)
    implementation(libs.spring.boot.starter.mail)
    implementation(libs.postgresql)
    implementation(libs.lucide.icons)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(project(":ui-test-base"))

    jooqCodegen(libs.postgresql)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.postgresql)
}

val databaseUrl = "${rootProject.extra["postgresUrl"]}/ridgeline"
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
                        userType = "com.github.appreciated.vortex_crud.demo.shopping.OrderStatus"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.shopping.OrderStatus.class)"
                        includeExpression = "purchase.status"
                        includeTypes = "VARCHAR"
                    }
                }
            }
            target {
                packageName = "com.github.appreciated.vortex_crud.demo.shopping.jooq"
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
