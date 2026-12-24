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

private class Compilation(val exit: ExitCode, val errors: List<String>, val info: String, val places: List<Pair<String, String>>) {
    /** Functions that an error message says could not be proved. */
    val unproved = errors.mapNotNull { Regex("cannot prove (?:in )?(\\w+)").find(it)?.groupValues?.get(1) }.toSet()
}

/** Compiles `src/test/data/<name>`, or [source], with the plugin, as Gradle would. */
private fun compile(name: String, vararg options: String, plugin: Boolean = true, into: String = name, classpath: List<File> = emptyList(), source: File = File(data, name)): Compilation {
    val errors = mutableListOf<String>(); val info = StringBuilder(); val places = mutableListOf<Pair<String, String>>()
    val collector = object : MessageCollector {
        override fun clear() {}
        override fun hasErrors() = errors.isNotEmpty()
        override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
            if (severity.isError) { errors += message; places += "${location?.path?.substringAfterLast('/')}:${location?.line}" to message } else if (message.startsWith("[korrekt]")) info.appendLine(message)
        }
    }
    val base = mapOf("lean" to "$leanHome", "work" to "$out/$into/lean", "cache" to "$out/cache", "package" to "bank.core", "reuse" to "false")
    val all = base + options.associate { it.substringBefore('=') to it.substringAfter('=') }
    val exit = K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
        freeArgs = listOf(source.path)
        destination = File(out, "$into/classes").apply { deleteRecursively() }.path
        this.classpath = (listOf(System.getProperty("korrekt.api")) + classpath).joinToString(File.pathSeparator)
        noStdlib = true; jvmTarget = "17"
        if (plugin) {
            pluginClasspaths = arrayOf(System.getProperty("korrekt.jar"))
            pluginOptions = all.map { (k, v) -> "plugin:$PLUGIN_ID:$k=$v" }.toTypedArray()
        }
    })
    return Compilation(exit, errors, info.toString(), places)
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

    /** Every line with a comment `// ! text` is rejected with this text, and no other line is. */
    private fun rejectedLines(name: String, vararg options: String) = dynamicTest(name) {
        val c = compile(name, *options)
        val expected = File(data, name).listFiles()!!.flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if ("// ! " in l) "${f.name}:${i + 1}" to l.substringAfter("// ! ") else null } }
        assertTrue(expected.isNotEmpty())
        val wrong = expected.filter { (at, text) -> c.places.none { it.first == at && text in it.second } }.map { (at, text) -> "$at should be rejected with: $text\n     but got: ${c.places.filter { it.first == at }.map { it.second }}" } +
            c.places.filter { p -> expected.none { it.first == p.first } }.map { (at, text) -> "$at should be accepted, but got: $text" }
        assertEquals(emptyList<String>(), wrong, wrong.joinToString("\n"))
        assertFalse(File(out, "$name/classes").walk().any { it.extension == "class" }, "class files were written")
    }

    @TestFactory fun `proves correct code`(): List<DynamicTest> = listOf(accepted("core"), accepted("honest"), accepted("nulls"), accepted("noparams"), accepted("invariants"), accepted("members"), accepted("products"), accepted("ownership"), accepted("initcalls", "boundary=total"), accepted("boundary", "boundary=total"))

    @TestFactory fun `rejects wrong code at the right place`(): List<DynamicTest> = listOf(
        rejected("bugs", "midpointNaive: overflow", "transferDouble: ensures", "mayLogIn: ensures", "divide: division", "counterexample (executed)",
            unproved = setOf("midpointNaive", "transferDouble", "mayLogIn", "divide")),
        rejected("loops", "wrongInvariant: invariant", unproved = setOf("wrongInvariant", "spin")),
        rejected("invariants2", "flipped: init check of Range", "copied: init check of Range", "Sum (init): overflow", unproved = setOf("flipped", "copied", "Sum")),
        rejected("noparams2", "wrong: ensures", unproved = setOf("wrong")),
        rejected("longcontract", "decide: ensures", "counterexample (executed): order = ", unproved = setOf("decide")),
        rejected("budget", "request: ensures", "returns", unproved = setOf("request")),
        rejected("ownership10", "ensures of tooMuch", unproved = setOf("loopSets", "loopCalls", "callBorrows", "methodBorrows", "methodSwaps", "cursorMoves", "loopBorrows", "nullablePart", "lookedBefore", "borrowedThis", "loopSwaps", "tooMuch")),
        rejected("ownership8", "addsTwo: ensures", "returns", "init check of a at the end", "afterwards a = {", unproved = setOf("addsTwo", "breaksInvariant", "swapped", "forgets", "returnsOld")),
        rejected("initcalls2", "init check of s at the end", "counterexample (executed)", unproved = setOf("forgetsToCount", "losesTheRest")),
        rejected("boundary2", "precondition its unverified callers", options = listOf("boundary=total")),
    )

    /** Names that would silently change their meaning in Lean. */
    @TestFactory fun `is not confused by names`(): List<DynamicTest> = listOf(rejected("capture", unproved = setOf("pick")), rejected("capture2", unproved = setOf("next")), accepted("capture3"))

    @TestFactory fun `rejects proofs that cheat`(): List<DynamicTest> = listOf(
        rejected("cheat1", "declaration uses `sorry`"), rejected("cheat2", "Illegal axiom detected: 'trust_me'"), rejected("cheat3", "final check failed"),
        rejected("cheat4", "Illegal axiom detected: 'trust_me'"), rejected("cheat5", "kernel rejected the solution"),
    )

    @TestFactory fun `rejects code outside the subset`(): List<DynamicTest> = listOf(
        rejected("subset", "Plain: core types", "Base: core types"),
        rejected("subset2", "IrTryImpl", "'as' casts", "kotlin.io.println", "noMeasure needs a 'decreases"),
        rejected("subset3", "top-level property counter", "a second function named same"),
    )

    /** Objects have an identity in Kotlin, but not in Lean: a second reference to something that changes would make proofs worthless. */
    @TestFactory fun `rejects a second reference to a mutable object`(): List<DynamicTest> =
        listOf(rejectedLines("ownership2"), rejectedLines("ownership3"), rejectedLines("ownership4"), rejectedLines("ownership5", "boundary=total"), rejectedLines("ownership6", "boundary=total"), rejectedLines("ownership7"), rejectedLines("initcalls3"), rejectedLines("ownership9"), rejectedLines("classes"))

    @Test fun `removes contracts from the bytecode`() {
        assertEquals(ExitCode.OK, compile("core", "verify=false", into = "erased").exit)
        val classes = File(out, "erased/classes").walk().filter { it.extension == "class" }.toList()
        assertTrue(classes.isNotEmpty())
        assertTrue(classes.none { "korrekt/ContractsKt" in it.readText(Charsets.ISO_8859_1) })
    }

    /** The compiled functions and the generated Lean, run on the same boundary and random inputs. */
    @Test fun `translation agrees with the JVM`() {
        val (jvm, lean) = both("diff", File(data, "diffmain"), File(data, "Diff.lean"))
        assertEquals(61_852, jvm.size); assertEquals(jvm.size, lean.size)
        var wraps = 0
        for ((j, l) in jvm.zip(lean)) if (j != l) {
            // The one intended difference: where the JVM wraps around, the model reports an overflow.
            assertEquals(j.substringBeforeLast(' ') + " !overflow", l, "JVM: $j"); wraps++
        }
        assertEquals(1_021, wraps)
    }

    /** Two references to one object would make the JVM and Lean disagree. If the ownership check allowed that somewhere, some of these programs should show it. */
    @Test fun `mutable objects behave in Lean as on the JVM`() = objectsAsOnTheJvm("diffobjects")
    @Test fun `borrowed objects behave in Lean as on the JVM`() = objectsAsOnTheJvm("diffborrows")

    private fun objectsAsOnTheJvm(name: String) {
        val names = Regex("fun (w\\d+)\\(").findAll(File(data, "$name/Objects.kt").readText()).map { it.groupValues[1] }.toList()
        val numbers = listOf(-7, -2, 0, 1, 2, 3, 4, 5, 6, 9, 12, 18)
        val main = File(out, "generated/$name").apply { mkdirs() }
        File(main, "Main.kt").writeText("""
            |package difftest
            |import bank.core.*
            |fun run(n: String, f: (Int, Int) -> Int) { for (a in listOf(${numbers.joinToString()})) for (b in listOf(${numbers.joinToString()})) println("${'$'}n ${'$'}a ${'$'}b " + try { f(a, b).toString() } catch (e: NullPointerException) { "!nullPointer" }) }
            |fun main() {
            |${names.joinToString("\n") { "  run(\"$it\", ::$it)" }}
            |}""".trimMargin())
        val lean = File(out, "generated/$name.lean").apply { writeText("""
            |import Gen
            |def out (x : Kt.K Int32) : String := match x with | none => "!diverges" | some (.error e) => "!" ++ ((toString (repr e)).splitOn ".").getLast! | some (.ok v) => toString v.toInt
            |def xs : List Int := $numbers
            |def run (n : String) (f : Int32 → Int32 → Kt.K Int32) : IO Unit := do
            |  for a in xs do for b in xs do IO.println s!"{n} {a} {b} {out (f (Int32.ofInt a) (Int32.ofInt b))}"
            |def main : IO Unit := do
            |${names.joinToString("\n") { "  run \"$it\" bank.core.$it" }}
            |""".trimMargin()) }
        val (j, l) = both(name, main, lean)
        assertEquals(names.size * numbers.size * numbers.size, j.size)
        assertEquals(j, l)
    }

    /** What the program [main] prints with the compiled functions, and [lean] with the generated ones. */
    private fun both(name: String, main: File, lean: File): Pair<List<String>, List<String>> {
        compile("noparams", into = "runtime") // makes sure that the Lean runtime is compiled
        compile(name, "verify=false").let { assertEquals(ExitCode.OK, it.exit, it.errors.joinToString("\n")) }
        val classes = File(out, "$name/classes"); val caller = "$name-main"
        assertEquals(emptyList<String>(), compile(caller, plugin = false, classpath = listOf(classes), source = main).errors)
        val libraries = System.getProperty("korrekt.api").split(File.pathSeparator)
        val jvm = run(listOf("${System.getProperty("java.home")}/bin/java", "-cp", (listOf("$classes", "$out/$caller/classes") + libraries).joinToString(File.pathSeparator), "difftest.MainKt"))
        val work = File(out, "$name/lean"); val runtime = File(out, "cache").listFiles { f -> f.isDirectory && f.name.startsWith("runtime-") }!!.maxBy { it.lastModified() }
        val path = mapOf("LEAN_PATH" to "$work${File.pathSeparator}$runtime")
        run(listOf("$leanHome/bin/lean", "-R", "$work", "-o", "$work/Gen.olean", "$work/Gen.lean"), path)
        return jvm to run(listOf("$leanHome/bin/lean", "--run", "$lean"), path)
    }

    private fun run(command: List<String>, env: Map<String, String> = emptyMap()): List<String> {
        val p = ProcessBuilder(command).redirectErrorStream(true).apply { environment() += env }.start(); p.outputStream.close()
        val lines = p.inputStream.bufferedReader().readLines()
        assertEquals(0, p.waitFor(), lines.takeLast(20).joinToString("\n"))
        return lines
    }
}
