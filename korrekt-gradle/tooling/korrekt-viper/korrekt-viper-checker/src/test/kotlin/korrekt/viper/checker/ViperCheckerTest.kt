package korrekt.viper.checker

import korrekt.viper.ViperCheck
import korrekt.viper.ViperFunction
import korrekt.viper.ViperPrelude
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.ceil

/**
 * The checker with the real Silicon and Z3, on problems that are written by hand as the design of the translator describes them: a check
 * whose claim is known afterwards is a plain `assert`, and one that is independent is an `assert` in a branch that ends there.
 */
class ViperCheckerTest {
    @TempDir lateinit var dir: File

    private fun Checked.accepted() = apply { assertEquals(emptyList<String>(), texts); assertTrue(proved); assertTrue("functions proved" in report, report) }
    private fun Checked.rejected(vararg heads: String) = apply { assertEquals(heads.toList(), this.heads); assertFalse(proved); assertEquals("", report) }
    private val note = "\n  no proof found: the claim may be false, or it needs a stronger contract or invariant"

    private val twice = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method twice$$proof(x: Int) returns (r: Int)
          requires 0 <= x && x <= 1000
        {
          assert x + x <= 2147483647   // Core.kt:8:14 overflow
          r := x + x
          var c$1: Bool
          if (c$1) { assert r == 2 * x   // Core.kt:7:15 ensures of twice
            inhale false }
        }
        method plain$$proof(x: Int) returns (r: Int)
        {
          r := x
        }
    """

    @Test fun `proves a problem and reports like the Lean checker`() {
        val asked = problem(twice); val c = check(dir, asked).accepted()
        // A function without any check is proved as well.
        assertTrue(Regex("2 functions proved \\(2 automatically, 0 by hand\\) in \\d+\\.\\d s\n  bank\\.core\\.twice  automatically\n  bank\\.core\\.plain  automatically\n").matches(c.report), c.report)
        // What was asked and what Silicon answered stays in the work directory.
        assertEquals(asked.program, c.file("Gen.vpr").readText()); assertEquals(asked.table, c.file("checks.txt").readText())
        assertTrue(c.file("silicon.txt").readText().startsWith(ViperRelease.SILICON + "\n"), c.file("silicon.txt").readText())
        assertTrue(c.file("command.txt").readText().endsWith(" --numberOfErrorsToReport 0 --numberOfParallelVerifiers 1 --proverConfigArgs smt.arith.solver=6 --assertTimeout 300 --checkTimeout 100 --reportPartialResults ${c.file("Gen.vpr")}\n"), c.file("command.txt").readText())
        // Never the option that sends the program to a server, and never the one that makes times of the limits, which no two machines keep alike.
        assertFalse("submitForEvaluation" in c.file("command.txt").readText() || "proverEnableTimeBounds" in c.file("command.txt").readText())
        // One attempt, and what it was is noted for whoever reads the work directory.
        assertEquals(listOf("Gen.vpr", "attempts.txt", "checks.txt", "command.txt", "silicon.txt"), c.files)
        assertEquals(listOf("attempt 1: Gen.vpr, command.txt, silicon.txt", "  failed checks: none", "result: every function is proved; failed checks that stand: none"), c.attempts)
        assertTrue(Regex("attempt 1: Gen\\.vpr, command\\.txt, silicon\\.txt; \\d+\\.\\d s of at most 300\\.0 s").matches(c.file("attempts.txt").readLines()[0]), c.file("attempts.txt").readText())
    }

    /** Every real problem starts with the prelude. Silicon must have nothing to say about it: a warning would be an internal error. */
    @Test fun `a problem that starts with the prelude is accepted`() {
        val asked = problem(ViperPrelude.source.trimEnd() + "\n" + twice.trimIndent() + "\n")
        assertTrue(asked.program.startsWith(ViperPrelude.source.trim()) && asked.functions.size == 2 && asked.sanity > 10, "the problem of this test is not the one it should be")
        val c = check(dir, asked).accepted()
        assertTrue(c.report.startsWith("2 functions proved (2 automatically, 0 by hand) in "), c.report)
        // Only the two methods and the check that must fail are what Silicon reports about: the prelude has nothing to verify.
        assertEquals(listOf("Silicon 1.1-SNAPSHOT", "entity_failure_message", "[assert.failed:assertion.false]", ",", "entity_success_message", "entity_success_message", "Silicon found 1 error", "[0]"),
            c.file("silicon.txt").readLines().filter { it.isNotEmpty() }.map { line -> listOf("Silicon 1.1-SNAPSHOT", "Silicon found 1 error", "entity_failure_message", "entity_success_message").firstOrNull { line.startsWith(it) } ?: line.trim().substringBefore(' ') })
    }

    @Test fun `a method without a body proves nothing`() {
        val whole = problem($$$"""
            method sanity$() {
              assert false   // sanity
            }
            method open$$proof(x: Int) returns (r: Int)
              requires x > 0
              ensures r > 100
            {
              r := 101
            }
        """)
        check(dir, whole, into = "whole").accepted()
        // The same method without its last three lines. Its lines have no brace, so they are no method that proves anything.
        val head = whole.program.lines().take(6).joinToString("") { "$it\n" }
        val open = check(dir, whole.with(program = head, functions = whole.functions.map { ViperFunction(it.method, it.readable, it.path, it.line, 4, 6) }), into = "open")
        open.rejected("${open.file("Gen.vpr")}:4:1 internal error: the Viper problem does not fit together: the lines 4 to 6 are not the method open\$\$proof and nothing else: no brace opens in them, so they have no body")
        assertFalse(open.file("silicon.txt").exists(), "Silicon ran")
        // With something behind it that has braces of its own, and lines that go up to there, only Silicon can tell. It is content with
        // such a method, because there is nothing to verify in it.
        val other = whole.with(program = head + "domain After {\n  function after(): Int\n}\n", functions = whole.functions.map { ViperFunction(it.method, it.readable, it.path, it.line, 4, 9) })
        val c = check(dir, other, into = "other")
        assertTrue("entity_success_message(verifier=silicon, concerning=method open\$\$proof(" in c.file("silicon.txt").readText(), c.file("silicon.txt").readText())
        c.rejected("${c.file("Gen.vpr")}:4:1 internal error: the generated Viper does not check: the method open\$\$proof of bank.core.open has no body, so nothing of it is verified")
    }

    @Test fun `a core without functions has nothing to prove`() {
        val c = check(dir, problem($$$"""
            method sanity$() {
              assert false   // sanity
            }
        """)).accepted()
        assertTrue(Regex("0 functions proved \\(0 automatically, 0 by hand\\) in \\d+\\.\\d s\n").matches(c.report), c.report)
    }

    private val many = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method many$$proof(x: Int, b: Bool) returns (r: Int)
          requires x > LEAST
        {
          var y: Int
          if (b) { y := 1 } else { y := 2 }
          var c$1: Bool
          if (c$1) { assert x > y   //5 Core.kt:11:5 ensures of many
            inhale false }
          var c$2: Bool
          if (c$2) { assert x > 10   //1 More.kt:12:6 requires of other
            inhale false }
          var c$3: Bool
          if (c$3) { assert x > 20   //4 Core.kt:13:7 invariant
            inhale false }
          var c$4: Bool
          if (c$4) { assert x > 30   //0 Core.kt:14:8 division by zero
            inhale false }
          var c$5: Bool
          if (c$5) { assert x > 40   //3 Lost.kt:15:9 obligation
            inhale false }
          var c$6: Bool
          if (c$6) { assert x > 50 && x > 60   //2 Core.kt:16:10 overflow
            inhale false }
          r := x
        }
        method fine$$proof(x: Int)
        {
          assert x == x   // Core.kt:30:3 overflow
        }
        method other$$proof(x: Int)
          requires x > LEAST
        {
          assert x != -7   // Core.kt:40:3 null check
        }
    """

