dependencies {
    compileOnly(project(":core"))
    compileOnly(project(":security:core"))
    api(project(":test"))
    api(libs.junit.platform.suite)
    api(libs.jakarta.transaction.api)
}
