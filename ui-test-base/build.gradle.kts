dependencies {
    compileOnly(project(":core"))
    compileOnly(project(":security:core"))
    api(libs.spring.boot.starter.test)
    api(libs.playwright)
    api(libs.spring.jdbc)
    api(libs.jackson3.databind)
    api(libs.junit.jupiter)
    api(libs.junit.platform.suite)
    api(libs.jakarta.transaction.api)
}
