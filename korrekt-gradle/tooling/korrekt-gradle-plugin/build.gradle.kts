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

// What the tests publish and use, as inputs: when one of these jars changes, the tests run again.
val compilerPlugin = configurations.dependencyScope("compilerPlugin")
val compilerPluginClasspath = configurations.resolvable("compilerPluginClasspath") {
    extendsFrom(compilerPlugin.get())
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
    }
}
val api = configurations.dependencyScope("api_")
val apiClasspath = configurations.resolvable("apiClasspath") {
    extendsFrom(api.get())
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.attribute, org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.jvm)
    }
}

dependencies {
    compilerPlugin(project(":korrekt-compiler-plugin"))
    api(project(":korrekt-api"))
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
    // The tests are ordinary builds that use the published artifacts: the API, this plugin, and the compiler plugin with all its parts.
    dependsOn(rootProject.subprojects.map { "${it.path}:publishAllPublicationsToLocalRepository" })
    val repo = rootProject.layout.buildDirectory.dir("repo")
    val catalog = rootProject.file("../gradle/libs.versions.toml")
    inputs.files(tasks.jar, compilerPluginClasspath, apiClasspath, catalog)
    inputs.property("lean", providers.environmentVariable("LEAN_HOME").orElse(""))
    inputs.property("viper", providers.environmentVariable("VIPER_HOME").orElse(""))
    systemProperty("korrekt.repo", repo.get().asFile.path)
    systemProperty("korrekt.version", project.version)
    systemProperty("kotlin.version", libs.versions.kotlin.get())
}