    @Test fun `failed checks are errors at their places in the Kotlin code`() {
        val c = check(dir, problem(many.replace("LEAST", "-100"))).rejected(
            // The first four of a function, in the order of the checks and not of the lines. A file is found by the label of the check,
            // and a label that no file has is in the file of the function.
            "$CORE:14:8 cannot prove in many: division by zero",
            "$MORE:12:6 cannot prove in many: requires of other",
            "$CORE:16:10 cannot prove in many: overflow",
            "$CORE:15:9 cannot prove in many: obligation",
            "$CORE:40:3 cannot prove in other: null check",
        )
        assertEquals("cannot prove in many: division by zero\n  claim: x > 30", c.texts[0])
        assertEquals("cannot prove in many: overflow\n  claim: x > 50; x > 60", c.texts[2])
        assertEquals("cannot prove in many: obligation\n  claim: x > 40$note", c.texts[3])
        assertEquals("cannot prove in other: null check\n  claim: x != -7$note", c.texts[4])
        // Silicon reports a check once for each path that reaches it: two here, in what it says about the method. It is one error all the same.
        val said = c.file("silicon.txt").readText()
        assertEquals(3, Regex(Regex.escape("Assert might fail. Assertion x > 30 might not hold. (Gen.vpr@19.21--19.27)")).findAll(said).count(), said)
        check(dir, problem(many.replace("LEAST", "100")), into = "holds").accepted()
    }

