import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvm("desktop") { compilerOptions.jvmTarget = JvmTarget.JVM_21 }
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "BillApp"; isStatic = true }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":samples:compose-multiplatform:core"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
        }
        named("desktopMain") {
            dependencies {
                implementation(libs.compose.ui)
                implementation(libs.coroutines.swing)
            }
        }
        named("desktopTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.compose.ui.test)
            }
        }
    }
}

// See core/build.gradle.kts.
if (!providers.gradleProperty("iosSimulatorTests").isPresent) tasks.named("iosSimulatorArm64Test") { enabled = false }

compose.desktop.application {
    mainClass = "bill.app.MainKt"
    nativeDistributions {
        targetFormats(TargetFormat.Dmg)
        packageName = "Split the bill"
        packageVersion = "1.0.0"
    }
}
