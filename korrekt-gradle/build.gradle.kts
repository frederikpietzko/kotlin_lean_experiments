// Every Gradle plugin is loaded once, here, so that all modules share one Kotlin plugin class loader.
plugins {
    id("dev.korrekt") apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.ktor) apply false
}
