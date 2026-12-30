// What goes to other threads, in the core and in the code around it.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-frontend"))
}
