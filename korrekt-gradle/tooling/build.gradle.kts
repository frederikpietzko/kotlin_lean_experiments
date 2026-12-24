plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
}

allprojects {
    group = "dev.korrekt"
    version = "0.1.0"
}

// `./gradlew publish` in this folder writes a Maven repository to tooling/build/repo. Nothing leaves the machine.
subprojects {
    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            repositories { maven(rootProject.layout.buildDirectory.dir("repo")) { name = "local" } }
        }
    }
}
