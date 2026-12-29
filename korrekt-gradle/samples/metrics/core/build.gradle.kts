import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("dev.korrekt") // verifies the whole module
}

kotlin { explicitApi(); compilerOptions.jvmTarget = JvmTarget.JVM_21 }
java.targetCompatibility = JavaVersion.VERSION_21
