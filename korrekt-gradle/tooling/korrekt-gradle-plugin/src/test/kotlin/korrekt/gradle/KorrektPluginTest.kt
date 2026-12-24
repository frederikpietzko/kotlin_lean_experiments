package korrekt.gradle

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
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

    @Test fun `explains a wrong setup`() {
        gradle("compileKotlin", "-Pkorrekt.leanHome=$dir").buildAndFail().shows("no Lean installation at")
        buildScript("jvm", version = "2.4.20")
        gradle("compileKotlin").buildAndFail().shows("works with Kotlin $kotlin only, but this build uses Kotlin 2.4.20")
    }
}
