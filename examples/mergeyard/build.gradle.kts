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
    implementation(project(":security:userstore-local"))
    implementation(project(":security:oidc"))
    implementation(project(":api:rest"))
    implementation(project(":api:graphql"))
    implementation(libs.spring.boot.liquibase)
    implementation(libs.postgresql)
    implementation(libs.gson)
    implementation(libs.jgit)
    implementation(libs.sshd.git)
    // Needed by the SSH server for Ed25519 keys
    runtimeOnly(libs.bouncycastle)
    implementation(libs.aws.sdk.s3)
    developmentOnly(libs.spring.boot.devtools)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(project(":ui-test-base"))

    jooqCodegen(libs.postgresql)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.postgresql)
}

val databaseUrl = "${rootProject.extra["postgresUrl"]}/mergeyard"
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
                        userType = "com.github.appreciated.vortex_forge.demo.devplatform.enums.RepositoryVisibility"
                        converter = "new com.github.appreciated.vortex_forge.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_forge.demo.devplatform.enums.RepositoryVisibility.class)"
                        includeExpression = "repository.visibility"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_forge.demo.devplatform.enums.IssueState"
                        converter = "new com.github.appreciated.vortex_forge.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_forge.demo.devplatform.enums.IssueState.class)"
                        includeExpression = "issue.state"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_forge.demo.devplatform.enums.PullRequestState"
                        converter = "new com.github.appreciated.vortex_forge.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_forge.demo.devplatform.enums.PullRequestState.class)"
                        includeExpression = "pull_request.state"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_forge.demo.devplatform.enums.ReviewVerdict"
                        converter = "new com.github.appreciated.vortex_forge.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_forge.demo.devplatform.enums.ReviewVerdict.class)"
                        includeExpression = "pull_request_review.verdict"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_forge.demo.devplatform.enums.Priority"
                        converter = "new com.github.appreciated.vortex_forge.jooq.service.LowerCaseEnumConverter<>(com.github.appreciated.vortex_forge.demo.devplatform.enums.Priority.class)"
                        includeExpression = "issue.priority"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "com.github.appreciated.vortex_forge.demo.devplatform.enums.PipelineStatus"
                        converter = "org.jooq.impl.EnumConverter"
                        includeExpression = "(pipeline|pipeline_job)\\.status"
                        includeTypes = "VARCHAR"
                    }
                }
            }
            target {
                packageName = "com.github.appreciated.vortex_forge.demo.devplatform.jooq"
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
