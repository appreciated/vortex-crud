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
    implementation(libs.lucide.icons)
    implementation(project(":charts:vega-lite"))
    implementation(project(":security:userstore-local"))
    implementation(project(":security:oidc"))
    implementation(project(":api:rest"))
    implementation(project(":api:graphql"))
    implementation(libs.spring.boot.liquibase)
    implementation(libs.sqlite.jdbc)
    implementation(libs.gson)
    implementation(libs.jgit)
    implementation(libs.sshd.git)
    implementation(libs.aws.sdk.s3)
    developmentOnly(libs.spring.boot.devtools)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(project(":ui-test-base"))

    jooqCodegen(libs.sqlite.jdbc)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.sqlite.jdbc)
}

val dbFile = layout.projectDirectory.file("dev-platform-demo.db")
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
                        userType = "com.github.appreciated.vortex_crud.demo.devplatform.enums.RepositoryVisibility"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.devplatform.enums.RepositoryVisibility.class)"
                        includeExpression = "repository.visibility"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.devplatform.enums.IssueState"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.devplatform.enums.IssueState.class)"
                        includeExpression = "issue.state"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.devplatform.enums.PullRequestState.class)"
                        includeExpression = "pull_request.state"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.devplatform.enums.Priority"
                        converter = "new com.github.appreciated.vortex_crud.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_crud.demo.devplatform.enums.Priority.class)"
                        includeExpression = "issue.priority"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_crud.demo.devplatform.enums.PipelineStatus"
                        converter = "org.jooq.impl.EnumConverter"
                        includeExpression = "(pipeline|pipeline_job)\\.status"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "java.time.LocalDate"
                        includeExpression = ".*\\.(due_date)"
                    }
                    forcedType {
                        userType = "java.time.LocalDateTime"
                        includeExpression = ".*\\.(created_at|updated_at|closed_at|merged_at|joined_at|invited_at|published_at|uploaded_at|started_at|finished_at|last_sign_in_at)"
                    }
                }
            }
            target {
                packageName = "com.github.appreciated.vortex_crud.demo.devplatform.jooq"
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