    private val kinds = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method kinds$$proof(x: Int)
          requires GIVEN
        {
          assert x < 100   // Core.kt:20:9 overflow
          var c$1: Bool
          if (c$1) { assert x < 200   // Core.kt:21:9 ensures of kinds
            inhale false }
          var c$2: Bool
          if (c$2) { assert x > 0   // Core.kt:22:9 requires of callee
            inhale false }
          var c$3: Bool
          if (c$3) { assert x > 0   // Core.kt:23:9 invariant
            inhale false }
        }
    """

    /** After a check that is kept, its claim is known, whether it was proved or not. An independent check leaves nothing behind. */
    @Test fun `a failed kept check and a failed independent check`() {
        check(dir, problem(kinds.replace("GIVEN", "true"))).rejected(
            "$CORE:20:9 cannot prove in kinds: overflow",
            "$CORE:22:9 cannot prove in kinds: requires of callee",
            "$CORE:23:9 cannot prove in kinds: invariant",
        )
        check(dir, problem(kinds.replace("GIVEN", "0 < x && x < 100")), into = "holds").accepted()
    }

    private val axioms = $$$"""
        domain D {
          function f(x: Int): Int
          axiom fact { forall x: Int :: { f(x) } FACT }
        }
        method sanity$() {
          var y: Int := f(0)
          assert false   // sanity
        }
        method five$$proof(x: Int)
        {
          assert f(x) == 5   // Core.kt:5:5 ensures of five
        }
    """

    @Test fun `a program that proves false proves nothing`() {
        val c = check(dir, problem(axioms.replace("FACT", "f(x) > f(x)")))
        assertEquals(listOf("${c.file("Gen.vpr")}:7:1 internal error: the generated Viper is inconsistent (it proves false)"), c.heads); assertFalse(c.proved)
        // Silicon itself was content.
        assertTrue("Silicon finished verification successfully" in c.file("silicon.txt").readText())
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
        check(dir, problem(axioms.replace("FACT", "f(x) == 5")), into = "consistent").accepted()
    }

    private val broken = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method broken$$proof(x: Int)
        {
          assert CLAIM   // Core.kt:5:5 ensures of broken
        }
    """

    @Test fun `a program that Silicon does not accept is an internal error`() {
        val parse = check(dir, problem(broken.replace("CLAIM", "x >")), into = "parse")
        assertEquals(1, parse.errors.size, parse.texts.toString()); assertFalse(parse.proved)
        // The place is where Silicon stopped reading: the line after the claim that has no end.
        assertTrue(parse.heads[0].startsWith("${parse.file("Gen.vpr")}:7:1 internal error: the generated Viper does not check: Parse error: Expected "), parse.heads[0])
        val type = check(dir, problem(broken.replace("CLAIM", "x + true > 0")), into = "type")
        assertEquals(1, type.errors.size, type.texts.toString()); assertFalse(type.proved)
        assertEquals("${type.file("Gen.vpr")}:6:14 internal error: the generated Viper does not check: found incompatible type `Bool`, expected `Int`", type.heads[0])
        check(dir, problem(broken.replace("CLAIM", "x >= x")), into = "fine").accepted()
    }

    private val others = $$$"""
        domain D {
          function g(x: Int): Int
          axiom positive { AXIOM }
        }
        method sanity$() {
          assert false   // sanity
        }
        method others$$proof(x: Int)
          requires GIVEN
        {
          STATEMENT
          assert x > 1   // Core.kt:5:5 ensures of others
        }
    """
    private fun others(given: String = "x > 1", statement: String = "assert x > 0", axiom: String = "forall x: Int :: { g(x) } g(x) * g(x) >= 0") = problem(others.replace("GIVEN", given).replace("STATEMENT", statement).replace("AXIOM", axiom))

