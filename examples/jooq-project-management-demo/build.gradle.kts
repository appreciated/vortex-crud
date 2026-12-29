plugins {
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.vaadin)
    alias(libs.plugins.jooq.codegen)
}

vaadin {
    optimizeBundle = false
}

val liquibaseRuntime by configurations.creating

dependencies {
    implementation(project(":jooq")) {
        exclude(group = "com.vaadin", module = "copilot")
    }
    implementation(libs.vaadin.dev.server)
    implementation(project(":security:userstore-local"))
    implementation(libs.spring.boot.liquibase)
    implementation(libs.sqlite.jdbc)
    implementation(libs.gson)
    implementation(libs.lucide.icons)
    developmentOnly(libs.spring.boot.devtools)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.playwright)

    jooqCodegen(libs.sqlite.jdbc)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.sqlite.jdbc)
}

val dbFile = layout.projectDirectory.file("project-management-demo.db")
val generatedSourcesDir = layout.buildDirectory.dir("generated-sources/jooq")

val liquibaseUpdate by tasks.registering(JavaExec::class) {
    group = "jooq"
    description = "Runs Liquibase migrations on the SQLite database"
    classpath = liquibaseRuntime
    mainClass.set("liquibase.integration.commandline.LiquibaseCommandLine")
    args(
        "--search-path=${projectDir.resolve("src/main/resources").absolutePath}",
        "update",
        "--changelog-file=db/changelog/db.changelog-master.yaml",
        "--driver=org.sqlite.JDBC",
        "--url=jdbc:sqlite:${dbFile.asFile.absolutePath}"
    )
}

jooq {
    configuration {
        jdbc {
            driver = "org.sqlite.JDBC"
            url = "jdbc:sqlite:${dbFile.asFile.absolutePath}"
        }
        generator {
            database {
                name = "org.jooq.meta.sqlite.SQLiteDatabase"
                forcedTypes {
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.projectmanagement.enums.ProjectStatus"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.projectmanagement.enums.ProjectStatus.class)"
                        includeExpression = "project.status"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.projectmanagement.enums.TaskType"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.projectmanagement.enums.TaskType.class)"
                        includeExpression = "task.task_type"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.projectmanagement.enums.SprintStatus"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.projectmanagement.enums.SprintStatus.class)"
                        includeExpression = "sprint.status"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.projectmanagement.enums.Priority"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.projectmanagement.enums.Priority.class)"
                        includeExpression = ".*\\.priority"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "java.time.LocalDate"
                        includeExpression = ".*\\.(start_date|end_date|due_date|entry_date)"
                    }
                    forcedType {
                        userType = "java.time.LocalDateTime"
                        includeExpression = ".*\\.(created_at|updated_at|completed_at|joined_at|uploaded_at)"
                    }
                }
            }
            target {
                packageName = "com.github.appreciated.vortex_crud.demo.projectmanagement.jooq"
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
