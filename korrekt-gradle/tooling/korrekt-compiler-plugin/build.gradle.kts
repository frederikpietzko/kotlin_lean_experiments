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

// korrekt-api as a library of Kotlin/Native for a Mac with Apple silicon: what a test of the names guard compiles against
// on a target that is no JVM. Resolved on such a machine only; on another one that test is skipped.
val contractsNative = configurations.resolvable("contractsNative") {
    extendsFrom(contracts.get())
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named("kotlin-api"))
        attribute(org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.attribute, org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.native)
        attribute(org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget.konanTargetAttribute, "macos_arm64")
    }
}
val appleSilicon = System.getProperty("os.name").startsWith("Mac") && System.getProperty("os.arch") == "aarch64"

dependencies {
    api(project(":korrekt-frontend"))
    implementation(project(":korrekt-subset"))
    implementation(project(":korrekt-ownership"))
    implementation(project(":korrekt-threads"))
    // Found by name when the plugin runs, like every other translator and checker.
    runtimeOnly(project(":korrekt-lean:korrekt-lean-translator"))
    runtimeOnly(project(":korrekt-lean:korrekt-lean-checker"))
    runtimeOnly(project(":korrekt-viper:korrekt-viper-translator"))
    runtimeOnly(project(":korrekt-viper:korrekt-viper-checker"))
    testImplementation(project(":korrekt-lean"))
    testImplementation(project(":korrekt-lean:korrekt-lean-translator"))
    testImplementation(project(":korrekt-lean:korrekt-lean-checker"))
    testImplementation(project(":korrekt-viper"))
    testImplementation(libs.kotlin.compiler)
    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.launcher)
    contracts(project(":korrekt-api"))
}

tasks.withType<Test>().configureEach {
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
    // The programs of ViperProgramsTest and their recorded answers.
    val programs = layout.projectDirectory.dir("src/test/programs")
    inputs.files(jars); inputs.files(api); inputs.dir(data); inputs.dir(programs)
    val native = if (appleSilicon) contractsNative.map { it.incoming.files } else null
    native?.let { inputs.files(it) }
    inputs.property("lean", providers.environmentVariable("LEAN_HOME").orElse(""))
    inputs.property("viper", providers.environmentVariable("VIPER_HOME").orElse(""))
    val work = layout.buildDirectory.dir("proofs")
    jvmArgumentProviders += CommandLineArgumentProvider {
        listOf("-Dkorrekt.jar=${jars.asPath}", "-Dkorrekt.api=${api.get().asPath}", "-Dkorrekt.data=$data", "-Dkorrekt.programs=$programs", "-Dkorrekt.work=${work.get()}",
            "-Dkorrekt.api.native=${native?.get()?.asPath ?: ""}")
    }
}

// Writes the answers of ViperProgramsTest down where `test` compares them: all of them, or with -Pkorrekt.record=<pattern> those of the
// programs whose `set/name` has the pattern. Nothing depends on this task, so `check` never records. The README of src/test/programs
// says when an answer may be recorded.
tasks.register<Test>("recordAnswers") {
    group = "verification"; description = "Records the answers of the Viper backend for the programs of src/test/programs."
    testClassesDirs = sourceSets.test.get().output.classesDirs; classpath = sourceSets.test.get().runtimeClasspath
    filter { includeTestsMatching("korrekt.plugin.ViperProgramsTest") }
    systemProperty("korrekt.record", providers.gradleProperty("korrekt.record").getOrElse(""))
    testLogging.showStandardStreams = true
    outputs.upToDateWhen { false }; outputs.cacheIf { false }
}
// In a build with both tasks, `test` compares with the answers that `recordAnswers` has written, and not while it writes them.
tasks.test { mustRunAfter("recordAnswers") }

// For tools that start the compiler themselves, like lab.py: the jars of the plugin, one in each line.
tasks.register("pluginClasspath") {
    val jars = files(tasks.jar, configurations.runtimeClasspath)
    val list = layout.buildDirectory.file("plugin-classpath.txt")
    inputs.files(jars); outputs.file(list)
    doLast { list.get().asFile.writeText(jars.files.joinToString("") { "$it\n" }) }
}
