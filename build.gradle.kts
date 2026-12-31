plugins {
    java
    jacoco
    `jacoco-report-aggregation`
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.vaadin) apply false
    alias(libs.plugins.jooq.codegen) apply false
}

/** Set by the release workflow from the tag, for example -PreleaseVersion=1.2.0 */
val projectVersion = providers.gradleProperty("releaseVersion").getOrElse("1.0.0-SNAPSHOT")

/** Modules that are published as libraries. Examples and the performance test are applications, ui-test-base only tests this repository */
val publishedModules = setOf(
    ":core", ":jpa", ":jooq", ":test",
    ":security:core", ":security:userstore-local", ":security:oidc",
    ":api:rest", ":api:graphql", ":charts:vega-lite",
)

group = "com.github.appreciated"
version = projectVersion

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
    jacocoAggregation(project(":api:rest"))
    jacocoAggregation(project(":api:graphql"))
    jacocoAggregation(project(":charts:vega-lite"))
    // Only the examples test the API and chart modules, so their tests count too
    subprojects.filter { it.path.startsWith(":examples:") }.forEach { jacocoAggregation(it) }
}

tasks.named<JacocoReport>("testCodeCoverageReport") {
    // The report covers the libraries, not the classes of the examples
    val notExample = Spec<File> { !it.invariantSeparatorsPath.contains("/examples/") }
    classDirectories.setFrom(files(classDirectories.from.toList()).filter(notExample))
    sourceDirectories.setFrom(files(sourceDirectories.from.toList()).filter(notExample))
    reports {
        csv.required.set(true)
        xml.required.set(true)
        html.required.set(true)
    }
}

/** Starts a container with Podman or Docker, unless it runs already. */
abstract class StartContainer : DefaultTask() {
    @get:Input abstract val container: Property<String>
    /** Ports, environment and image */
    @get:Input abstract val options: ListProperty<String>
    /** Succeeds in the container as soon as it can be used */
    @get:Input abstract val readyCommand: ListProperty<String>
    @get:Input abstract val databases: ListProperty<String>

    @TaskAction
    fun start() {
        val name = container.get()
        val tool = listOf("podman", "docker").firstOrNull { succeeds(it, "info") }
            ?: throw GradleException("The demos need the container $name. Start Podman (podman machine start) or Docker")
        if (!succeeds(tool, "start", name) && !succeeds(tool, "run", "-d", "--name", name, *options.get().toTypedArray())) {
            throw GradleException("$tool couldn't start the container $name")
        }
        var attempts = 0
        while (!succeeds(tool, "exec", name, *readyCommand.get().toTypedArray())) {
            if (++attempts == 60) throw GradleException("The container $name doesn't get ready")
            Thread.sleep(500)
        }
        databases.get().forEach { succeeds(tool, "exec", name, "createdb", "-U", "postgres", it) }
    }

    private fun succeeds(vararg command: String) = try {
        ProcessBuilder(*command).redirectErrorStream(true).start().run {
            inputStream.readAllBytes()
            waitFor() == 0
        }
    } catch (_: java.io.IOException) {
        false
    }
}

/** The server of the demos. Set POSTGRES_HOST, for example to localhost:5432, to use another one than the container. */
val postgresHost: String? = System.getenv("POSTGRES_HOST")
extra["postgresUrl"] = "jdbc:postgresql://${postgresHost ?: "127.0.0.1:54320"}"

val postgres = tasks.register<StartContainer>("postgres") {
    group = "application"
    description = "Starts the PostgreSQL server of the demos in Podman or Docker"
    onlyIf("POSTGRES_HOST isn't set") { System.getenv("POSTGRES_HOST") == null }
    container = "vortex-forge-postgres"
    options = listOf("-e", "POSTGRES_PASSWORD=postgres", "-p", "127.0.0.1:54320:5432", "docker.io/library/postgres:18")
    // During its setup the server only listens on a socket, so ask over the network
    readyCommand = listOf("pg_isready", "-h", "127.0.0.1")
    databases = listOf("mergeyard", "relayboard", "slotwell", "fader", "ridgeline")
}

val mailpit = tasks.register<StartContainer>("mailpit") {
    group = "application"
    description = "Starts Mailpit in Podman or Docker, which receives the emails of tests and shows them on http://localhost:54326"
    onlyIf("MAILPIT_HOST isn't set") { System.getenv("MAILPIT_HOST") == null }
    container = "vortex-forge-mailpit"
    options = listOf("-p", "127.0.0.1:54325:1025", "-p", "127.0.0.1:54326:8025", "docker.io/axllent/mailpit:v1.35.1")
    readyCommand = listOf("/mailpit", "readyz")
    databases = listOf()
}

val scannedLibraries = configurations.create("scannedLibraries") {
    isCanBeConsumed = false
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
}
dependencies { publishedModules.forEach { scannedLibraries(project(it)) } }

/** Trivy only recognizes the libraries of a Gradle project by their jars */
tasks.register<Sync>("dependencyJars") {
    group = "verification"
    description = "Collects the libraries that applications get with the published modules, to scan them for vulnerabilities"
    from(scannedLibraries.incoming.artifactView { componentFilter { it is ModuleComponentIdentifier } }.files)
    into(layout.buildDirectory.dir("dependency-jars"))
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
        "com.github.appreciated.vortex-forge.security"
    } else {
        "com.github.appreciated.vortex-forge"
    }
    version = projectVersion

    // Without the path, :core and :security:core would both be core.jar and couldn't be packaged into one application
    if (!project.path.startsWith(":examples:")) {
        extensions.configure<BasePluginExtension> {
            archivesName.set("vortex-forge" + project.path.replace(':', '-'))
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

    if (project.path in publishedModules) {
        apply(plugin = "maven-publish")

        extensions.configure<JavaPluginExtension> {
            withSourcesJar()
        }

        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("maven") {
                    from(components["java"])
                    artifactId = "vortex-forge" + project.path.replace(':', '-')
                    pom {
                        name.set(artifactId)
                        description.set("Vortex Forge simplifies editing relational data with Spring Boot and Vaadin Flow")
                        url.set("https://github.com/appreciated/vortex-forge")
                        scm {
                            url.set("https://github.com/appreciated/vortex-forge")
                            connection.set("scm:git:https://github.com/appreciated/vortex-forge.git")
                        }
                    }
                }
            }
            repositories {
                maven {
                    name = "GitHubPackages"
                    url = uri("https://maven.pkg.github.com/appreciated/vortex-forge")
                    credentials {
                        username = System.getenv("GITHUB_ACTOR")
                        password = System.getenv("GITHUB_TOKEN")
                    }
                }
            }
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }

    // The result depends on the Java version Gradle runs on: an older one can't read the classes and leaves styles out
    tasks.matching { it.name == "vaadinBuildFrontend" }.configureEach {
        inputs.property("gradleJavaVersion", JavaVersion.current().majorVersion)
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        systemProperty("captureScreenshots", System.getProperty("captureScreenshots", "false"))
        // On all addresses, macOS would also hand out ports on which another program already listens on 127.0.0.1
        systemProperty("server.address", "127.0.0.1")
    }

    dependencies {
        add("compileOnly", libsCatalog.lombok)
        add("annotationProcessor", libsCatalog.lombok)
        add("testCompileOnly", libsCatalog.lombok)
        add("testAnnotationProcessor", libsCatalog.lombok)
        add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
    }
}
