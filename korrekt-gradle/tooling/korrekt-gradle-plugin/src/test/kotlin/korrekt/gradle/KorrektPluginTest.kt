package korrekt.gradle

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Builds that use the published artifacts, like a project outside of this repository. */
class KorrektPluginTest {
    @TempDir lateinit var dir: File
    private val kotlin = System.getProperty("kotlin.version")

    private fun file(path: String, text: String) = File(dir, path).apply { parentFile.mkdirs(); writeText(text.trimIndent() + "\n") }
    private fun gradle(vararg args: String) = GradleRunner.create().withProjectDir(dir)
        .withTestKitDir(File(System.getProperty("user.home"), ".gradle")) // shares downloaded dependencies
        .withArguments(args.toList() + "--configuration-cache")

    private fun BuildResult.shows(vararg texts: String) = apply { for (t in texts) assertTrue(t in output, "missing '$t' in:\n$output") }
    private fun BuildResult.outcome(task: String) = task(task)!!.outcome

    @BeforeEach fun project() {
        file("settings.gradle.kts", """
            pluginManagement { repositories { maven("${System.getProperty("korrekt.repo")}"); gradlePluginPortal(); mavenCentral() } }
            dependencyResolutionManagement { repositories { maven("${System.getProperty("korrekt.repo")}"); mavenCentral() } }
            rootProject.name = "consumer"
        """)
        buildScript("jvm")
        file("src/main/kotlin/demo/A.kt", """
            package demo
            import korrekt.*

            internal fun half(x: Int): Int {
                requires { x >= 0 }
                ensures { r: Int -> r in 0..x }
                return x / 2
            }
        """)
        file("src/main/kotlin/demo/B.kt", """
            package demo
            import korrekt.*

            fun quarter(x: Int): Int {
                ensures { r: Int -> x < 0 || r in 0..x }
                return if (x < 0) x else half(half(x))
            }
        """)
    }

    private fun buildScript(kind: String, version: String = kotlin, more: String = "") = file("build.gradle.kts", """
        plugins {
            kotlin("$kind") version "$version"
            id("dev.korrekt") version "${System.getProperty("korrekt.version")}"
        }
        $more
    """)

    @Test fun `proves a module and is up to date afterwards`() {
        gradle("korrektVerify").build().shows("korrekt, jvm: 2 functions proved (2 automatically, 0 by hand)", "demo.half", "demo.quarter")
        gradle("korrektVerify").build().run { assertEquals(TaskOutcome.UP_TO_DATE, outcome(":compileKotlin")); shows("Reusing configuration cache") }
    }

    @Test fun `a change in one file is checked against the whole core`() {
        gradle("compileKotlin").build()
        val b = File(dir, "src/main/kotlin/demo/B.kt"); val good = b.readText()
        b.writeText(good.replace("half(half(x))", "half(x) + half(x) + 1"))
        gradle("compileKotlin").buildAndFail().shows("B.kt:6:", "cannot prove in quarter: ensures of quarter", "counterexample (executed): x = ")
        b.writeText("$good\nfun eighth(x: Int): Int = quarter(x) / 2\n")
        gradle("korrektVerify").build().shows("3 functions proved")
    }

    @Test fun `proof files are inputs`() {
        gradle("compileKotlin").build()
        val proof = file("src/main/kotlin/demo/A.lean", "theorem demo.half.proof : demo.half.Obligation := by\n  sorry")
        gradle("compileKotlin").buildAndFail().shows("A.lean:1:", "declaration uses `sorry`")
        proof.writeText("theorem demo.half.proof : demo.half.Obligation := by\n  intro x\n  unfold demo.half\n  vcgen <;> grind\n")
        gradle("korrektVerify").build().shows("(1 automatically, 1 by hand)", "by hand, A.lean")
    }

    @Test fun `public functions must be total unless the build says otherwise`() {
        File(dir, "src/main/kotlin/demo/A.kt").run { writeText(readText().replace("internal fun", "fun")) }
        gradle("compileKotlin").buildAndFail().shows("public core function half has a precondition its unverified callers could break")
        buildScript("jvm", more = "korrekt { totalBoundary = false }")
        gradle("compileKotlin").build()
    }

