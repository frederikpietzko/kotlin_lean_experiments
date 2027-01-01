package korrekt.plugin

import korrekt.lean.LeanProblem
import korrekt.pipeline.Check
import korrekt.pipeline.Checker
import korrekt.pipeline.Misconfigured
import korrekt.pipeline.Problem
import korrekt.pipeline.Run
import korrekt.pipeline.Settings
import korrekt.pipeline.Verdict
import org.jetbrains.kotlin.cli.common.ExitCode
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * The parts of the pipeline can be exchanged: translators, checkers, checks, and the list of steps itself. The parts that are put in here
 * are in Fakes.kt. Every test compiles the same small core, `data/exchange`. Several translators or checkers are several options: on a
 * command line, the compiler cuts the value of an option at each comma.
 */
class ExchangeTest {
    /** Every compilation starts in an empty directory, so that no test sees what an earlier run of the tests left there. */
    private fun build(into: String, vararg options: String): Compilation {
        File(out, "exchange-$into").deleteRecursively()
        return compile("exchange", *options, into = "exchange-$into")
    }
    private fun work(into: String) = File(out, "exchange-$into/lean")
    private fun hasClasses(into: String) = File(out, "exchange-$into/classes").walk().any { it.extension == "class" }
    private fun accepted(into: String, vararg options: String): Compilation = build(into, *options).also {
        assertEquals(emptyList<String>(), it.errors); assertEquals(ExitCode.OK, it.exit); assertTrue(hasClasses(into), "no class files")
    }
    private fun rejected(into: String, vararg options: String, with: String): Compilation = build(into, *options).also {
        assertEquals(listOf("[korrekt] $with"), it.errors)
        assertTrue(it.exit != ExitCode.OK && it.exit != ExitCode.INTERNAL_ERROR, "${it.exit}"); assertFalse(hasClasses(into), "class files were written")
    }
    /** The list of steps that a compilation with these options runs, as the extension in Fakes.kt writes it down. */
    private fun described(into: String, vararg options: String): String {
        val file = File(out, "exchange-$into/pipeline.txt")
        val c = build(into, *options, "set=describe=$file")
        assertTrue(file.exists(), "nothing was written: ${c.errors}"); return file.readText()
    }

    /** The order of the steps is what decides which mistake of a program is reported first. A change of it should be seen here. */
    @Test fun `the standard pipeline`() {
        assertEquals("""
            select: core -> core
            subset: structure, lean declarations, no todo
            lower: lambdas -> lowered core
            types: lean types
            ownership: ownership -> ownership, init cycles
            plan: plan -> program
            translate: lean translation -> problems
            restore: original code
            threads: portable
            prove: lean proof (concurrent) -> reports
            report: report
            code: erase contracts, broken promises, facts
        """.trimIndent() + "\n", described("steps"))
        assertEquals("""
            select: core -> core
            subset: structure, lean declarations, no todo
            lower: lambdas -> lowered core
            types: lean types
            ownership: ownership -> ownership, boundary, init cycles
            plan: plan -> program
            translate: lean translation -> problems
            restore: original code
            threads: portable, outside
            prove: no proof -> reports
            report: report
            code: erase contracts, broken promises, facts
        """.trimIndent() + "\n", described("steps-total", "boundary=total", "verify=false"))
        assertEquals("threads: portable, outside\nreport: report\n", described("steps-users", "check=users"))
    }

    @Test fun `another translator comes with its checker`() {
        val c = accepted("names", "translator=names")
        assertTrue("[korrekt] 3 names are short enough" in c.info, c.info)
        assertEquals("fourTimes\ntodoHalf\ntwice", File(work("names"), "names.txt").readText())
        assertFalse(File(work("names"), "Gen.lean").exists(), "the Lean translator ran")
        rejected("names-short", "translator=names", "set=names.max=8", with = "the name fourTimes is too long")
    }

