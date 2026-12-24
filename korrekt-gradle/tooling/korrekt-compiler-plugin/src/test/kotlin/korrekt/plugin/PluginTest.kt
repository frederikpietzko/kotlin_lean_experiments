package korrekt.plugin

import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

private val data = File(System.getProperty("korrekt.data"))
private val out = File(System.getProperty("korrekt.work"))
private val leanHome = File(System.getenv("LEAN_HOME") ?: "${System.getProperty("user.home")}/.local/share/mise/installs/lean/$LEAN_VERSION")

private class Compilation(val exit: ExitCode, val errors: List<String>, val info: String) {
    /** Functions that an error message says could not be proved. */
    val unproved = errors.mapNotNull { Regex("cannot prove (?:in )?(\\w+)").find(it)?.groupValues?.get(1) }.toSet()
}

/** Compiles `src/test/data/<name>` with the plugin, as Gradle would. */
private fun compile(name: String, vararg options: String, plugin: Boolean = true, into: String = name, classpath: List<File> = emptyList()): Compilation {
    val errors = mutableListOf<String>(); val info = StringBuilder()
    val collector = object : MessageCollector {
        override fun clear() {}
        override fun hasErrors() = errors.isNotEmpty()
        override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
            if (severity.isError) errors += message else if (message.startsWith("[korrekt]")) info.appendLine(message)
        }
    }
    val base = mapOf("lean" to "$leanHome", "work" to "$out/$into/lean", "cache" to "$out/cache", "package" to "bank.core", "reuse" to "false")
    val all = base + options.associate { it.substringBefore('=') to it.substringAfter('=') }
    val exit = K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
        freeArgs = listOf(File(data, name).path)
        destination = File(out, "$into/classes").apply { deleteRecursively() }.path
        this.classpath = (listOf(System.getProperty("korrekt.api")) + classpath).joinToString(File.pathSeparator)
        noStdlib = true; jvmTarget = "17"
        if (plugin) {
            pluginClasspaths = arrayOf(System.getProperty("korrekt.jar"))
            pluginOptions = all.map { (k, v) -> "plugin:$PLUGIN_ID:$k=$v" }.toTypedArray()
        }
    })
    return Compilation(exit, errors, info.toString())
}

class PluginTest {
    private fun accepted(name: String, vararg options: String) = dynamicTest(name) {
        val c = compile(name, *options)
        assertEquals(emptyList<String>(), c.errors); assertEquals(ExitCode.OK, c.exit)
        assertTrue("functions proved" in c.info, c.info)
    }

    /** Rejected, with an error containing each of [texts], and with proof errors in exactly the functions [unproved]. */
    private fun rejected(name: String, vararg texts: String, unproved: Set<String> = emptySet(), options: List<String> = emptyList()) = dynamicTest(name) {
        val c = compile(name, *options.toTypedArray()); val all = c.errors.joinToString("\n")
        for (t in texts) assertTrue(t in all, "missing '$t' in:\n$all")
        assertEquals(unproved, c.unproved, all)
        assertTrue(c.exit != ExitCode.OK && c.exit != ExitCode.INTERNAL_ERROR, "${c.exit}")
        assertFalse(File(out, "$name/classes").walk().any { it.extension == "class" }, "class files were written")
    }

    @TestFactory fun `proves correct code`(): List<DynamicTest> = listOf(accepted("core"), accepted("honest"), accepted("nulls"), accepted("noparams"), accepted("invariants"), accepted("members"), accepted("products"), accepted("boundary", "boundary=total"))

    @TestFactory fun `rejects wrong code at the right place`(): List<DynamicTest> = listOf(
        rejected("bugs", "midpointNaive: overflow", "transferDouble: ensures", "mayLogIn: ensures", "divide: division", "counterexample (executed)",
            unproved = setOf("midpointNaive", "transferDouble", "mayLogIn", "divide")),
        rejected("loops", "wrongInvariant: invariant", unproved = setOf("wrongInvariant", "spin")),
        rejected("invariants2", "flipped: init check of Range", "copied: init check of Range", "Sum (init): overflow", unproved = setOf("flipped", "copied", "Sum")),
        rejected("noparams2", "wrong: ensures", unproved = setOf("wrong")),
        rejected("longcontract", "decide: ensures", "counterexample (executed): order = ", unproved = setOf("decide")),
        rejected("budget", "request: ensures", "returns", unproved = setOf("request")),
        rejected("boundary2", "precondition its unverified callers", options = listOf("boundary=total")),
    )

