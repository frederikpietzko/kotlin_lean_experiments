// What the translator to Viper and the checker with Viper agree on: the form of a problem, and the prelude that generated code is
// written against. Plain Kotlin.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-pipeline"))
}
