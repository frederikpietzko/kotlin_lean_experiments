package korrekt.plugin

import korrekt.pipeline.remove
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Loops through the whole compiler, with the Viper translator and Silicon: what is false on the JVM is rejected, for the one check
 * that sees it, and the same loop with a true claim is proved.
 *
 * A loop is written out as one round that starts from values that nobody knows. Each false function here is proved, or rejected for
 * another check, when one line of that is wrong: what the loop forgets behind itself, that the condition is part of the round, what
 * is checked when a round goes on and when the condition ends the loop, and that nothing is known about the condition behind a
 * `break`.
 */
class ViperLoopsTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String)

    /** Compiles [code] with the Viper backend. The errors as `line: first line of the message`; the first function is in line 3. */
    private fun compile(into: String, code: String): Compiled {
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.line}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        File(sources, "Core.kt").writeText(head + code.trimIndent())
        val options = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core")
        K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(sources.path)
            destination = File(out, "$into/classes").path
            classpath = System.getProperty("korrekt.api")
            noStdlib = true; jvmTarget = "17"
            pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
            pluginOptions = options.map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
        })
        return Compiled(errors, File(out, "$into/report.txt").takeIf { it.exists() }?.readText() ?: "")
    }

    @Test fun `true claims about loops are proved`() {
        // What the JVM returns: n; 3; n; 2 * n; 0; 8. `stops` leaves by `break`, `condAssigns` counts in its condition, the body of
        // `empty` is the empty statement, and the `return` in the condition of `leaves` is never reached.
        val c = compile("loops-true", """
            fun count(n: Int): Int { requires { n >= 0 && n <= 100 }; ensures { r: Int -> r == n }; var i = 0; while (i < n) { invariant { 0 <= i && i <= n }; decreases { n - i }; i = i + 1 }; return i }
            fun stops(n: Int): Int { requires { n >= 5 && n <= 100 }; ensures { r: Int -> 0 <= r && r <= 3 }; var i = 0; while (i < n) { invariant { 0 <= i && i <= 3 }; decreases { n - i }; if (i == 3) break; i = i + 1 }; return i }
            fun condAssigns(n: Int): Int { requires { n in 1..10 }; ensures { r: Int -> 0 <= r && r <= n }; var i = 0; while (i < n && i++ >= 0) { invariant { 0 <= i && i <= n }; decreases { n - i }; if (i > 100) break }; return i }
            fun sum(n: Int): Int { requires { n >= 0 && n <= 100 }; ensures { r: Int -> r == 2 * n }; var s = 0; for (i in 0 until n) { invariant { s == 2 * i }; s = s + 2 }; return s }
            fun empty(n: Int): Int { ensures { r: Int -> r == 0 }; var s = 0; for (i in 0 until n) ; return s }
            fun leaves(n: Int): Int { ensures { r: Int -> r == 8 }; var i = 0; while (if (i < 3) i < 2 else return 7) { invariant { 0 <= i && i <= 2 }; decreases { 3 - i }; i = i + 1 }; return 8 }
        """)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("6 functions proved (6 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a false claim about a loop is rejected for the check that sees it`() {
        val found = compile("loops-false", """
            fun forgets(n: Int): Int { requires { n >= 0 && n <= 100 }; ensures { r: Int -> r == 0 }; var i = 0; while (i < n) { invariant { 0 <= i && i <= n }; decreases { n - i }; i = i + 1 }; return i }
            fun notKept(n: Int): Int { requires { n >= 0 && n <= 100 }; ensures { r: Int -> r <= 5 }; var i = 0; while (i < n) { invariant { 0 <= i && i <= 5 }; decreases { n - i }; i = i + 1 }; return i }
            fun exitBreaks(n: Int): Int { requires { n in 1..10 }; ensures { r: Int -> r <= n }; var i = 0; while (i++ < n) { invariant { i in 0..n }; decreases { 20 - i }; if (i > 100) break }; return i }
            fun stops(n: Int): Int { requires { n >= 5 && n <= 100 }; ensures { r: Int -> r == n }; var i = 0; while (i < n) { invariant { 0 <= i && i <= n }; decreases { n - i }; if (i == 3) break; i = i + 1 }; return i }
            fun condAssigns(n: Int): Int { requires { n in 1..10 }; ensures { r: Int -> r == 0 }; var i = 0; while (i < n && i++ >= 0) { invariant { 0 <= i && i <= n }; decreases { n - i }; if (i > 100) break }; return i }
            fun sum(n: Int): Int { requires { n >= 0 && n <= 100 }; ensures { r: Int -> r == 0 }; var s = 0; for (i in 0 until n) { invariant { s == 2 * i }; s = s + 2 }; return s }
            fun empty(n: Int): Int { ensures { r: Int -> r == 1 }; var s = 0; for (i in 0 until n) ; return s }
            fun leaves(n: Int): Int { ensures { r: Int -> r == 8 }; var i = 0; while (if (i < 3) true else return 7) { invariant { 0 <= i && i <= 3 }; decreases { 3 - i }; i = i + 1 }; return 8 }
        """).errors
        assertEquals(listOf(
            // JVM: n. Behind the loop i is not what it was in front of it.
            "3: cannot prove in forgets: ensures of forgets",
            // JVM: n. A round does not keep `i <= 5`; with that assumed behind the loop, the `ensures` follows.
            "4: cannot prove in notKept: invariant",
            // JVM: n + 1. The condition counts once more when it ends the loop: the invariant is false there.
            "5: cannot prove in exitBreaks: invariant",
            // JVM: 3. The loop is left by `break`, so nothing says that its condition is false behind it.
            "6: cannot prove in stops: ensures of stops",
            // JVM: n. Only the condition gives i a value, and the loop forgets it all the same.
            "7: cannot prove in condAssigns: ensures of condAssigns",
            // JVM: 2 * n, 0, and 7 (the `return` in the condition).
            "8: cannot prove in sum: ensures of sum", "9: cannot prove in empty: ensures of empty", "10: cannot prove in leaves: ensures of leaves",
        ), found)
    }

    @Test fun `a clause that nobody reads is refused`() {
        // On the JVM the first function returns 3, the second and the fourth 0, the others a. The Lean backend proves all five: it
        // leaves these clauses out, and both measures where there are two. Alone, each measure of `twoMeasures` is refused.
        val found = compile("loops-clauses", """
            fun ensuresInWhile(a: Int): Int { var i = 0; while (i < 3) { ensures { r: Int -> r == 77 }; invariant { 0 <= i && i <= 3 }; decreases { 3 - i }; i = i + 1 }; return i }
            fun requiresInFor(a: Int): Int { var s = 0; for (i in 0 until 3) { requires { a > 100 }; invariant { s == 0 } }; return s }
            fun invariantInFunction(a: Int): Int { invariant { a > 100 }; return a }
            fun twoMeasures(a: Int): Int { var s = 0; for (i in 0 until 3) { decreases { 7 + a }; decreases { 5 + a }; invariant { s == 0 } }; return s }
            fun twoMeasuresInFunction(a: Int): Int { decreases { a }; decreases { a + 1 }; return a }
        """).errors
        val loop = "; what holds before every round, and so behind the loop, is an 'invariant { }'"
        // The errors in the code of the functions come first, those in their contracts behind them.
        assertEquals(listOf(
            "3: outside the strict core: a loop has no 'ensures' clause$loop",
            "4: outside the strict core: a loop has no 'requires' clause$loop",
            "6: outside the strict core: more than one 'decreases' clause; a loop has one measure",
            "5: outside the strict core: a function has no 'invariant' clause; an invariant belongs at the start of a loop body",
            "7: outside the strict core: more than one 'decreases' clause; a function has one measure",
        ), found)
    }
}
