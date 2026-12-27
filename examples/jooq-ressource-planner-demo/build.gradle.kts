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
    implementation(libs.spring.boot.liquibase)
    implementation(libs.sqlite.jdbc)
    implementation(libs.spring.boot.starter.mail)
    developmentOnly(libs.spring.boot.devtools)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(project(":ui-test-base"))
    testImplementation(libs.playwright)

    jooqCodegen(libs.sqlite.jdbc)
    liquibaseRuntime(libs.liquibase.core)
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.sqlite.jdbc)
}

val dbFile = layout.projectDirectory.file("resource-planner-demo.db")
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
            }
            target {
                packageName = "com.github.appreciated.vortex_crud.demo.resourceplanner.jooq"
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