    @Test fun `verifies selected packages only`() {
        file("src/main/kotlin/app/Main.kt", "package app\nfun main(args: Array<String>) = println(args.map { demo.quarter(it.toInt()) })")
        gradle("compileKotlin").buildAndFail().shows("outside the strict core")
        buildScript("jvm", more = """korrekt { packages = listOf("demo") }""")
        gradle("korrektVerify").build().shows("2 functions proved")
        file("src/main/kotlin/second/C.kt", "package second\nfun next(x: Int): Int = if (x < 10) x + 1 else x")
        buildScript("jvm", more = """korrekt { packages = listOf("demo", "second") }""")
        gradle("korrektVerify").build().shows("3 functions proved", "second.next")
        buildScript("jvm", more = """korrekt { packages = listOf("demo", "typo") }""")
        gradle("compileKotlin").buildAndFail().shows("package typo, configured for verification, has no source files")
    }

    @Test fun `verification can be switched off, visibly`() {
        gradle("korrektVerify", "-Pkorrekt.verify=false").build().shows("w: [korrekt] NOT VERIFIED", "korrekt, jvm: NOT VERIFIED")
        gradle("korrektVerify").build().shows("2 functions proved") // the unproved result is not reused
    }

    @Test fun `proves shared code for every target`() {
        val native = if (System.getProperty("os.name").startsWith("Mac")) "macosArm64" else "linuxX64"
        File(dir, "src/main").renameTo(File(dir, "src/commonMain"))
        // The markers in front of arguments are collected by a part of the compiler that works differently for each kind of target.
        file("src/commonMain/kotlin/demo/C.kt", """
            package demo
            import korrekt.*

            internal class Counter(var n: Int) { @Exclusive fun set(x: Int) { ensures { n == x }; n = x } }
            internal fun reset(@Exclusive c: Counter) { ensures { c.n == 0 }; c.set(0) }
            internal fun both(@Exclusive a: Counter, @Exclusive b: Counter) { ensures { a.n == 0 && b.n == 0 }; reset(@Exclusive a); reset(@Exclusive b) }
        """)
        buildScript("multiplatform", more = "kotlin { jvm(); $native() }")
        gradle("korrektVerify").build().run {
            shows("korrekt, jvm, $native: 5 functions proved")
            assertEquals(TaskOutcome.SUCCESS, outcome(":compileKotlin${native.replaceFirstChar { it.uppercase() }}"))
        }
        File(dir, "src/commonMain/kotlin/demo/B.kt").run { writeText(readText().replace("half(half(x))", "half(x) + 1")) }
        gradle("compileKotlin${native.replaceFirstChar { it.uppercase() }}").buildAndFail().shows("cannot prove in quarter")
        File(dir, "src/commonMain/kotlin/demo/C.kt").run { writeText(readText().replace("reset(@Exclusive b)", "reset(b)")) }
        gradle("compileKotlin${native.replaceFirstChar { it.uppercase() }}").buildAndFail().shows("reset borrows this object and may change it: write '@Exclusive' in front of it")
    }

    /** Two modules: the app only sees what the plugin left in the compiled core. */
    private fun appAndCore(kind: String, sources: String, more: String) {
        File(dir, "src").deleteRecursively()
        file("settings.gradle.kts", File(dir, "settings.gradle.kts").readText() + "\ninclude(\"core\", \"app\")")
        file("build.gradle.kts", "plugins { kotlin(\"$kind\") version \"$kotlin\" apply false; id(\"dev.korrekt\") version \"${System.getProperty("korrekt.version")}\" apply false }")
        file("core/build.gradle.kts", "plugins { kotlin(\"$kind\"); id(\"dev.korrekt\") }\n$more")
        app(kind, more, "plugins { kotlin(\"$kind\"); id(\"dev.korrekt\") }\nkorrekt { core = false }")
        file("core/$sources/demo/Counter.kt", """
            package demo
            import korrekt.*

            class Counter { var n: Int = 0; private set
                @Exclusive fun inc() { ensures { n == (if (old(n) < 1000) old(n) + 1 else old(n)) }; if (n < 1000) n++ }
            }
            fun new(): Counter = Counter()
        """)
    }
    private fun app(kind: String, more: String, plugins: String) = file("app/build.gradle.kts", "$plugins\n$more\n" + if (kind == "jvm") "dependencies { implementation(project(\":core\")) }" else "kotlin { sourceSets.commonMain.dependencies { implementation(project(\":core\")) } }")
    private val safe = """
        package app
        import demo.*
        import korrekt.*

        val shared = Guarded(new())
        fun twice(): Int { shared.change { it.inc(); it.inc() }; return shared.look { it.n } }
        fun local(): Int { val c = Counter(); c.inc(); return c.n }
    """

