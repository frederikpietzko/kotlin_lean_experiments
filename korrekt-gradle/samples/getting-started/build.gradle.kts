plugins {
    id("org.jetbrains.kotlin.jvm")
    id("dev.korrekt")
    application
}

korrekt {
    // Only this package is verified. The rest of the module is ordinary Kotlin.
    packages = listOf("shop.order")
}

application { mainClass = "shop.MainKt" }
kotlin.compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
java.targetCompatibility = JavaVersion.VERSION_21

dependencies {
    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.launcher)
}
tasks.test { useJUnitPlatform() }
