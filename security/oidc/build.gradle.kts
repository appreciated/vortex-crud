dependencies {
    api(project(":security:core"))
    api(libs.spring.boot.starter.oauth2.client)

    testImplementation(libs.spring.boot.starter.test)
}