    @Test fun `checks what other modules do with mutable objects`() {
        appAndCore("jvm", "src/main/kotlin", "")
        val main = file("app/src/main/kotlin/app/Main.kt", safe)
        gradle(":app:korrektVerify", "-Pkorrekt.leanHome=${System.getenv("LEAN_HOME") ?: "${System.getProperty("user.home")}/.local/share/mise/installs/lean/4.37.1"}").build().run {
            shows(":app, jvm: nothing to verify, one thread at a time uses the objects of the core"); assertTrue("can change, and the proofs only hold" !in output, output)
        }
        main.appendText("val leaked = new()\n")
        gradle(":app:compileKotlin").buildAndFail().shows("Main.kt:8:", "a property cannot hold a Counter: other threads could reach it there. Keep a 'Guarded<Counter>' instead")
        // Without the plugin, the compiler can only say that nobody checks this.
        app("jvm", "", "plugins { kotlin(\"jvm\") }")
        gradle(":app:compileKotlin").build().shows("w: ", "the proofs only hold if one thread at a time uses them. Apply the plugin 'dev.korrekt' to this module")
    }

    @Test fun `checks other modules for every target`() {
        val native = if (System.getProperty("os.name").startsWith("Mac")) "macosArm64" else "linuxX64"; val compile = ":app:compileKotlin${native.replaceFirstChar { it.uppercase() }}"
        appAndCore("multiplatform", "src/commonMain/kotlin", "kotlin { jvm(); $native() }")
        val main = file("app/src/commonMain/kotlin/app/Main.kt", safe)
        gradle(":app:korrektVerify").build().shows(":app, jvm, $native: nothing to verify, one thread at a time uses the objects of the core")
        main.appendText("fun later(): () -> Unit { val c = new(); return { c.inc() } }\n")
        gradle(compile).buildAndFail().shows("Main.kt:8:", "this code may run later or in another thread, so it cannot use 'c'")
    }

    /** The parts of the compiler plugin can be exchanged. How they are written is in the tests of the compiler plugin; here is how a build gets them. */
    @Test fun `takes translators and checkers from the class path of the compiler plugin`() {
        gradle("compileKotlin", "-Pkorrekt.translator=rocq").buildAndFail().shows("there is no translator 'rocq'; on the class path of the plugin are: lean, viper")
        gradle("compileKotlin", "-Pkorrekt.checker=count").buildAndFail().shows("there is no checker 'count'; on the class path of the plugin are: lean, viper")

        file("settings.gradle.kts", File(dir, "settings.gradle.kts").readText() + "\ninclude(\"second\")")
        file("second/build.gradle.kts", """
            plugins { kotlin("jvm") }
            dependencies { compileOnly("dev.korrekt:korrekt-pipeline:${System.getProperty("korrekt.version")}") }
        """)
        file("second/src/main/kotlin/second/Count.kt", """
            package second
            import korrekt.pipeline.*
            import java.io.File

            /** A second opinion about Lean problems, which only counts the claims. */
            class Count : Checker {
                override val name = "count"
                override val format = "lean"
                override fun check(problem: Problem, work: File, run: Run) = Verdict(true, problem.claims.toString() + " claims counted")
            }
        """)
        file("second/src/main/resources/META-INF/services/korrekt.pipeline.Checker", "second.Count")
        val trace = File(dir, "build/trace.txt")
        buildScript("jvm", more = """
            dependencies { kotlinCompilerPluginClasspath(project(":second")) }
            kotlin { compilerOptions { freeCompilerArgs.addAll("-P", "plugin:dev.korrekt:trace=${trace.invariantSeparatorsPath}") } }
        """)
        gradle("korrektVerify", "-Pkorrekt.checker=lean,count").build().shows("korrekt, jvm: 2 functions proved (2 automatically, 0 by hand)", "2 claims counted")
        // Both checkers ran, at the same time.
        assertEquals(listOf("prove/lean proof, concurrent", "prove/count proof, concurrent"), trace.readLines().filter { it.startsWith("prove/") }.map { it.replace(Regex(": \\d+ ms"), "") })
        // Without the checker 'lean', the build needs no Lean.
        gradle("korrektVerify", "-Pkorrekt.checker=count", "-Pkorrekt.leanHome=$dir").build().shows("korrekt, jvm: 2 claims counted")
    }

