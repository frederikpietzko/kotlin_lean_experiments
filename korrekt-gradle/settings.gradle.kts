pluginManagement {
    includeBuild("tooling")          // supplies the plugin dev.korrekt
    repositories { gradlePluginPortal(); mavenCentral(); google() }
}
dependencyResolutionManagement {
    repositories { mavenCentral(); google() }
}
rootProject.name = "korrekt-gradle"

includeBuild("tooling")              // supplies the libraries that the plugin adds to each module

include(":samples:getting-started")
include(":samples:spring-boot:core", ":samples:spring-boot:app")
include(":samples:ktor:core", ":samples:ktor:app")
include(":samples:java-interop:core", ":samples:java-interop:app")
include(":samples:job-queue:core", ":samples:job-queue:app")
include(":samples:order-book:core", ":samples:order-book:app")
include(":samples:circuit-breaker:core", ":samples:circuit-breaker:app")
include(":samples:metrics:core", ":samples:metrics:app")
include(":samples:log-merge:core", ":samples:log-merge:app")
include(":samples:compose-multiplatform:core", ":samples:compose-multiplatform:app")
