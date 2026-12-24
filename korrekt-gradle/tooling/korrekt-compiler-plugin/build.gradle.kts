import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

// The compiler's own API is unstable: this plugin works with exactly the Kotlin version in libs.versions.toml.
kotlin.compilerOptions {
    jvmTarget = JvmTarget.JVM_17
    optIn.addAll(
        "org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi",
        "org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI",
        "org.jetbrains.kotlin.config.MessageCollectorAccess",
    )
}
java { targetCompatibility = JavaVersion.VERSION_17; withSourcesJar() }

val contracts = configurations.dependencyScope("contracts")
val contractsClasspath = configurations.resolvable("contractsClasspath") {
    extendsFrom(contracts.get())
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.attribute, org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.jvm)
    }
}

dependencies {
    compileOnly(libs.kotlin.compiler)
    testImplementation(libs.kotlin.compiler)
    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.launcher)
    contracts(project(":korrekt-api"))
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "4g"
    systemProperty("junit.jupiter.execution.parallel.enabled", true)
    systemProperty("junit.jupiter.execution.parallel.mode.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "fixed")
    systemProperty("junit.jupiter.execution.parallel.config.fixed.parallelism", 4)
    val jar = tasks.jar.flatMap { it.archiveFile }
    val api = contractsClasspath.map { it.incoming.files }
    val data = layout.projectDirectory.dir("src/test/data")
    inputs.file(jar); inputs.files(api); inputs.dir(data)
    inputs.property("lean", providers.environmentVariable("LEAN_HOME").orElse(""))
    val work = layout.buildDirectory.dir("proofs")
    jvmArgumentProviders += CommandLineArgumentProvider {
        listOf("-Dkorrekt.jar=${jar.get()}", "-Dkorrekt.api=${api.get().asPath}", "-Dkorrekt.data=$data", "-Dkorrekt.work=${work.get()}")
    }
}

publishing.publications.register<MavenPublication>("maven") { from(components["java"]) }
