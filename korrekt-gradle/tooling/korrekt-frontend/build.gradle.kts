// A core as the compiler sees it, the steps that prepare it for every translator, and the interface for translators.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-pipeline"))
}
