import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-gradle-plugin`
    `maven-publish`
}

kotlin.compilerOptions {
    jvmTarget = JvmTarget.JVM_17
    // Gradle runs plugins on its own, older Kotlin standard library.
    languageVersion = KotlinVersion.KOTLIN_2_3
    apiVersion = KotlinVersion.KOTLIN_2_3
}
java { targetCompatibility = JavaVersion.VERSION_17; withSourcesJar() }

dependencies {
    compileOnly(libs.kotlin.gradle.plugin)
    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(gradleTestKit())
}

gradlePlugin.plugins.register("korrekt") {
    id = "dev.korrekt"
    implementationClass = "korrekt.gradle.KorrektPlugin"
    displayName = "Korrekt"
    description = "Proves Kotlin contracts in Lean while the code is compiled"
}

// The plugin adds the API and the compiler plugin in its own version.
val writeVersions = tasks.register<WriteProperties>("writeVersions") {
    destinationFile = layout.buildDirectory.file("generated/versions/korrekt/gradle/versions.properties")
    property("korrekt", project.version)
    property("kotlin", libs.versions.kotlin.get())
}
sourceSets.main { resources.srcDir(files(layout.buildDirectory.dir("generated/versions")).builtBy(writeVersions)) }

tasks.test {
    useJUnitPlatform()
    // The tests are ordinary builds that use the published artifacts.
    dependsOn(":korrekt-api:publishAllPublicationsToLocalRepository", ":korrekt-compiler-plugin:publishAllPublicationsToLocalRepository", "publishAllPublicationsToLocalRepository")
    val repo = rootProject.layout.buildDirectory.dir("repo")
    val catalog = rootProject.file("../gradle/libs.versions.toml")
    inputs.files(tasks.jar, project(":korrekt-compiler-plugin").tasks.named("jar"), project(":korrekt-api").tasks.named("jvmJar"), catalog)
    inputs.property("lean", providers.environmentVariable("LEAN_HOME").orElse(""))
    systemProperty("korrekt.repo", repo.get().asFile.path)
    systemProperty("korrekt.version", project.version)
    systemProperty("kotlin.version", libs.versions.kotlin.get())
}
