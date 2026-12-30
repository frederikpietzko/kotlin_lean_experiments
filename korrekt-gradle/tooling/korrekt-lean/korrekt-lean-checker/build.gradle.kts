// Decides Lean problems with a Lean installation. Plain Kotlin: it never sees the compiler.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-lean"))
}