    /** Only a failed check is an answer about the Kotlin code. Everything else that Silicon complains about is a mistake of the translator. */
    @Test fun `what is no failed check is an internal error`() {
        fun internal(c: Checked, at: String, text: String) { assertEquals(listOf("${c.file("Gen.vpr")}:$at internal error: the generated Viper does not check: $text"), c.heads); assertFalse(c.proved); assertEquals("", c.report) }
        // Another statement fails. The check after it fails as well, and is not reported: nothing about this program can be trusted.
        internal(check(dir, others(given = "true", statement = "exhale x > 0"), into = "exhale"), "11:10", "Exhale might fail. Assertion x > 0 might not hold.")
        // An assert that is no check of the table fails.
        internal(check(dir, others(given = "x > -5"), into = "unlisted"), "11:10", "Assert might fail. Assertion x > 0 might not hold.")
        // A warning: Silicon found no way to use the axiom.
        internal(check(dir, others(axiom = "forall x: Int :: x * x >= 0"), into = "warning"), "3:20", "Verifier warning: No triggers provided or inferred for quantifier. (Gen.vpr@3.20--3.47)")
        check(dir, others(), into = "fine").accepted()
        check(dir, others(statement = "exhale x > 0"), into = "exhale-fine").accepted()
        // The same check as an ordinary failure.
        check(dir, others(given = "x > 0"), into = "check").rejected("$CORE:5:5 cannot prove in others: ensures of others")
    }

