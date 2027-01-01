import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
}

allprojects {
    group = "dev.korrekt"
    version = "0.1.0"
}

/** The modules that the compiler plugin consists of. They are built alike; each build file only says what the module needs. */
val parts = setOf("korrekt-pipeline", "korrekt-frontend", "korrekt-subset", "korrekt-ownership", "korrekt-threads", "korrekt-lean", "korrekt-lean-translator", "korrekt-lean-checker",
    "korrekt-viper", "korrekt-viper-translator", "korrekt-viper-checker", "korrekt-compiler-plugin")
/** Those that read the compiler's tree of the program. Its API is unstable: they work with exactly the Kotlin version in libs.versions.toml. */
val readers = setOf("korrekt-frontend", "korrekt-subset", "korrekt-ownership", "korrekt-threads", "korrekt-lean-translator", "korrekt-viper-translator", "korrekt-compiler-plugin")

subprojects {
    // `./gradlew publish` in this folder writes a Maven repository to tooling/build/repo. Nothing leaves the machine.
    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            repositories { maven(rootProject.layout.buildDirectory.dir("repo")) { name = "local" } }
        }
    }
    val part = name
    if (part in parts) pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
        extensions.configure<KotlinJvmProjectExtension> {
            compilerOptions {
                jvmTarget = JvmTarget.JVM_17
                if (part in readers) optIn.addAll(
                    "org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi",
                    "org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI",
                    "org.jetbrains.kotlin.config.MessageCollectorAccess",
                )
            }
        }
        extensions.configure<JavaPluginExtension> { targetCompatibility = JavaVersion.VERSION_17; withSourcesJar() }
        if (part in readers) dependencies.add("compileOnly", libs.kotlin.compiler)
        pluginManager.withPlugin("maven-publish") {
            extensions.configure<PublishingExtension> { publications.register<MavenPublication>("maven") { from(components["java"]) } }
        }
    }
}
