package korrekt.gradle

import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.PathSensitivity
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.InternalSubpluginOption
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.SubpluginArtifact
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption
import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion
import org.jetbrains.kotlin.gradle.tasks.AbstractKotlinCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import java.io.File
import java.util.Properties

/** `korrekt { }` in a build script. */
abstract class KorrektExtension {
    /**
     * False for a module that has no verified code, but uses mutable objects of a verified core. Then nothing is proved, and Lean is not needed.
     * The build checks what the proofs of the core rely on: only one thread at a time uses such an object. Default: true.
     */
    abstract val core: Property<Boolean>

    /** Packages to verify, each with its subpackages. Empty: the whole module. */
    abstract val packages: ListProperty<String>

    /** Reject preconditions on public functions, because callers outside the module are not verified. Default: true. */
    abstract val totalBoundary: Property<Boolean>

    /** Default: true, or the Gradle property `korrekt.verify`. False compiles without proving anything and prints a warning. */
    abstract val verify: Property<Boolean>

    /**
     * Lean installation. Default: `korrekt.leanHome`, `LEAN_HOME`, then the usual places of mise, elan and `PATH`. If there is none, the
     * compiler plugin fetches Lean itself, once for this machine.
     */
    abstract val leanHome: DirectoryProperty
}

/** The only version of Lean that the checker accepts. */
private const val LEAN = "4.37.1"

/**
 * Says that the compiler plugin is about to fetch Lean, which takes minutes. The plugin cannot say so itself, because a compiler shows
 * its messages when it is done.
 */
private class FetchNotice(private val fetches: Provider<Boolean>, private val tools: Provider<File>) : Action<Task> {
    override fun execute(task: Task) {
        val directory = tools.get()
        // The checker calls the directory lean-<version>-<kind of machine>, and what it has not finished ends in ".new".
        val there = directory.list().orEmpty().any { it.startsWith("lean-$LEAN-") && !it.endsWith(".new") && File(directory, it).isDirectory }
        if (fetches.get() && !there) task.logger.lifecycle("korrekt: there is no Lean $LEAN on this machine. If a proof needs it, the compiler fetches it now, once: about 1 GB, and 3.5 GB unpacked in $directory")
    }
}

class KorrektPlugin : KotlinCompilerPluginSupportPlugin {
    private val versions = Properties().apply { KorrektPlugin::class.java.getResourceAsStream("versions.properties")!!.use { load(it) } }
    private fun version(name: String): String = versions.getProperty(name)