    private val slow = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method quick$$proof(x: Int)
        {
          assert x + 1 > x   // Core.kt:3:3 overflow
        }
        method wrong$$proof(x: Int)
        {
          assert WRONG   // Core.kt:13:3 ensures of wrong
        }
        method slow$$proof(x: Int, y: Int, z: Int)
          requires x > 0 && y > 0 && z > 0
        {
          assert SLOW   // Core.kt:23:3 ensures of slow
        }
        method after$$proof(x: Int)
        {
          assert x + 2 > x   // Core.kt:33:3 overflow
        }
    """
    private val fermat = "x * x * x + y * y * y != z * z * z"

    @Test fun `a proof that takes too long is stopped, with everything that it started`() {
        // How long a run takes that has nothing hard in it, on this machine and now. The limit below leaves time for the three easy methods.
        val start = System.nanoTime()
        check(dir, problem(slow.replace("WRONG", "x > 5 || x <= 5").replace("SLOW", "x + y + z > 2")), into = "easy").accepted()
        val seconds = maxOf(4, ceil(3 * (System.nanoTime() - start) / 1e9).toInt())
        fun kept() = File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }
        assertEquals(1, kept().size)
        val hard = problem(slow.replace("WRONG", "x > 5").replace("SLOW", fermat))

        // Every process that this JVM starts while the checker runs, directly or not.
        val seen = ConcurrentHashMap.newKeySet<ProcessHandle>(); val watching = AtomicBoolean(true)
        val watcher = thread { while (watching.get()) { ProcessHandle.current().descendants().forEach { seen += it }; Thread.sleep(20) } }
        // Without a limit for a single claim, Z3 does not give up on this one.
        val c = try { check(dir, hard, "timeout" to "$seconds", "viper.limit" to "0", into = "hard") } finally { watching.set(false); watcher.join() }
        // What is left would calculate forever, so a checker that fails this test does not leave it to the machine.
        val left = seen.filter { it.isAlive }.onEach { it.destroyForcibly() }
        val unfinished = "the proof was not finished after $seconds s, so nobody knows if it is right; split the function, or make its contract shorter"
        c.rejected(
            "$CORE:13:3 cannot prove in wrong: ensures of wrong", // done before the limit, and wrong
            "$CORE:30:1 cannot prove slow: $unfinished",
            "$CORE:40:1 cannot prove after: $unfinished", // Silicon never got to it
        )
        assertEquals("cannot prove slow: $unfinished", c.texts[1])
        // Silicon's JVM and at least one Z3 ran, and nothing of them is left.
        val programs = seen.mapNotNull { it.info().command().orElse(null) }
        assertTrue(seen.size >= 2, "$seen"); assertTrue(programs.isEmpty() || programs.any { File(it).name.startsWith("z3") }, "$programs")
        assertEquals(emptyList<ProcessHandle>(), left); assertEquals(0L, ProcessHandle.current().descendants().count())
        assertEquals(1, kept().size, "a result of the stopped run was kept")

        // With a limit for a single claim, Z3 gives up, and that is an ordinary failed check.
        check(dir, hard, "viper.limit" to "20", into = "limited").rejected("$CORE:13:3 cannot prove in wrong: ensures of wrong", "$CORE:23:3 cannot prove in slow: ensures of slow")
    }

    @Test fun `a result is used again, unless something about it has changed`() {
        fun silicon(c: Checked) = c.file("silicon.txt").exists()
        val asked = problem(twice)
        val first = check(dir, asked, into = "first").accepted()
        assertFalse("reused" in first.report, first.report); assertTrue(silicon(first))
        val second = check(dir, asked, into = "second").accepted()
        assertEquals(first.report.replaceFirst("\n", ", result reused\n"), second.report); assertTrue(", result reused\n" in second.report)
        // Silicon did not run, and what was asked is there all the same.
        assertFalse(silicon(second)); assertEquals(asked.program, second.file("Gen.vpr").readText())

        fun fresh(into: String, problem: korrekt.viper.ViperProblem, vararg settings: Pair<String, String?>) = check(dir, problem, *settings, into = into).accepted().also { assertFalse("reused" in it.report, "$into: ${it.report}"); assertTrue(silicon(it), into) }
        fresh("not-asked-for", asked, "reuse" to "false")
        fresh("program", asked.with(program = asked.program + "// another program\n"))
        fresh("table", asked.with(checks = asked.checks.map { ViperCheck(it.at, it.label, it.line, it.column + 1, it.what, it.order) }))
        fresh("functions", asked.with(functions = asked.functions.map { ViperFunction(it.method, it.readable + "2", it.path, it.line, it.first, it.last) }))
        for ((name, value) in listOf("viper.limit" to "299", "viper.check" to "99", "viper.verifiers" to "2", "viper.solver" to "smt.arith.solver=6 smt.random_seed=3", "viper.jvm" to "-Xmx1g")) {
            fresh(name, asked, name to value)
            assertTrue("result reused" in check(dir, asked, name to value, into = "$name-again").accepted().report, name)
        }
        // The time limit and the places of the files do not change a verdict.
        assertTrue("result reused" in check(dir, asked, "timeout" to "77", into = "timeout").accepted().report)
    }

    @Test fun `the settings reach Silicon, and a wrong one is an error`() {
        // The largest limits that Silicon can count: it hands Z3 ten thousand steps for each unit, as a number of 32 bits.
        val c = check(dir, problem(twice), "viper.limit" to "214748", "viper.check" to "214748", "viper.verifiers" to "2", "viper.solver" to "smt.arith.solver=6 smt.random_seed=3", "viper.jvm" to "-Xmx1g -Xss32m").accepted()
        val command = c.file("command.txt").readText()
        for (part in listOf(" -Xss64m -Xmx1g -Xss32m -Dfile.encoding=UTF-8 ", " --numberOfParallelVerifiers 2 --proverConfigArgs 'smt.arith.solver=6 smt.random_seed=3' --assertTimeout 214748 --checkTimeout 214748 --reportPartialResults ")) assertTrue(part in command, command)
        // 0 is no limit, for each of the two.
        assertTrue(" --assertTimeout 0 --checkTimeout 0 " in check(dir, problem(twice), "viper.limit" to "0", "viper.check" to "0", into = "none").accepted().file("command.txt").readText())
        // Without options for Z3, Silicon gets none.
        assertFalse("proverConfigArgs" in check(dir, problem(twice), "viper.solver" to "", into = "plain").accepted().file("command.txt").readText())

        fun wrong(name: String, value: String, text: String) = check(dir, problem(twice), name to value, into = "wrong").apply { rejected(text); assertFalse(file("silicon.txt").exists()) }
        wrong("viper.limit", "many", "the setting viper.limit is a number from 0 to 214748, not 'many'")
        wrong("viper.limit", "214749", "the setting viper.limit is a number from 0 to 214748, not '214749'") // Silicon would hand a negative limit to Z3
        wrong("viper.limit", "-1", "the setting viper.limit is a number from 0 to 214748, not '-1'")
        wrong("viper.check", "often", "the setting viper.check is a number from 0 to 214748, not 'often'")
        wrong("viper.check", "214749", "the setting viper.check is a number from 0 to 214748, not '214749'") // Z3 refuses the negative limit that Silicon makes of it
        wrong("viper.check", "-1", "the setting viper.check is a number from 0 to 214748, not '-1'")
        wrong("viper.verifiers", "0", "the setting viper.verifiers is a number from 1 to 256, not '0'")
        wrong("viper.solver", "fast", "the setting viper.solver has options for Z3 like 'smt.arith.solver=6', with spaces in between, not 'fast'")
        wrong("viper.jvm", "-Xmx1g big", "the setting viper.jvm has options for the JVM like '-Xmx4g', with spaces in between, not 'big'")
    }

    private val outside = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method helper(x: Int)
        {
          assert x == x
        }
        method inside$$proof(x: Int)
        {
          assert x == x   // Core.kt:5:5 ensures of inside
          assert x >= x   // Core.kt:6:5 overflow
        }
    """

