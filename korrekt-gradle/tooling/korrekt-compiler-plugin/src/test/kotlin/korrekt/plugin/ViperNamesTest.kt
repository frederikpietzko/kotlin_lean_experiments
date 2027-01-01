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
 * For the Viper backend, what only has the name of an operation of Kotlin's library is not that operation.
 *
 * Each rejected program here was once proved by it, although the JVM says otherwise: a call was taken for `Int.MAX_VALUE`, a
 * comparison, a range test, the call of a function value or a scope function because of its name, and the code that really runs was
 * never looked at. The Lean backend still proves all of them but the one without a package.
 */
class ViperNamesTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String)

    /** Compiles [files] (name to text) with the Viper backend. The errors as `file:line: first line of the message`. [core]: the package that is verified, null for all files. */
    private fun compile(into: String, core: String?, vararg files: Pair<String, String>): Compiled {
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.path.substringAfterLast('/')}:${it.line}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        for ((name, text) in files) File(sources, name).writeText(text)
        val options = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", core?.let { "package=$it" })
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
    private fun errors(into: String, vararg files: Pair<String, String>) = compile(into, "bank.core", *files).errors

    @Test fun `the operations of the library themselves are known`() {
        val c = compile("names-real", "bank.core", "Core.kt" to head + """
            fun limit(): Int { ensures { r: Int -> r == 2147483647 }; return Int.MAX_VALUE }
            fun low(): Long { ensures { r: Long -> r == -9223372036854775807L - 1L }; return Long.MIN_VALUE }
            fun inside(x: Long): Boolean { ensures { r: Boolean -> r == (x >= 1L && x <= 10L) }; return x in 1..10 }
            fun below(x: Int, y: Int): Boolean { ensures { r: Boolean -> r == (x >= 0 && x < y) }; return x in 0 until y }
            fun less(x: Int, y: Long): Boolean { ensures { r: Boolean -> r == (x < y) }; return x < y }
            fun viaRun(x: Int): Int { ensures { r: Int -> r == x }; return run { x } }
            fun checked(x: Int): Int { requires { x > 0 }; ensures { r: Int -> r == x }; require(x > 0); return x }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("7 functions proved (7 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a property that is named like a limit of Int is not that limit`() {
        // On the JVM limit() is 100.
        val found = errors("names-limit", "Core.kt" to head + "import other.Limits\nfun limit(): Int { ensures { r: Int -> r == 2147483647 }; return Limits.MAX_VALUE }\n",
            "Other.kt" to "package other\nclass Limits { companion object { val MAX_VALUE = 100 } }\n")
        assertEquals(listOf("Core.kt:4: outside the strict core: property MAX_VALUE of other.Limits.Companion is outside the core subset"), found)
    }

    @Test fun `a function that is named compareTo is called like any other`() {
        // On the JVM less(1, 2) is false. The twin says what is true, and is proved.
        val found = errors("names-compare", "Core.kt" to head + """
            fun compareTo(a: Int, b: Int): Int { return 0 }
            fun less(x: Int, y: Int): Boolean { ensures { r: Boolean -> r == (x < y) }; return compareTo(x, y) < 0 }
            fun never(x: Int, y: Int): Boolean { ensures { r: Boolean -> !r }; return compareTo(x, y) < 0 }
        """.trimIndent())
        assertEquals(listOf("Core.kt:4: cannot prove in less: ensures of less"), found)
    }

    @Test fun `a function that is named like a comparison of the compiler is called like any other`() {
        // Only a program without a package can have a function with the whole name `less`. On the JVM viaLess(1, 2) is false.
        val c = compile("names-less", null, "Core.kt" to """
            import korrekt.*
            fun less(a: Int, b: Int): Boolean { return a > b }
            fun viaLess(x: Int, y: Int): Boolean { ensures { r: Boolean -> r == (x < y) }; return less(x, y) }
            fun viaGreater(x: Int, y: Int): Boolean { ensures { r: Boolean -> r == (x > y) }; return less(x, y) }
        """.trimIndent())
        assertEquals(listOf("Core.kt:3: cannot prove in viaLess: ensures of viaLess"), c.errors)
    }

    @Test fun `a function that is named contains is not the test of a range`() {
        // On the JVM inside(5L) is false.
        val found = errors("names-contains", "Core.kt" to head + "import other.contains\nfun inside(x: Long): Boolean { ensures { r: Boolean -> r == (x >= 1L && x <= 10L) }; return x in 1..10 }\n",
            "Other.kt" to "package other\noperator fun IntRange.contains(x: Long): Boolean = false\n")
        assertEquals(listOf("Core.kt:4: outside the strict core: call to other.contains, which is not a core function"), found)
    }

    @Test fun `a function that is named invoke is not the call of its first argument`() {
        // On the JVM viaInvoke(5) is 42.
        val found = errors("names-invoke", "Core.kt" to head + "import other.invoke\nfun viaInvoke(x: Int): Int { requires { x >= 0 && x < 100 }; ensures { r: Int -> r == x + 1 }; return invoke({ it + 1 }, x) }\n",
            "Other.kt" to "package other\nfun invoke(f: (Int) -> Int, x: Int): Int = 42\n")
        assertEquals(listOf("Core.kt:4: outside the strict core: a function named invoke whose first argument is a function is not supported: it looks like the call of that function"), found)
    }

    @Test fun `an object that is named kotlin is not Kotlin's library`() {
        // On the JVM viaRun(5) is 42 and limit() is 100.
        val found = errors("names-kotlin", "Core.kt" to head + """
            import kotlin as K
            fun viaRun(x: Int): Int { ensures { r: Int -> r == x }; return K.run { x } }
            fun limit(): Int { ensures { r: Int -> r == 2147483647 }; return K.Int.Companion.MAX_VALUE }
        """.trimIndent(), "Other.kt" to "typealias I = Int\nobject kotlin {\n    fun run(block: () -> I): I = 42\n    object Int { object Companion { val MAX_VALUE: I = 100 } }\n}\n")
        assertEquals(listOf("Core.kt:4: outside the strict core: kotlin.run here is not the one of Kotlin's library: a declaration that only has that name is not supported",
            "Core.kt:5: outside the strict core: kotlin.Int.Companion.<get-MAX_VALUE> here is not the one of Kotlin's library: a declaration that only has that name is not supported"), found)
    }

    @Test fun `an object that is named korrekt is not korrekt`() {
        // On the JVM both() is 0: this parallel runs nothing.
        val found = errors("names-korrekt", "Core.kt" to head + """
            import korrekt as Q
            fun both(): Int { ensures { r: Int -> r == 0 }; Q.parallel({ }, { }); return 0 }
        """.trimIndent(), "Other.kt" to "object korrekt { fun parallel(first: () -> Unit, second: () -> Unit) {} }\n")
        assertEquals(listOf("Core.kt:4: outside the strict core: korrekt.parallel here is not the one of korrekt: a declaration that only has that name is not supported"), found)
    }
}
