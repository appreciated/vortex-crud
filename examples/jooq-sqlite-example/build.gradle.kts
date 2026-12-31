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
    implementation(libs.lucide.icons)
    implementation(project(":jooq")) {
        exclude(group = "com.vaadin", module = "copilot")
    }
    implementation(libs.vaadin.dev.server)
    implementation(project(":security:userstore-local"))
    implementation(project(":api:rest"))
    implementation(project(":api:graphql"))
    implementation(libs.spring.boot.liquibase)
    implementation(libs.sqlite.jdbc)
    developmentOnly(libs.spring.boot.devtools)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(project(":ui-test-base"))
    testImplementation(libs.playwright)

    jooqCodegen(libs.sqlite.jdbc)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.sqlite.jdbc)
}

val dbFile = layout.projectDirectory.file("jooq-example-database.db")
val generatedSourcesDir = layout.buildDirectory.dir("generated-sources/jooq")

val liquibaseUpdate = tasks.register<JavaExec>("liquibaseUpdate") {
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
                        userType = "com.github.appreciated.vortex_forge.example.jooq.Status"
                        converter = "org.jooq.impl.EnumConverter"
                        includeExpression = "tasks.status"
                        includeTypes = "VARCHAR"
                    }
                    forcedType {
                        userType = "java.util.Set"
                        converter = "com.github.appreciated.vortex_forge.example.jooq.converter.TagsConverter"
                        includeExpression = "projects.tags_multi"
                        includeTypes = "VARCHAR"
                    }
                }
            }
            target {
                packageName = "com.github.appreciated.vortex_forge.jooq.models"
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
