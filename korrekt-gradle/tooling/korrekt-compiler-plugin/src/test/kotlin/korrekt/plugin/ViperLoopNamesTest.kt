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
 * For the Viper backend, a loop over what only has the name of Kotlin's `repeat` or `until` is not a counting loop.
 *
 * Both rejected programs here were once proved by it, although the JVM says otherwise: a Java class can give its static methods
 * the full names `kotlin.repeat` and `kotlin.ranges.until`, and no object stands in front of their arguments. The Lean backend
 * still proves both.
 *
 * The last two tests are about the same door where no loop is: a Java class in a package of Kotlin gives its methods the names of
 * the range test and of the compiler's comparison. Both programs were proved too, and are by the Lean backend.
 */
class ViperLoopNamesTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String)

    /** Compiles [files] (path to text; Java files too) with the Viper backend. The errors as `file:line: first line of the message`. */
    private fun compile(into: String, vararg files: Pair<String, String>): Compiled {
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.path.substringAfterLast('/')}:${it.line}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        // A Java class is found by the folders of its package.
        for ((name, text) in files) File(sources, name).apply { parentFile.mkdirs() }.writeText(text)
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

    @Test fun `the loops of the library themselves are known`() {
        val c = compile("loops-real", "Core.kt" to head + """
            fun viaUntil(n: Int): Int { requires { n >= 0 && n <= 10 }; ensures { r: Int -> r == n }; var s = 0; for (i in 0 until n) { invariant { s == i }; s = s + 1 }; return s }
            fun viaRangeUntil(n: Int): Int { requires { n >= 0 && n <= 10 }; ensures { r: Int -> r == n }; var s = 0; for (i in 0..<n) { invariant { s == i }; s = s + 1 }; return s }
            fun viaRepeat(n: Int): Int { requires { n >= 0 && n <= 10 }; ensures { r: Int -> r == n }; var s = 0; repeat(n) { invariant { s == it }; s = s + 1 }; return s }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("3 functions proved (3 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a repeat of a Java class that is named kotlin is not Kotlin's repeat`() {
        // On the JVM count(5) is 0: this repeat runs nothing. The frontend makes a loop of any call with the name `kotlin.repeat`.
        val found = compile("loops-repeat", "Core.kt" to head + """
            import kotlin as K
            fun count(n: Int): Int { requires { n >= 0 && n <= 10 }; ensures { r: Int -> r == n }; var s = 0; K.repeat<(Int) -> Unit>(n) { invariant { s == it }; s = s + 1 }; return s }
        """.trimIndent(), "kotlin.java" to "public class kotlin { public static <T> void repeat(int times, T action) {} }\n").errors
        assertEquals(listOf("Core.kt:4: outside the strict core: kotlin.repeat here is not the one of Kotlin's library: a declaration that only has that name is not supported"), found)
    }

    @Test fun `an until of a Java class in the package kotlin is not Kotlin's until`() {
        // On the JVM count(5) is 6: the loop runs over 0, 1, ..., n. The class is in a package `kotlin`, so it counts as declared by a
        // library there, and its method returns a number, so nothing stands between the call and the iterator of the loop.
        val found = compile("loops-until", "Core.kt" to head + """
            import other.iterator
            import kotlin.ranges as R
            fun count(n: Int): Int { requires { n >= 0 && n <= 10 }; ensures { r: Int -> r == n }; var s = 0; for (i in R.until(0, n)) { invariant { s == i }; s = s + 1 }; return s }
        """.trimIndent(), "Other.kt" to "package other\noperator fun Int.iterator(): Iterator<Int> = (0..this).iterator()\n",
            "kotlin/ranges.java" to "package kotlin;\npublic class ranges { public static int until(int a, int b) { return b; } }\n").errors
        assertEquals(listOf("Core.kt:5: outside the strict core: kotlin.ranges.until here is not the one of Kotlin's library: a declaration that only has that name is not supported"), found)
    }

    @Test fun `a range test of a Java class in the package kotlin is not Kotlin's`() {
        // On the JVM inside(12) is 1: this `contains` is always true.
        val found = compile("loops-contains", "Core.kt" to head + """
            import kotlin.ranges as R
            fun inside(n: Int): Int { requires { n >= 10 && n <= 20 }; ensures { r: Int -> r == 0 }; return if (R.contains(R.until(0, 10), n)) 1 else 0 }
        """.trimIndent(), "kotlin/ranges.java" to "package kotlin;\npublic class ranges { public static int until(int a, int b) { return b; } public static boolean contains(int range, int x) { return true; } }\n").errors
        assertEquals(listOf("contains", "until").map { "Core.kt:4: outside the strict core: kotlin.ranges.$it here is not the one of Kotlin's library: a declaration that only has that name is not supported" }, found)
    }

    @Test fun `a comparison of a Java class in the package of the compiler's is not the compiler's`() {
        // On the JVM viaLess(5) is 1: this `less` is always true, and it runs, because the compiler knows no `less` of a Long and an Int.
        val found = compile("loops-less", "Core.kt" to head + """
            import kotlin.internal.ir as X
            fun viaLess(n: Int): Int { requires { n >= 0 && n <= 100 }; ensures { r: Int -> r == 0 }; return if (X.less(n.toLong(), 0)) 1 else 0 }
        """.trimIndent(), "kotlin/internal/ir.java" to "package kotlin.internal;\npublic class ir { public static boolean less(long a, int b) { return true; } }\n").errors
        assertEquals(listOf("Core.kt:4: outside the strict core: kotlin.internal.ir.less here is not the one of Kotlin's library: a declaration that only has that name is not supported"), found)
    }
}
