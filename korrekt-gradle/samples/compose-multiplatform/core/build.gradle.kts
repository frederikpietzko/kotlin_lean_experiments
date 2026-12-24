plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("dev.korrekt") // verifies the whole module, for every target
}

kotlin {
    explicitApi()
    jvm { compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21 }
    iosArm64()
    iosSimulatorArm64()
    macosArm64() // no app for it: runs the core's tests as native code without a simulator

    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}

// Needs an installed iOS simulator (several GB). The same tests run as native macOS code; enable with -PiosSimulatorTests.
if (!providers.gradleProperty("iosSimulatorTests").isPresent) tasks.named("iosSimulatorArm64Test") { enabled = false }
