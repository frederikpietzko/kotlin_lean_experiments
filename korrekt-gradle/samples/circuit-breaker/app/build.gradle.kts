import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("dev.korrekt")
    application
}

korrekt { core = false } // nothing to prove here, but only one thread at a time may use the breaker

application { mainClass = "breaker.MainKt" }
kotlin.compilerOptions.jvmTarget = JvmTarget.JVM_21
java.targetCompatibility = JavaVersion.VERSION_21

dependencies {
    implementation(project(":samples:circuit-breaker:core"))
    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.test { useJUnitPlatform() }
