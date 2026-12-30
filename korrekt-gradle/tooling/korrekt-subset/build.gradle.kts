// What a core may consist of, as far as its declarations show it.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-frontend"))
}
