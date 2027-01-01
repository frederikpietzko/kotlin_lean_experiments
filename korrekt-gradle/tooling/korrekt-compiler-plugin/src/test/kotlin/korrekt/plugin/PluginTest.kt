package korrekt.plugin

import korrekt.lean.LEAN_VERSION
import korrekt.lean.checker.LeanRelease
import korrekt.pipeline.remove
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
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

internal val data = File(System.getProperty("korrekt.data"))
internal val out = File(System.getProperty("korrekt.work"))
private val leanHome = File(System.getenv("LEAN_HOME") ?: "${System.getProperty("user.home")}/.local/share/mise/installs/lean/$LEAN_VERSION")

internal class Compilation(val exit: ExitCode, val errors: List<String>, val info: String, val places: List<Pair<String, String>>) {
    /** Functions that an error message says could not be proved. */
    val unproved = errors.mapNotNull { Regex("cannot prove (?:in )?(\\w+)").find(it)?.groupValues?.get(1) }.toSet()
}

/** Compiles `src/test/data/<name>`, or [source], with the plugin, as Gradle would. */
internal fun compile(name: String, vararg options: String, plugin: Boolean = true, into: String = name, classpath: List<File> = emptyList(), source: File = File(data, name), without: Set<String> = emptySet(), more: K2JVMCompilerArguments.() -> Unit = {}): Compilation {
    val errors = mutableListOf<String>(); val info = StringBuilder(); val places = mutableListOf<Pair<String, String>>()
    val collector = object : MessageCollector {
        override fun clear() {}
        override fun hasErrors() = errors.isNotEmpty()
        override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
            if (severity.isError) { errors += message; places += "${location?.path?.substringAfterLast('/')}:${location?.line}" to message } else if (message.startsWith("[korrekt]")) info.appendLine(message)
        }
    }
    val base = mapOf("lean" to "$leanHome", "work" to "$out/$into/lean", "cache" to "$out/cache", "package" to "bank.core", "reuse" to "false")
    val given = options.map { it.substringBefore('=') to it.substringAfter('=') } // some options can be given several times
    val all = base.filterKeys { k -> k !in without && given.none { it.first == k } }.toList() + given
    val exit = K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
        freeArgs = listOf(source.path)
        destination = File(out, "$into/classes").apply { deleteRecursively() }.path
        this.classpath = (listOf(System.getProperty("korrekt.api")) + classpath).joinToString(File.pathSeparator)
        noStdlib = true; jvmTarget = "17"
        if (plugin) {
            pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray() // the plugin and its parts
            pluginOptions = all.map { (k, v) -> "plugin:$PLUGIN_ID:$k=$v" }.toTypedArray()
        }
        more()
    })
    return Compilation(exit, errors, info.toString(), places)
}

/** What is said here about a program is said by every backend: ViperPluginTest runs the same tests with the other one. */
open class PluginTest {
    /** The options that choose the backend. Without one it is Lean. */
    protected open val backend: List<String> = emptyList()
    private val lean get() = backend.isEmpty()
    private fun leanOnly() = assumeTrue(lean, "about Lean itself")
    private fun folder(name: String) = if (lean) name else "viper-$name"
    /** `compile` with the backend of this class, into a folder of its own. */
    private fun verify(name: String, vararg options: String, into: String = name, classpath: List<File> = emptyList(), source: File = File(data, name)) =
        compile(name, *backend.toTypedArray(), *options, into = folder(into), classpath = classpath, source = source)

    private fun accepted(name: String, vararg options: String) = dynamicTest(name) {
        val c = verify(name, *options)
        assertEquals(emptyList<String>(), c.errors); assertEquals(ExitCode.OK, c.exit)
        assertTrue("functions proved" in c.info, c.info)
    }

    /** Rejected, with an error containing each of [texts], and with proof errors in exactly the functions [unproved]. [counterexample]: what only Lean says, because it runs the program. */
    private fun rejected(name: String, vararg texts: String, counterexample: List<String> = emptyList(), unproved: Set<String> = emptySet(), options: List<String> = emptyList()) = dynamicTest(name) {
        val c = verify(name, *options.toTypedArray()); val all = c.errors.joinToString("\n")
        for (t in texts.toList() + if (lean) counterexample else emptyList()) assertTrue(t in all, "missing '$t' in:\n$all")
        assertEquals(unproved, c.unproved, all)
        assertTrue(c.exit != ExitCode.OK && c.exit != ExitCode.INTERNAL_ERROR, "${c.exit}")
        assertFalse(File(out, "${folder(name)}/classes").walk().any { it.extension == "class" }, "class files were written")
    }

