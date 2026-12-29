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