    /** Nobody has to install Lean. How it is fetched is tested with the pipeline, without a download of 1 GB: here is that the build asks for it. */
    @Test fun `fetches Lean on a machine that has none or another version, but not offline`() {
        val home = File(dir, "home").apply { mkdirs() }
        // Another version, as a plain installation on the PATH.
        for (program in listOf("lean", "leanexport")) file("other/bin/$program", "#!/bin/sh\necho 'Lean (version 4.20.0, Release)'").setExecutable(true)
        file("other/include/lean/version.h", "#define LEAN_VERSION_STRING \"4.20.0\"")
        val path = (listOf("$dir/other/bin") + System.getenv("PATH").split(File.pathSeparator).filter { !File(it, "lean").exists() }).joinToString(File.pathSeparator)
        val offline = gradle("korrektVerify", "--offline", "-Duser.home=$home", "-Pkorrekt.tools=$home/tools").withEnvironment(System.getenv() - "LEAN_HOME" + ("PATH" to path))
        offline.buildAndFail().shows("Lean 4.37.1 is not on this machine, and this build may not download it. Install Lean 4.37.1")
        // What is in the directory for fetched tools is what the build runs, whatever this kind of machine is called. It is not Lean
        // here, and never a link to the real one: cleaning up could go through the link and empty the installation.
        for (machine in listOf("darwin", "darwin_aarch64", "linux", "linux_aarch64"))
            file("home/tools/lean-4.37.1-$machine/bin/lean", "#!/bin/sh\necho 'Lean (version 0.0.0, a test)'").setExecutable(true)
        offline.buildAndFail().shows("korrekt needs Lean 4.37.1, but $home/tools/lean-4.37.1-", " has: Lean (version 0.0.0, a test)")
    }

    /** This machine as a new one: no Lean and no Viper tools that a build could find by itself. */
    private val bare: Map<String, String> get() = System.getenv() - "LEAN_HOME" - "VIPER_HOME" +
        ("PATH" to System.getenv("PATH").split(File.pathSeparator).filter { !File(it, "lean").exists() }.joinToString(File.pathSeparator))

    /**
     * A translator that writes Viper problems, on the class path of the compiler plugin. It writes the same problem for every core: one
     * claim about `half`. So these tests say how a build gets the Viper tools, and nothing about the translation to Viper.
     */
    private fun fixedTranslator() {
        file("settings.gradle.kts", File(dir, "settings.gradle.kts").readText() + "\ninclude(\"second\")")
        file("second/build.gradle.kts", """
            plugins { kotlin("jvm") }
            dependencies {
                compileOnly("dev.korrekt:korrekt-frontend:${System.getProperty("korrekt.version")}")
                compileOnly("dev.korrekt:korrekt-viper:${System.getProperty("korrekt.version")}")
                compileOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kotlin")
            }
        """)
        // The Viper names have dollar signs, written as \u0024 here.
        file("second/src/main/kotlin/second/Fixed.kt", """
            package second
            import korrekt.frontend.*
            import korrekt.pipeline.*
            import korrekt.viper.*
            import org.jetbrains.kotlin.ir.declarations.path

            class Fixed : Translator {
                override val name = "fixed"
                override val format = ViperProblem.FORMAT
                override fun translation(core: Core) = object : Translation {
                    override fun problem(program: Program, run: Run): Problem {
                        val file = core.files.first { it.path.endsWith("A.kt") }
                        val proof = "half\u0024\u0024proof"; val chosen = "c\u00241"
                        val text = listOf(
                            "method sanity\u0024() {", "  assert false", "}",
                            "method " + proof + "(x: Int) returns (r: Int)", "  requires x >= 0", "{", "  r := x / 2", "  var " + chosen + ": Bool",
                            "  if (" + chosen + ") { assert 0 <= r && r <= x   // A.kt:6:5 ensures of half", "    inhale false }", "}",
                        ).joinToString("") { it + "\n" }
                        return ViperProblem(text, listOf(ViperFunction(proof, "demo.half", file.path, 4, 4, 11)), listOf(ViperCheck(9, "A.kt", 6, 5, "ensures of half", 0)), 2,
                            core.files.map { ViperSource(it.path, core.label(it)) })
                    }
                }
            }
        """)
        file("second/src/main/resources/META-INF/services/korrekt.frontend.Translator", "second.Fixed")
        buildScript("jvm", more = """dependencies { kotlinCompilerPluginClasspath(project(":second")) }""")
    }

