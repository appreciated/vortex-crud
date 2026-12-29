plugins {
    java
    jacoco
    `jacoco-report-aggregation`
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.vaadin) apply false
    alias(libs.plugins.jooq.codegen) apply false
}

group = "com.github.appreciated"
version = "1.0.0-SNAPSHOT"

repositories {
    mavenCentral()
    maven("https://maven.vaadin.com/vaadin-prereleases")
    maven {
        url = uri("https://maven.vaadin.com/vaadin-addons")
        mavenContent {
            releasesOnly()
        }
    }
}

dependencyManagement {
    imports {
        mavenBom(libs.spring.boot.dependencies.get().toString())
        mavenBom(libs.vaadin.bom.get().toString())
    }
}

dependencies {
    jacocoAggregation(project(":core"))
    jacocoAggregation(project(":jpa"))
    jacocoAggregation(project(":jooq"))
    jacocoAggregation(project(":security:core"))
    jacocoAggregation(project(":security:userstore-local"))
    jacocoAggregation(project(":security:oidc"))
}

tasks.named<JacocoReport>("testCodeCoverageReport") {
    reports {
        csv.required.set(true)
        xml.required.set(true)
        html.required.set(true)
    }
}

/** The server of the demos. Set POSTGRES_HOST, for example to localhost:5432, to use another one than the container. */
val postgresHost: String? = System.getenv("POSTGRES_HOST")
val demoDatabases = listOf("mergeyard", "relayboard", "slotwell", "fader", "ridgeline")
extra["postgresUrl"] = "jdbc:postgresql://${postgresHost ?: "127.0.0.1:54320"}"

val postgres by tasks.registering {
    group = "application"
    description = "Starts the PostgreSQL server of the demos in Podman or Docker"
    onlyIf("POSTGRES_HOST isn't set") { postgresHost == null }
    doLast {
        fun succeeds(vararg command: String) = try {
            ProcessBuilder(*command).redirectErrorStream(true).start().run {
                inputStream.readAllBytes()
                waitFor() == 0
            }
        } catch (_: java.io.IOException) {
            false
        }

        val container = "vortex-crud-postgres"
        val tool = listOf("podman", "docker").firstOrNull { succeeds(it, "info") }
            ?: throw GradleException("The demos need PostgreSQL. Start Podman (podman machine start) or Docker, or set POSTGRES_HOST")
        if (!succeeds(tool, "start", container) && !succeeds(
                tool, "run", "-d", "--name", container, "-e", "POSTGRES_PASSWORD=postgres",
                "-p", "127.0.0.1:54320:5432", "docker.io/library/postgres:18"
            )
        ) {
            throw GradleException("$tool couldn't start the container $container")
        }
        // During its setup the server only listens on a socket, so ask over the network
        var attempts = 0
        while (!succeeds(tool, "exec", container, "pg_isready", "-h", "127.0.0.1")) {
            if (++attempts == 60) throw GradleException("The container $container doesn't get ready")
            Thread.sleep(500)
        }
        demoDatabases.forEach { succeeds(tool, "exec", container, "createdb", "-U", "postgres", it) }
    }
}

val libsCatalog = libs

subprojects {
    // Skip container-only parent projects if any
    if (project.subprojects.isNotEmpty()) {
        return@subprojects
    }

    apply(plugin = "java-library")
    apply(plugin = "io.spring.dependency-management")
    apply(plugin = "jacoco")

    group = if (project.path.startsWith(":security:")) {
        "com.github.appreciated.vortex-crud.security"
    } else {
        "com.github.appreciated.vortex-crud"
    }
    version = "1.0.0-SNAPSHOT"

    // Without the path, :core and :security:core would both be core.jar and couldn't be packaged into one application
    if (!project.path.startsWith(":examples:")) {
        extensions.configure<BasePluginExtension> {
            archivesName.set("vortex-crud" + project.path.replace(':', '-'))
        }
    }

    repositories {
        mavenCentral()
        maven("https://maven.vaadin.com/vaadin-prereleases")
        maven {
            url = uri("https://maven.vaadin.com/vaadin-addons")
            mavenContent {
                releasesOnly()
            }
        }
    }

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(libsCatalog.versions.java.get().toInt()))
        }
    }

    extensions.configure<io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension> {
        imports {
            mavenBom(libsCatalog.spring.boot.dependencies.get().toString())
            mavenBom(libsCatalog.vaadin.bom.get().toString())
        }
    }

    extensions.configure<JacocoPluginExtension> {
        toolVersion = libsCatalog.versions.jacoco.get()
    }

    // The Vaadin plugin adds this file only to the first module of a build. Without it, a jar starts in development mode and fails
    tasks.withType<org.springframework.boot.gradle.tasks.bundling.BootJar>().configureEach {
        from(layout.buildDirectory.file("cached-flow-build-info.json")) {
            into("BOOT-INF/classes/META-INF/VAADIN/config")
            rename { "flow-build-info.json" }
            duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        }
    }

    tasks.withType<JacocoReport>().configureEach {
        reports {
            csv.required.set(true)
            xml.required.set(true)
            html.required.set(true)
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        systemProperty("captureScreenshots", System.getProperty("captureScreenshots", "false"))
    }

    dependencies {
        add("compileOnly", libsCatalog.lombok)
        add("annotationProcessor", libsCatalog.lombok)
        add("testCompileOnly", libsCatalog.lombok)
        add("testAnnotationProcessor", libsCatalog.lombok)
        add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
    }
}
