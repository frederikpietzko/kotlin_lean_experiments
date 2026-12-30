// From a core to a Lean problem.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-frontend"))
    api(project(":korrekt-lean"))
}
