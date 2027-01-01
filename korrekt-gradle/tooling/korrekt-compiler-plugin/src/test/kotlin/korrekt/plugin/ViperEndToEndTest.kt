package korrekt.plugin

import korrekt.pipeline.remove
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * The Viper checker behind a real compilation: its option, the places of its errors in the Kotlin code, and its report. The checker
 * itself is tested in its own module. The translator here is the one of Fakes.kt, which writes the same problem for `data/exchange`
 * every time, so this test says nothing about the translation to Viper.
 */
class ViperEndToEndTest {
    /** The Viper tools that somebody named for the tests. Without them, the checker fetches its own, as it does in a build. */
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }

    private class Compiled(val exit: ExitCode, val errors: List<Pair<String, String>>, val info: String)

    /** Like `compile` of the other tests, with the fixed translator, and with the column of each error. [without]: options that are left out. */
    private fun compile(into: String, vararg options: String, without: Set<String> = emptySet()): Compiled {
        val errors = mutableListOf<Pair<String, String>>(); val info = StringBuilder()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.path.substringAfterLast('/')}:${it.line}:${it.column}" } ?: "") to message else if (message.startsWith("[korrekt]")) info.appendLine(message)
            }
        }
        remove(File(out, into))
        val base = listOfNotNull("translator=fixed", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "package=bank.core")
        val given = options.map { it.substringBefore('=') } + without
        val exit = K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(File(data, "exchange").path)
            destination = File(out, "$into/classes").path
            classpath = System.getProperty("korrekt.api")
            noStdlib = true; jvmTarget = "17"
            pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
            pluginOptions = (base.filter { it.substringBefore('=') !in given } + options).map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
        })
        return Compiled(exit, errors, info.toString())
    }
    private fun hasClasses(into: String) = File(out, "$into/classes").walk().any { it.extension == "class" }

    @Test fun `proves with Silicon and writes the report`() {
        val c = compile("viper-proved")
        assertEquals(emptyList<Pair<String, String>>(), c.errors); assertEquals(ExitCode.OK, c.exit); assertTrue(hasClasses("viper-proved"), "no class files")
        val report = File(out, "viper-proved/report.txt").readText()
        assertTrue(Regex("1 functions proved \\(1 automatically, 0 by hand\\) in \\d+\\.\\d s\n  bank\\.core\\.twice  automatically\n").matches(report), report)
        assertTrue("[korrekt] ${report.trim()}" in c.info, c.info)
        // What the translator wrote and what Silicon said is where the option `work` points.
        val work = File(out, "viper-proved/viper")
        assertEquals(listOf("Gen.vpr", "attempts.txt", "checks.txt", "command.txt", "silicon.txt"), work.list()!!.sorted())
        assertEquals(listOf("  failed checks: none", "result: every function is proved; failed checks that stand: none"), File(work, "attempts.txt").readLines().drop(1))
        assertEquals("9\ttwice\$\$proof\t0\tCore.kt:7:5 ensures of twice\n", File(work, "checks.txt").readText())
    }

    @Test fun `a failed check is an error at its place in the Kotlin code`() {
        val c = compile("viper-failed", "set=fixed.claim=r == 3 * x")
        assertEquals(listOf("Core.kt:7:5" to "[korrekt] cannot prove in twice: ensures of twice\n  claim: r == 3 * x\n  no proof found: the claim may be false, or it needs a stronger contract or invariant"), c.errors)
        assertTrue(c.exit != ExitCode.OK && c.exit != ExitCode.INTERNAL_ERROR, "${c.exit}"); assertFalse(hasClasses("viper-failed"), "class files were written")
        assertEquals("", File(out, "viper-failed/report.txt").readText())
        // A claim that Silicon cannot read is a mistake of the translator, and the error is in the generated file.
        val broken = compile("viper-broken", "set=fixed.claim=r ==")
        assertEquals(1, broken.errors.size, broken.errors.toString()); assertEquals("Gen.vpr:10:5", broken.errors[0].first)
        assertTrue(broken.errors[0].second.startsWith("[korrekt] internal error: the generated Viper does not check: Parse error: "), broken.errors[0].second)
        assertFalse(hasClasses("viper-broken"), "class files were written")
    }

    @Test fun `the option viper names the tools`() {
        val empty = File(out, "viper-none/tools").apply { remove(this); mkdirs() }
        val c = compile("viper-named", "viper=$empty")
        assertEquals(listOf("" to "[korrekt] no Viper tools at $empty (backends/viperserver.jar is missing)"), c.errors); assertFalse(hasClasses("viper-named"), "class files were written")
        // It is an option of the plugin, so no setting can take its place.
        val set = compile("viper-set", "set=viper=$empty")
        assertTrue(set.errors.any { "'set' needs <key>=<value> with a key that is no option of the plugin itself" in it.second }, set.errors.toString())
        // Without it and without tools that were fetched, a build that may not download says what it misses.
        val offline = compile("viper-offline", "tools=$empty", "download=false", without = setOf("viper")).errors.single().second
        assertTrue(offline.startsWith("[korrekt] Viper 26.08 is not on this machine, and this build may not download it. Unpack the Viper tools of the release v.26.08 "), offline)
    }
}