    @Test fun `several translators are checked each by its own checker`() {
        val c = accepted("two", "translator=lean", "translator=names")
        assertTrue("[korrekt] 3 functions proved" in c.info && c.info.trim().endsWith("3 names are short enough"), c.info)
        assertTrue(File(work("two"), "lean-lean/Auto.lean").exists()); assertEquals("fourTimes\ntodoHalf\ntwice", File(work("two"), "names-names/names.txt").readText())
        assertFalse(File(work("two"), "Gen.lean").exists(), "two checkers shared a directory")
        // Every one has to accept: Lean proves the functions here, and the build fails all the same.
        val one = build("two-short", "translator=lean", "translator=names", "set=names.max=5")
        assertEquals(listOf("[korrekt] the name fourTimes is too long", "[korrekt] the name todoHalf is too long"), one.errors); assertFalse(hasClasses("two-short"))
    }

    @Test fun `several checkers decide one problem, and every one has to accept`() {
        val c = accepted("count", "checker=count", "checker=lean")
        assertTrue(c.info.trim().startsWith("[korrekt] 3 claims counted\n3 functions proved (3 automatically, 0 by hand)"), c.info)
        assertEquals("3", File(work("count"), "count-lean/count.txt").readText()); assertTrue(File(work("count"), "lean-lean/Check.lean").exists())
        rejected("no", "checker=lean", "checker=no", with = "I do not believe it")
        rejected("silent", "checker=silent", with = "the checker 'silent' did not accept the claims, and did not say why")
        // Without Lean nothing is proved, but the build is as fast as the other checker.
        assertTrue("[korrekt] 3 claims counted" in accepted("count-only", "checker=count", "lean=none").info)
    }

    @Test fun `without verification every translator writes its problem`() {
        val c = accepted("unverified", "translator=lean", "translator=names", "verify=false")
        assertTrue("[korrekt] NOT VERIFIED: verification is switched off (3 functions)" in c.info, c.info)
        assertTrue(File(work("unverified"), "lean/Gen.lean").exists()); assertTrue(File(work("unverified"), "names/names.txt").exists())
    }

    @Test fun `parts that do not fit together are an error before anything runs`() {
        rejected("unknown", "translator=rocq", with = "there is no translator 'rocq'; on the class path of the plugin are: fixed, lean, names, nothing, viper")
        rejected("unknown2", "checker=z3", with = "there is no checker 'z3'; on the class path of the plugin are: count, lean, names, no, silent, viper")
        rejected("unread", "translator=names", "checker=lean", with = "the translator 'names' writes names problems, and the checker 'lean' does not read them")
        rejected("unread2", "checker=names", with = "the translator 'lean' writes lean problems, and the checker 'names' does not read them")
        rejected("unused", "translator=names", "checker=names", "checker=lean", with = "the checker 'lean' reads lean problems, and no translator writes them")
        assertFalse(work("unknown").exists(), "something ran")
    }

    @Test fun `a translator that writes nothing does not pass`() {
        rejected("nothing", "translator=nothing", with = "the translator 'nothing' wrote no problem, and did not say why")
    }

