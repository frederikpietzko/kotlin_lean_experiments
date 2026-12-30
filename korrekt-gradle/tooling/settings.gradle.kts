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
// The translator to Lean and the checker with Lean, and what the two agree on.
include(":korrekt-lean", ":korrekt-lean-translator", ":korrekt-lean-checker")