    /** A table of checks that is about other lines than the program has would put a failure at the wrong place, or lose it. */
    @Test fun `a problem whose parts do not fit together is not run`() {
        val fine = problem(outside); val f = fine.functions.single(); val first = fine.checks[0]
        check(dir, fine).accepted()
        fun unfit(problem: korrekt.viper.ViperProblem, line: Int, text: String, vararg more: Pair<Int, String>) {
            val c = check(dir, problem, into = "unfit")
            assertEquals((listOf(line to text) + more).map { (at, what) -> "${c.file("Gen.vpr")}:$at:1 internal error: the Viper problem does not fit together: $what" }, c.heads); assertFalse(c.proved)
            assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        }
        fun extra(at: Int) = ViperCheck(at, "Core.kt", 1, 1, "extra", 0)
        unfit(fine.with(checks = fine.checks + extra(6)), 6, "the check 'extra' in line 6 is in no method of a function")
        unfit(fine.with(checks = fine.checks + extra(9)), 9, "the check 'extra' is said to be in line 9, which has no assert: {")
        // The word in a comment is no check: nothing can fail in that line.
        unfit(fine.with(program = fine.program.replace("  assert x == x   // Core.kt:5:5", "  var z: Int   // assert x == x   // Core.kt:5:5")), 10,
            "the check 'ensures of inside' is said to be in line 10, which has no assert: var z: Int   // assert x == x   // Core.kt:5:5 ensures of inside")
        unfit(fine.with(checks = fine.checks + extra(40)), 1, "the check 'extra' is said to be in line 40 of a program with 12 lines")
        unfit(fine.with(checks = fine.checks + extra(first.at)), first.at, "line 10 is said to have 2 checks: ensures of inside, extra")
        unfit(fine.with(checks = fine.checks + extra(2)), 2, "the check 'extra' is said to be in line 2, which is the check that must fail")
        unfit(fine.with(sanity = 6), 6, "the check that must fail has to be an 'assert false', and line 6 is: assert x == x")
        unfit(fine.with(sanity = 0), 1, "the check that must fail is said to be in line 0 of a program with 12 lines")
        unfit(fine.with(functions = listOf(ViperFunction(f.method, f.readable, f.path, f.line, f.first, 14))), 8, "the method inside\$\$proof of bank.core.inside is said to be the lines 8 to 14 of a program with 12 lines")
        // Lines that are too many for a method are not the method, whatever else is wrong with them.
        unfit(fine.with(functions = listOf(f, ViperFunction("helper", "bank.core.helper", CORE, 3, 4, 8))), 8, "the methods helper and inside\$\$proof are said to share the line 8",
            4 to "the lines 4 to 8 are not the method helper and nothing else: the brace that opens first closes in line 7, and that is not the end of line 8")
        unfit(fine.with(functions = listOf(f, ViperFunction(f.method, "bank.core.twin", CORE, 3, 4, 7))), 4, "the method inside\$\$proof is the proof of 2 functions: bank.core.inside, bank.core.twin",
            4 to "the lines 4 to 7 are not the method inside\$\$proof and nothing else: line 4 has to start with 'method inside\$\$proof('")
        // The method of another function that is in the program is in order, whatever its name is.
        check(dir, fine.with(functions = listOf(f, ViperFunction("helper", "bank.core.helper", CORE, 3, 4, 7))), into = "helper").accepted()
        // The check that must fail would make every claim after it hold.
        unfit(fine.with(functions = listOf(ViperFunction("sanity\$", "bank.core.sanity", CORE, 1, 1, 3), f)), 2, "the check that must fail is in line 2, inside of the method sanity\$ of a function")
    }
}