    /** The same without a compiler: what is found on the class path is given by hand. */
    @Test fun `parts that are found have to fit as well`() {
        fun checker(name: String, format: String = LeanProblem.FORMAT) = object : Checker {
            override val name = name
            override val format = format
            override fun check(problem: Problem, work: File, run: Run) = Verdict(true)
        }
        fun pipeline(vararg options: Pair<String, String>, translators: List<korrekt.frontend.Translator> = listOf(korrekt.lean.translator.LeanTranslator()), checkers: List<Checker> = emptyList(), checks: List<Check> = emptyList()) =
            standardPipeline(Settings(mapOf(*options)), Parts(translators, checkers, checks, emptyList()))
        fun wrong(body: () -> Unit) = assertThrows(Misconfigured::class.java) { body() }.message

        assertEquals("the translator 'lean' writes lean problems, and there is no checker for them on the class path of the plugin", wrong { pipeline() })
        assertEquals("the translator 'lean' writes lean problems, and there is no checker for them on the class path of the plugin", wrong { pipeline(checkers = listOf(checker("z3", "smt"))) })
        assertEquals("several checkers read the lean problems of the translator 'lean': a, b; say which ones with the option 'checker'", wrong { pipeline(checkers = listOf(checker("a"), checker("b"))) })
        assertTrue(wrong { pipeline("checker" to "a", checkers = listOf(checker("a"), checker("a"))) }!!.startsWith("two checkers are called 'a': "))
        assertTrue(wrong { pipeline("translator" to "names", translators = listOf(NamesTranslator(), NamesTranslator())) }!!.startsWith("two translators are called 'names': "))
        assertEquals("there is no translator 'lean'; on the class path of the plugin is none", wrong { pipeline(translators = emptyList()) })
        // The checker that is called like the translator belongs to it, and one checker alone is the one.
        assertTrue("prove: lean proof" in pipeline(checkers = listOf(checker("other"), checker("lean"))).describe())
        assertTrue("prove: other proof" in pipeline(checkers = listOf(checker("other"), checker("z3", "smt"))).describe())
        // Without verification nobody asks for a checker, and a module without a core has no translator.
        assertTrue("prove: no proof" in pipeline("verify" to "false").describe())
        assertEquals("threads: portable, outside\nreport: report", pipeline("check" to "users", "translator" to "viper").describe())

        val late = object : Check {
            override val name = "late"
            override val stage = "afterwards"
            override fun run(run: Run) {}
        }
        assertEquals("the check 'late' wants to run in a stage 'afterwards'; the stages are: select, subset, lower, types, ownership, plan, translate, restore, threads, prove, report, code", wrong { pipeline(checkers = listOf(checker("lean")), checks = listOf(late)) })
    }

    @Test fun `a check of one's own runs in its stage`() {
        val c = build("todo", "set=todo=forbidden")
        assertEquals(listOf("Core.kt:11" to "[korrekt] todoHalf is not done"), c.places); assertFalse(hasClasses("todo"))
        assertFalse(work("todo").exists(), "the stages after the check ran")
        accepted("todo-allowed", "set=todo=allowed")
    }

    @Test fun `an extension changes the list of steps`() {
        val trace = File(out, "exchange-skip/trace.txt")
        accepted("skip", "set=skip=init cycles+portable", "trace=$trace")
        val steps = trace.readLines().map { it.substringBefore(':') }
        assertEquals(listOf("select/core", "subset/structure", "subset/lean declarations", "subset/no todo", "lower/lambdas", "types/lean types", "ownership/ownership", "plan/plan",
            "translate/lean translation", "restore/original code", "prove/lean proof", "report/report", "code/erase contracts", "code/broken promises", "code/facts"), steps)
        // A pipeline without a proof cannot say that something is proved, and cannot take the contracts out of the code.
        rejected("skip-proof", "set=skip=lean proof", with = "step 'report' in stage 'report' needs 'reports', which no step provides; step 'erase contracts' in stage 'code' needs 'reports', which no step provides")
        rejected("skip-both", "set=skip=lean proof+report", with = "step 'erase contracts' in stage 'code' needs 'reports', which no step provides")
        rejected("skip-unknown", "set=skip=proofs", with = "there is no step 'proofs'; the steps are: core, structure, lean declarations, no todo, lambdas, lean types, ownership, init cycles, plan, lean translation, original code, portable, lean proof, report, erase contracts, broken promises, facts")
    }

    @Test fun `one thread gives the same result as several`() {
        accepted("parallel", "checker=lean", "checker=count"); accepted("sequential", "checker=lean", "checker=count", "parallel=false")
        for (f in listOf("Gen.lean", "Auto.lean", "Check.lean", "Challenge.lean")) assertEquals(File(work("parallel"), "lean-lean/$f").readText(), File(work("sequential"), "lean-lean/$f").readText(), f)
    }

    @Test fun `a setting cannot take the place of an option`() {
        val c = build("set", "set=lean=/nowhere")
        assertTrue(c.exit != ExitCode.OK, "${c.exit}"); assertFalse(hasClasses("set"))
        assertTrue(c.errors.any { "'set' needs <key>=<value> with a key that is no option of the plugin itself" in it }, c.errors.toString())
    }
}
