pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }
dependencyResolutionManagement {
    repositories { mavenCentral(); google() }
    versionCatalogs { create("libs") { from(files("../gradle/libs.versions.toml")) } }
}
rootProject.name = "tooling"

// What users write against, and what their build applies.
include(":korrekt-api", ":korrekt-gradle-plugin")
// The compiler plugin: a pipeline of steps, and the interfaces for the steps that can be exchanged.
include(":korrekt-pipeline", ":korrekt-frontend", ":korrekt-compiler-plugin")
// Checks that need no prover.
include(":korrekt-subset", ":korrekt-ownership", ":korrekt-threads")
// Everything about Lean in one project: what the translator and the checker agree on, and nested in it the two themselves.
include(":korrekt-lean", ":korrekt-lean:korrekt-lean-translator", ":korrekt-lean:korrekt-lean-checker")
// The same for Viper: another translator and another checker, chosen with the option 'translator'.
include(":korrekt-viper", ":korrekt-viper:korrekt-viper-translator", ":korrekt-viper:korrekt-viper-checker")
