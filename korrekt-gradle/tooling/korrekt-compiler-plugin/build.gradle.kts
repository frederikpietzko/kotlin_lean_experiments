// The entry point for the compiler, and the standard pipeline. This is the artifact that a build names; the other parts come with it.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

val contracts = configurations.dependencyScope("contracts")
val contractsClasspath = configurations.resolvable("contractsClasspath") {
    extendsFrom(contracts.get())
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.attribute, org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.jvm)
    }
}

dependencies {
    api(project(":korrekt-frontend"))
    implementation(project(":korrekt-subset"))
    implementation(project(":korrekt-ownership"))
    implementation(project(":korrekt-threads"))
    // Found by name when the plugin runs, like every other translator and checker.
    runtimeOnly(project(":korrekt-lean:korrekt-lean-translator"))
    runtimeOnly(project(":korrekt-lean:korrekt-lean-checker"))
    testImplementation(project(":korrekt-lean"))
    testImplementation(project(":korrekt-lean:korrekt-lean-translator"))
    testImplementation(project(":korrekt-lean:korrekt-lean-checker"))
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
    // The plugin as a build gets it: its own jar, and those of all its parts.
    val jars = files(tasks.jar, configurations.runtimeClasspath)
    val api = contractsClasspath.map { it.incoming.files }
    val data = layout.projectDirectory.dir("src/test/data")
    inputs.files(jars); inputs.files(api); inputs.dir(data)
    inputs.property("lean", providers.environmentVariable("LEAN_HOME").orElse(""))
    val work = layout.buildDirectory.dir("proofs")
    jvmArgumentProviders += CommandLineArgumentProvider {
        listOf("-Dkorrekt.jar=${jars.asPath}", "-Dkorrekt.api=${api.get().asPath}", "-Dkorrekt.data=$data", "-Dkorrekt.work=${work.get()}")
    }
}

// For tools that start the compiler themselves, like lab.py: the jars of the plugin, one in each line.
tasks.register("pluginClasspath") {
    val jars = files(tasks.jar, configurations.runtimeClasspath)
    val list = layout.buildDirectory.file("plugin-classpath.txt")
    inputs.files(jars); outputs.file(list)
    doLast { list.get().asFile.writeText(jars.files.joinToString("") { "$it\n" }) }
}