    @Test fun `proves with Viper, with the tools that the build names`() {
        fixedTranslator()
        // The property, then VIPER_HOME. A directory that was named is used, whatever is in it.
        val none = File(dir, "none").apply { mkdirs() }; val other = File(dir, "other").apply { mkdirs() }
        gradle("compileKotlin", "-Pkorrekt.translator=fixed", "-Pkorrekt.viperHome=$none").buildAndFail().shows("no Viper tools at $none (backends/viperserver.jar is missing)")
        gradle("compileKotlin", "-Pkorrekt.translator=fixed").withEnvironment(bare + ("VIPER_HOME" to "$other")).buildAndFail().shows("no Viper tools at $other (backends/viperserver.jar is missing)")
        gradle("compileKotlin", "-Pkorrekt.translator=fixed", "-Pkorrekt.viperHome=$none").withEnvironment(bare + ("VIPER_HOME" to "$other")).buildAndFail().shows("no Viper tools at $none (backends/viperserver.jar is missing)")
        buildScript("jvm", more = """
            dependencies { kotlinCompilerPluginClasspath(project(":second")) }
            korrekt { viperHome = file("other") }
        """)
        gradle("compileKotlin", "-Pkorrekt.translator=fixed").withEnvironment(bare).buildAndFail().shows("no Viper tools at ${other.canonicalPath} (backends/viperserver.jar is missing)")
        buildScript("jvm", more = """dependencies { kotlinCompilerPluginClasspath(project(":second")) }""")

        // The real tools: those of VIPER_HOME, or else the ones that the checker fetches itself.
        val proved = gradle("korrektVerify", "-Pkorrekt.translator=fixed", "-Pkorrekt.checker=viper")
        proved.build().shows("korrekt, jvm: 1 functions proved (1 automatically, 0 by hand)", "demo.half")
        // A proof by hand is a file for Lean. A build that proves with Viper does not read it, and does not run again because of it.
        file("src/main/kotlin/demo/A.lean", "theorem demo.half.proof : demo.half.Obligation := by\n  sorry")
        proved.build().run { assertEquals(TaskOutcome.UP_TO_DATE, outcome(":compileKotlin")); shows("1 functions proved") }
        // Lean would read it: it is not a proof, so the same module is not proved with Lean.
        gradle("korrektVerify").buildAndFail().shows("A.lean:1:", "declaration uses `sorry`")
    }