    /** Names that would silently change their meaning in Lean. */
    @TestFactory fun `is not confused by names`(): List<DynamicTest> = listOf(rejected("capture", unproved = setOf("pick")), rejected("capture2", unproved = setOf("next")), accepted("capture3"))

    @TestFactory fun `rejects proofs that cheat`(): List<DynamicTest> = listOf(
        rejected("cheat1", "declaration uses `sorry`"), rejected("cheat2", "Illegal axiom detected: 'trust_me'"), rejected("cheat3", "final check failed"),
        rejected("cheat4", "Illegal axiom detected: 'trust_me'"), rejected("cheat5", "kernel rejected the solution"),
    )

    @TestFactory fun `rejects code outside the subset`(): List<DynamicTest> = listOf(
        rejected("subset", "found 'var n'", "Plain: core types", "Base: core types"),
        rejected("subset2", "IrTryImpl", "'as' casts", "kotlin.io.println", "noMeasure needs a 'decreases"),
        rejected("subset3", "top-level property counter", "a second function named same"),
    )

    @Test fun `removes contracts from the bytecode`() {
        assertEquals(ExitCode.OK, compile("core", "verify=false", into = "erased").exit)
        val classes = File(out, "erased/classes").walk().filter { it.extension == "class" }.toList()
        assertTrue(classes.isNotEmpty())
        assertTrue(classes.none { "korrekt/ContractsKt" in it.readText(Charsets.ISO_8859_1) })
    }

    /** The compiled functions and the generated Lean, run on the same boundary and random inputs. */
    @Test fun `translation agrees with the JVM`() {
        compile("noparams", into = "runtime") // makes sure that the Lean runtime is compiled
        assertEquals(ExitCode.OK, compile("diff", "verify=false").exit)
        val classes = File(out, "diff/classes")
        assertEquals(emptyList<String>(), compile("diffmain", plugin = false, classpath = listOf(classes)).errors)
        val libraries = System.getProperty("korrekt.api").split(File.pathSeparator)
        val jvm = run(listOf("${System.getProperty("java.home")}/bin/java", "-cp", (listOf("$classes", "$out/diffmain/classes") + libraries).joinToString(File.pathSeparator), "difftest.MainKt"))

        val work = File(out, "diff/lean"); val runtime = File(out, "cache").listFiles { f -> f.isDirectory && f.name.startsWith("runtime-") }!!.maxBy { it.lastModified() }
        val path = mapOf("LEAN_PATH" to "$work${File.pathSeparator}$runtime")
        run(listOf("$leanHome/bin/lean", "-R", "$work", "-o", "$work/Gen.olean", "$work/Gen.lean"), path)
        val lean = run(listOf("$leanHome/bin/lean", "--run", "$data/Diff.lean"), path)

        assertEquals(61_852, jvm.size); assertEquals(jvm.size, lean.size)
        var wraps = 0
        for ((j, l) in jvm.zip(lean)) if (j != l) {
            // The one intended difference: where the JVM wraps around, the model reports an overflow.
            assertEquals(j.substringBeforeLast(' ') + " !overflow", l, "JVM: $j"); wraps++
        }
        assertEquals(1_021, wraps)
    }

    private fun run(command: List<String>, env: Map<String, String> = emptyMap()): List<String> {
        val p = ProcessBuilder(command).redirectErrorStream(true).apply { environment() += env }.start(); p.outputStream.close()
        val lines = p.inputStream.bufferedReader().readLines()
        assertEquals(0, p.waitFor(), lines.takeLast(20).joinToString("\n"))
        return lines
    }
}
