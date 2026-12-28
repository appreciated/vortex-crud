dependencies {
    api(libs.vaadin.core) {
        exclude(group = "com.vaadin", module = "copilot")
    }
    api(libs.vaadin.spring.boot.starter) {
        exclude(group = "com.vaadin", module = "copilot")
    }
    api(libs.jakarta.annotation.api)
    api(libs.fullcalendar)
    api(libs.hugerte)
    api(libs.spring.boot.starter.validation)
    api(libs.spring.tx)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.javaparser.core)
}