    /** Nobody has to install the Viper tools. How they are fetched is tested with the checker, without a download: here is that the build asks for it. */
    @Test fun `fetches Viper for a build that proves with Viper, and Lean for one that proves with Lean`() {
        val system = System.getProperty("os.name").lowercase(); val intel = System.getProperty("os.arch").lowercase() in setOf("x86_64", "amd64")
        assumeTrue(system.startsWith("mac") || intel && (system.startsWith("linux") || system.startsWith("windows")), "the release of the Viper tools has no archive for this kind of machine")
        fixedTranslator()
        val home = File(dir, "home").apply { mkdirs() }
        // Tools cannot be fetched to this place, so nothing is downloaded here: the compiler gives up before it asks anybody.
        val nowhere = "${file("taken", "a file, where a directory would have to be")}/tools"
        val noViper = "korrekt: there is no Viper 26.08 on this machine. If a proof needs it, the compiler fetches it now, once: about 120 MB, and 190 MB unpacked in "
        val noLean = "korrekt: there is no Lean 4.37.1 on this machine. If a proof needs it, the compiler fetches it now, once: about 1 GB, and 3.5 GB unpacked in "
        fun viper(vararg more: String) = gradle("compileKotlin", "-Pkorrekt.translator=fixed", "-Pkorrekt.checker=viper", "-Duser.home=$home", *more).withEnvironment(bare)

        viper("-Pkorrekt.tools=$nowhere").buildAndFail().run {
            shows(noViper + nowhere, "cannot fetch Viper 26.08 from https://github.com/viperproject/viper-ide/releases/download/v.26.08-release/ViperTools", " to $nowhere: ")
            assertFalse("Lean 4.37.1" in output, output)
        }
        // Not in a build that has to do without the internet. It says what is missing, and how to name tools.
        viper("-Pkorrekt.tools=$home/tools", "--offline").buildAndFail().run {
            shows("Viper 26.08 is not on this machine, and this build may not download it. Unpack the Viper tools of the release v.26.08", "the Gradle property korrekt.viperHome")
            assertFalse("there is no Viper" in output, output)
        }
        // What is in the directory for fetched tools is what the build runs, without a word.
        for (machine in listOf("darwin", "darwin_aarch64", "linux", "windows")) File(home, "tools/viper-26.08-$machine").mkdirs()
        viper("-Pkorrekt.tools=$home/tools").buildAndFail().run {
            shows("no Viper tools at $home/tools/viper-26.08-", " (backends/viperserver.jar is missing)"); assertFalse("there is no Viper" in output, output)
        }

        // Whoever proves with Viper hears nothing about Lean, and the build does not even look where Lean is: it is the same build
        // with another LEAN_HOME. This is the translator 'viper' itself, so the outcome of the compilation is not the subject here.
        val chosen = gradle("compileKotlin", "-Pkorrekt.translator=viper", "-Duser.home=$home", "-Pkorrekt.tools=$nowhere")
        chosen.withEnvironment(bare + ("LEAN_HOME" to "$dir/a")).run().run { shows(noViper + nowhere); assertFalse("Lean 4.37.1" in output, output); assertFalse("Reusing configuration cache" in output, output) }
        chosen.withEnvironment(bare + ("LEAN_HOME" to "$dir/b")).run().run { shows("Reusing configuration cache", noViper + nowhere); assertFalse("Lean 4.37.1" in output, output) }
        // Whoever proves with Lean hears about Lean, and nothing about Viper. For this build, another LEAN_HOME is another build.
        val lean = gradle("compileKotlin", "-Duser.home=$home", "-Pkorrekt.tools=$nowhere")
        lean.withEnvironment(bare).buildAndFail().run { shows(noLean + nowhere, "cannot fetch Lean 4.37.1 from "); assertFalse("Viper" in output, output) }
        lean.withEnvironment(bare + ("LEAN_HOME" to "$dir/a")).buildAndFail().run { shows("no Lean installation at", "environment variable 'LEAN_HOME' has changed"); assertFalse("there is no Lean" in output, output) }
    }

    @Test fun `explains a wrong setup`() {
        buildScript("jvm", more = """korrekt { core = false; packages = listOf("demo") }""")
        gradle("compileKotlin").buildAndFail().shows("'packages' are the ones to verify, but 'core = false' says that there are none")
        buildScript("jvm")

        gradle("compileKotlin", "-Pkorrekt.leanHome=$dir").buildAndFail().shows("no Lean installation at")
        gradle("compileKotlin", "-Pkorrekt.timeout=soon").buildAndFail().shows("-Pkorrekt.timeout needs a number of seconds, not 'soon'")
        buildScript("jvm", version = "2.4.20")
        gradle("compileKotlin").buildAndFail().shows("works with Kotlin $kotlin only, but this build uses Kotlin 2.4.20")
    }
}