    override fun apply(target: Project) {
        val korrekt = target.extensions.create("korrekt", KorrektExtension::class.java)
        korrekt.core.convention(true)
        korrekt.totalBoundary.convention(true)
        korrekt.verify.convention(target.providers.gradleProperty("korrekt.verify").map { it.toBoolean() }.orElse(true))
        korrekt.leanHome.convention(target.layout.dir(findLean(target)))

        val library = "dev.korrekt:korrekt-api:${version("korrekt")}"
        // `api`: the classes of a core carry annotations for the modules that use them.
        target.pluginManager.withPlugin("org.jetbrains.kotlin.jvm") { target.dependencies.add("api", library) }
        target.pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
            target.extensions.getByType(KotlinMultiplatformExtension::class.java).sourceSets.getByName("commonMain").dependencies { api(library) }
        }
        // Everybody else gets a warning when using mutable objects of a core, because nothing checks that there. Tests are not checked, but usually need no threads.
        target.tasks.withType(KotlinCompilationTask::class.java).configureEach { it.compilerOptions.optIn.add("korrekt.MutableCore") }
        target.tasks.register("korrektVerify", KorrektReport::class.java) {
            it.group = "verification"
            it.description = "Compiles the verified code of every target and shows how each function was proved"
        }
    }

    override fun getCompilerPluginId() = "dev.korrekt"
    override fun getPluginArtifact() = SubpluginArtifact("dev.korrekt", "korrekt-compiler-plugin", version("korrekt"))

    /** Production code of every target. Tests may use the contracts' functions, but nothing in them is proved. */
    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>) =
        kotlinCompilation.name == KotlinCompilation.MAIN_COMPILATION_NAME && kotlinCompilation.platformType != KotlinPlatformType.common

    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> {
        val project = kotlinCompilation.target.project
        val korrekt = project.extensions.getByType(KorrektExtension::class.java)
        val kotlin = project.getKotlinPluginVersion()
        if (kotlin != version("kotlin")) throw GradleException("korrekt ${version("korrekt")} works with Kotlin ${version("kotlin")} only, but this build uses Kotlin $kotlin")

        val target = kotlinCompilation.target.name.ifEmpty { "jvm" }
        val report = project.layout.buildDirectory.file("reports/korrekt/$target.txt")
        val work = project.layout.buildDirectory.dir("korrekt/$target")
        val cache = project.rootDir.resolve(".gradle/korrekt")
        val proofFiles: FileCollection = project.files(project.provider {
            kotlinCompilation.allKotlinSourceSets.flatMap { it.kotlin.srcDirs }.map { dir -> project.fileTree(dir) { it.include("**/*.lean") } }
        })
        val reuse = project.providers.gradleProperty("korrekt.reuse").orElse("true")
        val timeout = project.providers.gradleProperty("korrekt.timeout").orElse("300")
        // Who writes the claims and who decides them: other ones than Lean, if their jars are on the class path of the compiler plugin.
        fun names(property: String) = project.providers.gradleProperty(property).map { all -> all.split(',').map { it.trim() }.filter { it.isNotEmpty() } }.orElse(emptyList())
        val translators = names("korrekt.translator"); val checkers = names("korrekt.checker")
        // What a checker misses on this machine, it fetches into a directory that all builds share. Not in a build that has to do without the internet.
        val tools = project.providers.gradleProperty("korrekt.tools").orElse(project.providers.systemProperty("user.home").map { "$it/.korrekt" }).map { File(it).absoluteFile }
        val offline = project.gradle.startParameter.isOffline
        // Lean is one checker among others. Without a choice it is the one that decides.
        val fetchesLean = project.provider {
            val byLean = checkers.get().ifEmpty { translators.get() }.let { it.isEmpty() || "lean" in it }
            korrekt.core.get() && korrekt.verify.get() && byLean && !korrekt.leanHome.isPresent && !offline
        }

        kotlinCompilation.compileTaskProvider.configure { task ->
            task.inputs.files(proofFiles).withPropertyName("korrektProofs").withPathSensitivity(PathSensitivity.RELATIVE)
            task.inputs.property("korrektReuse", reuse)
            task.outputs.file(report).withPropertyName("korrektReport")
            // A proof needs all functions of the core, but an incremental compilation only sees the changed files.
            if (task is AbstractKotlinCompile<*>) task.incremental = false
            task.doFirst(FetchNotice(fetchesLean, tools))
        }
        project.tasks.named("korrektVerify", KorrektReport::class.java) { it.reports.from(project.files(report).builtBy(kotlinCompilation.compileTaskProvider)) }

        return project.provider {
            val core = korrekt.core.get(); val lean = if (core) korrekt.leanHome.orNull?.asFile else null
            if (!core && korrekt.packages.get().isNotEmpty()) throw GradleException("korrekt: 'packages' are the ones to verify, but 'core = false' says that there are none")
            // The compiler cuts the value of an option at each comma, so each name is an option of its own.
            korrekt.packages.get().map { SubpluginOption("package", it) } + translators.get().map { SubpluginOption("translator", it) } + checkers.get().map { SubpluginOption("checker", it) } + listOf(
                SubpluginOption("check", if (core) "core" else "users"),
                SubpluginOption("boundary", if (korrekt.totalBoundary.get()) "total" else "open"),
                SubpluginOption("verify", korrekt.verify.get().toString()),
                SubpluginOption("reuse", reuse.get()),
                // Paths of this machine and the time limit do not influence a successful result, so they are not inputs of the task.
                InternalSubpluginOption("tools", tools.get().path),
                InternalSubpluginOption("download", (!offline).toString()),
                InternalSubpluginOption("timeout", timeout.get().also { if ((it.toLongOrNull() ?: 0) <= 0) throw GradleException("korrekt: -Pkorrekt.timeout needs a number of seconds, not '$it'") }),
                InternalSubpluginOption("work", work.get().asFile.path),
                InternalSubpluginOption("cache", cache.path),
                InternalSubpluginOption("report", report.get().asFile.path),
            ) + listOfNotNull(lean?.let { InternalSubpluginOption("lean", it.path) }) // without it, the checker uses the Lean that it fetches itself
        }
    }

    private fun findLean(project: Project): Provider<File> {
        val providers = project.providers
        val home = providers.systemProperty("user.home")
        fun installed(path: String) = home.map { File(it, path) }.filter { it.resolve("bin/lean").canExecute() }
        val onPath = providers.environmentVariable("PATH").map { path ->
            // bin/lean of a plain installation. Shims of version managers are skipped: they do not say where Lean is. Another version is
            // skipped as well: with it nothing would be proved, and without it the compiler plugin fetches the right one.
            path.split(File.pathSeparator).map { File(it) }.filter { it.resolve("lean").canExecute() && it.resolve("leanexport").canExecute() }.map { it.parentFile }
                .firstOrNull { home -> runCatching { "LEAN_VERSION_STRING \"$LEAN\"" in home.resolve("include/lean/version.h").readText() }.getOrDefault(false) } ?: NONE
        }.filter { it != NONE }
        return providers.gradleProperty("korrekt.leanHome").map { File(it) }
            .orElse(providers.environmentVariable("LEAN_HOME").map { File(it) })
            .orElse(installed(".local/share/mise/installs/lean/$LEAN"))
            .orElse(installed(".elan/toolchains/leanprover--lean4---v$LEAN"))
            .orElse(onPath)
    }

    private companion object {
        val NONE = File("")
    }
}
