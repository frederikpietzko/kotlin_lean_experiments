import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    `maven-publish`
}

kotlin {
    explicitApi()
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
    // Inline functions can only be used by modules with the same or a higher JVM target.
    jvm { compilerOptions { jvmTarget = JvmTarget.JVM_1_8 } }
    iosArm64()
    iosSimulatorArm64()
    macosArm64()
    linuxX64()
    linuxArm64()
    mingwX64()
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}
