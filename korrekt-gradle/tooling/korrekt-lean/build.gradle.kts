// What the translator to Lean and the checker with Lean agree on: the form of a problem, and the runtime Korrekt/Rt.lean. Plain Kotlin.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-pipeline"))
}
