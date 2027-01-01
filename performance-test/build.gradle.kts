val agent = configurations.create("agent") { isTransitive = false }

dependencies {
    // Comes with the application that is measured
    compileOnly(project(":core"))
    compileOnly(project(":security:core"))
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.security.crypto)
    compileOnly("jakarta.persistence:jakarta.persistence-api")

    implementation(project(":test")) { isTransitive = false }
    implementation(libs.playwright)
    implementation(libs.opentelemetry.api)
    implementation(libs.opentelemetry.proto)
    agent(libs.opentelemetry.agent)
}

val performanceTest = tasks.register("performanceTest") {
    group = "verification"
    description = "Measures the pages, API and data access of all examples. The reports are in build/reports/performance"
}

// Pages that aren't routes of the configuration
val ownPages = mapOf("slotwell" to "harbor/booking")

var previous: TaskProvider<JavaExec>? = null
rootProject.subprojects.filter { it.path.startsWith(":examples:") }.forEach { example ->
    val workingFolder = layout.buildDirectory.dir("run/${example.name}")
    val agentFiles: FileCollection = agent
    val runner = files(tasks.jar, configurations.runtimeClasspath)
    val before = previous

    val run = tasks.register<JavaExec>(example.name) {
        group = "verification"
        description = "Measures the pages, API and data access of ${example.name}"
        dependsOn("${example.path}:bootJar", tasks.jar)
        // Starts the packaged example with this module added to it. The demos use the PostgreSQL server of the Gradle task postgres
        classpath = files(example.layout.buildDirectory.file("libs/${example.name}-${version}.jar"))
        mainClass = "org.springframework.boot.loader.launch.PropertiesLauncher"
        systemProperty("loader.main", "com.github.appreciated.vortex_forge.performance.PerformanceTest")
        workingDir = workingFolder.get().asFile
        args(
            example.name,
            layout.buildDirectory.file("reports/performance/${example.name}.md").get().asFile.absolutePath,
            providers.gradleProperty("sizes").getOrElse("100,250,500"),
            ownPages[example.name] ?: ""
        )
        maxHeapSize = "1g"
        jvmArgumentProviders.add(CommandLineArgumentProvider {
            listOf(
                "-Dloader.path=${runner.joinToString(",")}",
                "-javaagent:${agentFiles.singleFile}",
                "-Dotel.traces.exporter=otlp", "-Dotel.metrics.exporter=none", "-Dotel.logs.exporter=none",
                "-Dotel.exporter.otlp.endpoint=http://127.0.0.1:14318",
                "-Dotel.bsp.schedule.delay=100", "-Dotel.bsp.max.queue.size=100000"
            )
        })
        doFirst {
            delete(workingFolder)
            copy {
                from(example.projectDir) { include("images/**", "videos/**") }
                into(workingFolder)
            }
            workingFolder.get().asFile.mkdirs()
        }
        // One after the other, so that they don't influence each other
        before?.let { mustRunAfter(it) }
    }
    performanceTest { dependsOn(run) }
    previous = run
}