    /** Every line with a comment `// ! text` is rejected with this text, and no other line is. */
    private fun rejectedLines(name: String, vararg options: String) = dynamicTest(name) { onlyMarkedLines(verify(name, *options), name, File(data, name).listFiles()!!.toList()) }
    private fun onlyMarkedLines(c: Compilation, name: String, files: List<File>) {
        val expected = files.flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if ("// ! " in l) "${f.name}:${i + 1}" to l.substringAfter("// ! ") else null } }
        assertTrue(expected.isNotEmpty())
        val wrong = expected.filter { (at, text) -> c.places.none { it.first == at && text in it.second } }.map { (at, text) -> "$at should be rejected with: $text\n     but got: ${c.places.filter { it.first == at }.map { it.second }}" } +
            c.places.filter { p -> expected.none { it.first == p.first } }.map { (at, text) -> "$at should be accepted, but got: $text" }
        assertEquals(emptyList<String>(), wrong, wrong.joinToString("\n"))
        assertFalse(File(out, "${folder(name)}/classes").walk().any { it.extension == "class" }, "class files were written")
    }

    @TestFactory fun `proves correct code`(): List<DynamicTest> = listOf(
        // Four functions of this core have a proof that somebody wrote in Lean. Silicon needs none for three of them.
        if (lean) accepted("core") else rejected("core", unproved = setOf("appendAssociative")), accepted("honest"), accepted("nulls"), accepted("noparams"), accepted("invariants"), accepted("members"), accepted("products"), accepted("ownership"), accepted("initcalls", "boundary=total"), accepted("boundary", "boundary=total"), accepted("values"), accepted("measure"))

    @TestFactory fun `proves code with lambdas`(): List<DynamicTest> = listOf(accepted("lambdas"), accepted("functions"), accepted("trusted", "boundary=total"), accepted("parallel"), accepted("readme", "boundary=total"))

    /** The same code has to give the same Lean every time, in every JVM: otherwise a result that is already there is not found again. So a loop writes about its objects in the order in which they appear, not in the order of their hash codes. */
    @Test fun `writes about the objects of a loop in the order in which they appear`() {
        leanOnly()
        val c = compile("frames")
        assertEquals(emptyList<String>(), c.errors); assertEquals(ExitCode.OK, c.exit)
        val gen = File(out, "frames/lean/Gen.lean").readText(); val objects = listOf("first", "second", "third", "fourth", "fifth", "sixth", "own")
        assertEquals(objects, Regex("let ([a-z]+)(_\\d+)?_before := ").findAll(gen).map { it.groupValues[1] }.toList())
        assertEquals(objects, Regex("\\(([a-z]+)(_\\d+)?\\.id = \\w+_before\\.id\\)").findAll(gen).map { it.groupValues[1] }.toList())
    }

    /** What a lambda captures counts as used where the lambda is, and a function value cannot change anything. */
    @TestFactory fun `rejects lambdas that would hide something`(): List<DynamicTest> =
        listOf(rejectedLines("lambdas2"), rejectedLines("lambdas3"), rejectedLines("lambdas4"), rejectedLines("lambdas5"), rejectedLines("lambdas6"), rejectedLines("functions2"), rejectedLines("functions3"), rejectedLines("functions4"), rejectedLines("functions5"), rejectedLines("functions6"), rejectedLines("functions7"), rejectedLines("trusted2", "boundary=total"))

    /** Everything that two threads could use at the same time, in the core and in the code around it. */
    @TestFactory fun `rejects data races`(): List<DynamicTest> = listOf(accepted("threads", "boundary=total"), accepted("portable", "boundary=total"),
        rejectedLines("threads2", "boundary=total"), rejectedLines("portable2", "boundary=total"),
        // The checks of the code around the core read no Java file, and a race in one was accepted. With a total boundary, the Viper backend takes no module that has one.
        if (lean) rejectedLines("portable3", "boundary=total") else rejected("portable3", "this module has a Java file, and its boundary is 'total'", options = listOf("boundary=total")),
        rejectedLines("parallel2"), rejectedLines("parallel3"), rejectedLines("parallel4"))

    /** An inline function is verified where it is used. One that nothing uses gets a warning. */
    @Test fun `warns about an inline function that nothing uses`() {
        val c = verify("unused")
        assertEquals(emptyList<String>(), c.errors); assertEquals(ExitCode.OK, c.exit)
        assertTrue("[korrekt] inline function never is never used in the core, so nothing in it has been verified" in c.info, c.info)
        assertFalse("inline function twice" in c.info, c.info)
    }

    /** Gradle starts the compiler also for a module without Kotlin files. Then there is nothing to verify, and nothing to complain about. */
    @Test fun `a module without files is done at once`() {
        val trace = File(out, "empty/trace.txt")
        val source = File(out, "empty/src").apply { mkdirs() }
        val c = compile("empty", "package=", "trace=$trace", source = source) { allowNoSourceFiles = true } // no package: the whole module is the core
        assertEquals(emptyList<String>(), c.errors); assertEquals(ExitCode.OK, c.exit)
        assertEquals(listOf("select/core"), trace.readLines().map { it.substringBefore(':') })
        // A package that was asked for has to be there.
        val named = compile("empty", into = "empty-package", source = source) { allowNoSourceFiles = true }
        assertEquals(listOf("[korrekt] package bank.core, configured for verification, has no source files in this compilation"), named.errors)
    }

    /** The code around the core in the same module is checked only if the boundary is total. Without that, the file full of mistakes from above compiles. */
    @Test fun `only a total boundary looks at the code around the core`() {
        val c = verify("threads2", into = "threads2-open")
        assertEquals(emptyList<String>(), c.errors); assertEquals(ExitCode.OK, c.exit)
    }

    /** The same with the core in one module and the code that uses it in another one, which only sees the class files of the core. */
    @TestFactory fun `rejects data races in other modules`(): List<DynamicTest> = listOf("threads" to "threads", "portable" to "portable", "threads2" to "threads2", "threads3" to "threads3", "portable2" to "portable").map { (app, core) -> dynamicTest(app) {
        val c = verify(core, if (core == "threads3") "boundary=open" else "boundary=total", into = "$app-core", source = File(data, "$core/Core.kt")); assertEquals(emptyList<String>(), c.errors)
        val file = File(data, "$app/App.kt"); val users = verify(app, "check=users", into = "$app-users", classpath = listOf(File(out, "${folder("$app-core")}/classes")), source = file)
        if (app == "threads" || app == "portable") { assertEquals(emptyList<String>(), users.errors); assertEquals(ExitCode.OK, users.exit) } else onlyMarkedLines(users, "$app-users", listOf(file))
    } }

    @TestFactory fun `rejects wrong code at the right place`(): List<DynamicTest> = listOf(
        rejected("bugs", "midpointNaive: overflow", "transferDouble: ensures", "mayLogIn: ensures", "divide: division", counterexample = listOf("counterexample (executed)"),
            unproved = setOf("midpointNaive", "transferDouble", "mayLogIn", "divide")),
        rejected("loops", "wrongInvariant: invariant", unproved = setOf("wrongInvariant", "spin")),
        rejected("invariants2", "flipped: init check of Range", "copied: init check of Range", "Sum (init): overflow", unproved = setOf("flipped", "copied", "Sum")),
        rejected("noparams2", "wrong: ensures", counterexample = listOf("counterexample (executed): no arguments -> returns 50"), unproved = setOf("wrong")),
        rejected("lambdas7", "branchEffect: ensures", counterexample = listOf("c = true -> returns 5"), unproved = setOf("branchEffect", "whenEffect", "afterReturn", "outer", "changesObject", "repeated", "safeCall", "once", "named", "halves", "combined")),
        rejected("shortcircuit", counterexample = listOf("counterexample (executed): no arguments -> returns 2"), unproved = setOf("wrong")),
        rejected("longcontract", "decide: ensures", counterexample = listOf("counterexample (executed): order = "), unproved = setOf("decide")),
        rejected("budget", "request: ensures", counterexample = listOf("returns"), unproved = setOf("request")),
        rejected("ownership10", "ensures of tooMuch", unproved = setOf("loopSets", "loopCalls", "callBorrows", "methodBorrows", "methodSwaps", "cursorMoves", "loopBorrows", "nullablePart", "lookedBefore", "borrowedThis", "loopSwaps", "tooMuch")),
        rejected("ownership8", "addsTwo: ensures", "init check of a at the end", counterexample = listOf("returns", "afterwards a = {"), unproved = setOf("addsTwo", "breaksInvariant", "swapped", "forgets", "returnsOld")),
        rejected("initcalls2", "init check of s at the end", counterexample = listOf("counterexample (executed)"), unproved = setOf("forgetsToCount", "losesTheRest")),
        rejected("values2", counterexample = listOf("b = true -> returns 1", "t = { value := 0, left := none, right := some"), unproved = setOf("wrongNot", "wrongLess", "wrongType", "wrongMirror", "wrongLight", "wrongMeasure")),
        rejected("nullchecks", "cutOff: null check", unproved = setOf("reassigned", "inOneBranch", "inLoop", "afterLoop", "cutOff", "setToNull", "wrongOne", "onlyOne", "wrongWay")),
        rejectedLines("measure2"),
        rejected("early", counterexample = listOf("x = some 0, n = 0 -> returns 0"), unproved = setOf("number", "numberType", "nested", "changes")),
        rejected("boundary2", "precondition its unverified callers", options = listOf("boundary=total")),
    )

    @Test fun `names the proofs that are not finished in time`() {
        leanOnly()
        val c = compile("core", "timeout=1", into = "timeout")
        assertTrue(c.exit != ExitCode.OK && c.errors.isNotEmpty() && c.errors.all { "the proof was not finished after 1 s" in it }, c.errors.joinToString("\n"))
        // Which ones are finished is known from this file, because Lean prints nothing before the end.
        compile("core", into = "finished")
        val lean = File(out, "finished/lean")
        assertEquals(Regex("theorem (\\S+\\.proof)").findAll(File(lean, "Auto.lean").readText()).map { it.groupValues[1] }.toSet(), File(lean, "done.txt").readLines().toSet())
    }

    /** Nobody has to install Lean. Fetching itself is tested with the pipeline: here is what the checker makes of it. */
    @Test fun `without a Lean that somebody named, the checker takes the one among the tools`() {
        leanOnly()
        // A cache of its own: with the compiled runtime of the other tests, nobody would ask the program below for its version.
        val tools = File(out, "tools"); val cache = File(out, "tools-cache")
        remove(tools); remove(cache); tools.mkdirs()
        val missing = compile("exchange", "tools=$tools", "cache=$cache", "download=false", into = "lean-missing", without = setOf("lean"))
        assertEquals(1, missing.errors.size, missing.errors.joinToString("\n"))
        assertTrue(missing.errors.single().startsWith("[korrekt] Lean $LEAN_VERSION is not on this machine, and this build may not download it. Install Lean $LEAN_VERSION, for example with "), missing.errors.single())
        // What is among the tools is what the checker runs. It is not Lean here, and never a link to the real one: a test that
        // cleaned up with `deleteRecursively` went through such a link and emptied the Lean installation of the machine.
        val fetched = File(tools, LeanRelease.name)
        File(fetched, "bin/lean").apply { parentFile.mkdirs(); writeText("#!/bin/sh\necho 'Lean (version 0.0.0, a test)'\n"); setExecutable(true) }
        val used = compile("exchange", "tools=$tools", "cache=$cache", "download=false", into = "lean-fetched", without = setOf("lean"))
        assertEquals(listOf("[korrekt] korrekt needs Lean $LEAN_VERSION, but $fetched has: Lean (version 0.0.0, a test)"), used.errors)
        // A directory that somebody named is never replaced by another one.
        val wrong = compile("exchange", "lean=$tools", "tools=$tools", "cache=$cache", into = "lean-wrong")
        assertEquals(listOf("[korrekt] no Lean installation at $tools (bin/lean is missing)"), wrong.errors)
    }

    /** Names that would silently change their meaning in Lean. */
    @TestFactory fun `is not confused by names`(): List<DynamicTest> = listOf(rejected("capture", unproved = setOf("pick")), rejected("capture2", unproved = setOf("next")), accepted("capture3"))

    @TestFactory fun `rejects proofs that cheat`(): List<DynamicTest> = if (!lean) (1..5).map { rejected("cheat$it", unproved = setOf("twice")) } /* nobody reads the proofs */ else listOf(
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
        listOf(rejectedLines("ownership2"), rejectedLines("ownership3"), rejectedLines("ownership4"), rejectedLines("ownership5", "boundary=total"), rejectedLines("ownership6", "boundary=total"), rejectedLines("ownership7"), rejectedLines("initcalls3"), rejectedLines("ownership9"), rejectedLines("classes"), rejectedLines("breaks"))

    @Test fun `removes contracts from the bytecode`() {
        assertEquals(ExitCode.OK, verify("core", "verify=false", into = "erased").exit)
        val classes = File(out, "${folder("erased")}/classes").walk().filter { it.extension == "class" }.toList()
        assertTrue(classes.isNotEmpty())
        assertTrue(classes.none { "korrekt/ContractsKt" in it.readText(Charsets.ISO_8859_1) })
    }

    /** The compiled functions and the generated Lean, run on the same boundary and random inputs. */
    @Test fun `translation agrees with the JVM`() {
        leanOnly()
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
    @Test fun `null checks behave in Lean as on the JVM`() = objectsAsOnTheJvm("diffnulls")

    @Test fun `lambdas behave in Lean as on the JVM`() = objectsAsOnTheJvm("difflambdas")
    @Test fun `returns out of lambdas behave in Lean as on the JVM`() = objectsAsOnTheJvm("diffreturns")
    @Test fun `function values behave in Lean as on the JVM`() = objectsAsOnTheJvm("difffunctions")
    @Test fun `parallel halves behave in Lean as on the JVM`() = objectsAsOnTheJvm("diffparallel")
    /** Lean calculates the first half before the second one. If the other order gives the same results, none of the halves influences the other one. */
    @Test fun `the order of parallel halves makes no difference`() {
        leanOnly()
        assertEquals(emptyList<String>(), compile("swapped", plugin = false).errors)
        objectsAsOnTheJvm("diffparallel", first = listOf(File(out, "swapped/classes")))
    }

    /** What a function from the outside throws may leave a half changed object behind. Nobody gets that. */
    @Test fun `closes an object after a broken promise`() {
        verify("promises", "boundary=total").let { assertEquals(emptyList<String>(), it.errors) }
        val classes = File(out, "${folder("promises")}/classes"); val caller = folder("promisesmain")
        assertEquals(emptyList<String>(), compile("promisesmain", plugin = false, into = caller, classpath = listOf(classes)).errors)
        assertEquals("""
            |works: 4
            |own exception: Mine
            |still usable: 6
            |broken promise: BrokenPromise <- Mine
            |not usable: IllegalStateException <- BrokenPromise <- Mine
            |not even for looking: IllegalStateException <- BrokenPromise <- Mine
            |function: BrokenPromise <- Mine
            |through another function: BrokenPromise <- Mine
            |in a contract: 1
            |inline: 4
            |halves: BrokenPromise <- Mine
            |endless: BrokenPromise <- StackOverflowError""".trimMargin(), java(listOf(classes, File(out, "$caller/classes"))).joinToString("\n"))
    }

    /** [first]: classes that replace those with the same name. */
    private fun objectsAsOnTheJvm(name: String, first: List<File> = emptyList()) {
        leanOnly()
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
        val (j, l) = both(name, main, lean, first)
        assertTrue(names.size > 50); assertEquals(names.size * numbers.size * numbers.size, j.size)
        assertEquals(j, l)
    }

    /** What the program [main] prints with the compiled functions, and [lean] with the generated ones. */
    private fun both(name: String, main: File, lean: File, first: List<File> = emptyList()): Pair<List<String>, List<String>> {
        compile("noparams", into = "runtime") // makes sure that the Lean runtime is compiled
        compile(name, "verify=false").let { assertEquals(ExitCode.OK, it.exit, it.errors.joinToString("\n")) }
        val classes = File(out, "$name/classes"); val caller = "$name-main"
        assertEquals(emptyList<String>(), compile(caller, plugin = false, classpath = listOf(classes), source = main).errors)
        val jvm = java(first + listOf(classes, File(out, "$caller/classes")))
        val work = File(out, "$name/lean"); val runtime = File(out, "cache").listFiles { f -> f.isDirectory && f.name.startsWith("runtime-") }!!.maxBy { it.lastModified() }
        val path = mapOf("LEAN_PATH" to "$work${File.pathSeparator}$runtime")
        run(listOf("$leanHome/bin/lean", "-R", "$work", "-o", "$work/Gen.olean", "$work/Gen.lean"), path)
        return jvm to run(listOf("$leanHome/bin/lean", "--run", "$lean"), path)
    }

    private fun java(classes: List<File>): List<String> = run(listOf("${System.getProperty("java.home")}/bin/java", "-cp", (classes.map { it.path } + System.getProperty("korrekt.api")).joinToString(File.pathSeparator), "difftest.MainKt"))

    private fun run(command: List<String>, env: Map<String, String> = emptyMap()): List<String> {
        val p = ProcessBuilder(command).redirectErrorStream(true).apply { environment() += env }.start(); p.outputStream.close()
        val lines = p.inputStream.bufferedReader().readLines()
        assertEquals(0, p.waitFor(), lines.takeLast(20).joinToString("\n"))
        return lines
    }
}
