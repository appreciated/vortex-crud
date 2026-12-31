plugins {
    alias(libs.plugins.vaadin)
    alias(libs.plugins.jooq.codegen)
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
        exclude("**/test/jooq/ui/**")
    }
}

val liquibaseRuntime = configurations.create("liquibaseRuntime")

dependencies {
    api(project(":core"))
    api(libs.spring.boot.starter.jooq)
    api(libs.jooq.meta)

    testImplementation(project(":ui-test-base"))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.sqlite.jdbc)
    testRuntimeOnly(libs.postgresql)

    jooqCodegen(libs.sqlite.jdbc)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.sqlite.jdbc)
}

val testDbFile = layout.projectDirectory.file("test-jooq-database.db")
val generatedTestSourcesDir = layout.buildDirectory.dir("generated-test-sources/jooq")

val liquibaseUpdateTest = tasks.register<JavaExec>("liquibaseUpdateTest") {
    group = "jooq"
    description = "Runs Liquibase migrations on the jOOQ test SQLite database"
    classpath = liquibaseRuntime
    mainClass.set("liquibase.integration.commandline.LiquibaseCommandLine")
    args(
        "--search-path=${projectDir.absolutePath}",
        "update",
        "--changelog-file=src/test/resources/db/changelog/db.changelog-master.yaml",
        "--driver=org.sqlite.JDBC",
        "--url=jdbc:sqlite:${testDbFile.asFile.absolutePath}"
    )
}

jooq {
    executions {
        create("test") {
            configuration {
                jdbc {
                    driver = "org.sqlite.JDBC"
                    url = "jdbc:sqlite:${testDbFile.asFile.absolutePath}"
                }
                generator {
                    database {
                        name = "org.jooq.meta.sqlite.SQLiteDatabase"
                        forcedTypes {
                            forcedType {
                                userType = "com.github.appreciated.vortex_forge.test.jooq.ui.field_validation.JooqFieldValidationTestEnum"
                                converter = "org.jooq.impl.EnumConverter"
                                includeExpression = ".*_validation_test\\.enum_field"
                                includeTypes = "VARCHAR"
                            }
                        }
                    }
                    target {
                        packageName = "com.github.appreciated.vortex_forge.jooq.models"
                        directory = generatedTestSourcesDir.get().asFile.absolutePath
                    }
                }
            }
        }
    }
}

sourceSets {
    test {
        java.srcDir(generatedTestSourcesDir)
    }
}

tasks.named<JavaCompile>("compileJava") {
    setSource(fileTree("src/main/java"))
}

tasks.named("jooqCodegenTest") {
    dependsOn(liquibaseUpdateTest)
}

tasks.named("compileTestJava") {
    dependsOn("jooqCodegenTest")
}
