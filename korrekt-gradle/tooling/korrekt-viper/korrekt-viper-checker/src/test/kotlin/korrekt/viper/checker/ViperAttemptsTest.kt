package korrekt.viper.checker

import korrekt.viper.ViperProblem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.math.ceil

/**
 * The two forms of a proof with the real Silicon and Z3: a method as it is written, and without the lines that only bring in
 * definitions. What the checker makes of two answers of Silicon, whatever they are, is in [ViperProtocolTest].
 */
class ViperAttemptsTest {
    @TempDir lateinit var dir: File

    private fun Checked.accepted() = apply { assertEquals(emptyList<String>(), texts); assertTrue(proved); assertTrue("functions proved" in report, report) }
    private fun Checked.rejected(vararg heads: String) = apply { assertEquals(heads.toList(), this.heads); assertFalse(proved); assertEquals("", report) }
    private val note = "\n  no proof found: the claim may be false, or it needs a stronger contract or invariant"

    /**
     * Two functions that are nothing without their definitions, which the fact `use$DEF()` turns on. `h(x)` is `x + 1`. `t(x, n)` is a
     * sum over a tree that has `n` levels, so with the definition Z3 has 4096 terms to make before it knows anything about `t(a, 12)`,
     * and without it only that `t` is not negative. Measured with Z3 4.16.0: it proves `f(a, 12) + t(a, 12) >= f(a, 0) + 12` in 881
     * steps without the definition and in 606 534 steps with it. With `viper.limit=3` it may take 30 000, with the default 3 000 000.
     */
    private val domains = $$$"""
        domain Chain {
          function f(x: Int, n: Int): Int
          axiom f$step { forall x: Int, n: Int :: { f(x, n) } n > 0 ==> f(x, n) == f(x, n - 1) + 1 }
        }
        domain Tree {
          function t(x: Int, n: Int): Int
          function h(x: Int): Int
          axiom t$least { forall x: Int, n: Int :: { t(x, n) } t(x, n) >= 0 }
        }
        domain Fact$DEF {
          function use$DEF(): Bool
          axiom { use$DEF() ==> (forall x: Int, n: Int :: { t(x, n) } n > 0 ==> t(x, n) == t(2 * x, n - 1) + t(2 * x + 1, n - 1)) && (forall x: Int :: { h(x) } h(x) == x + 1) }
        }
        method sanity$() {
          assert false   // sanity
        }
    """
    private fun forms(methods: String): ViperProblem = problem(domains.trimIndent() + "\n" + methods.trimIndent())
    private val small = "viper.limit" to "3"
    private val deep = "f(a, 12) + t(a, 12) >= f(a, 0) + 12"

    private val needs = $$$"""
        method needs$$proof(a: Int)
        {
          inhale use$DEF()   // definitions
          var c$1: Bool
          if (c$1) { assert h(a) == a + 1   // Core.kt:11:5 ensures of needs
            inhale false }
        }
    """

    @Test fun `a function that needs its definitions is proved as it is written`() {
        val asked = forms(needs)
        assertEquals(listOf(listOf(19)), asked.functions.map { it.definitions }, "the problem of this test is not the one it should be")
        // As written first: one attempt is enough.
        val written = check(dir, asked, into = "written").accepted()
        assertEquals(listOf("attempt 1: Gen.vpr, command.txt, silicon.txt", "  failed checks: none", "result: every function is proved; failed checks that stand: none"), written.attempts)
        assertEquals(listOf("Gen.vpr", "attempts.txt", "checks.txt", "command.txt", "silicon.txt"), written.files)
        // Without the definitions first: that fails, and the second attempt has the method as it is written.
        val plain = check(dir, asked.change("needs") { it.with(plainFirst = true) }, into = "plain").accepted()
        assertEquals(listOf(
            "attempt 1: Gen-1.vpr, command.txt, silicon.txt", "  without their definitions lines: needs\$\$proof", "  failed checks: needs\$\$proof in line 21",
            "attempt 2: Gen.vpr, command-2.txt, silicon-2.txt", "  only the methods: needs\$\$proof", "  failed checks: none",
            "result: every function is proved; failed checks that stand: none"), plain.attempts)
        assertEquals(listOf("Gen-1.vpr", "Gen.vpr", "attempts.txt", "checks.txt", "command-2.txt", "command.txt", "silicon-2.txt", "silicon.txt"), plain.files)
        assertEquals(asked.program, plain.file("Gen.vpr").readText())
        assertEquals(asked.program.replace("  inhale use\$DEF()   // definitions", "  inhale true   // left out in this attempt: inhale use\$DEF()   // definitions"), plain.file("Gen-1.vpr").readText())
        assertTrue(plain.file("command.txt").readText().endsWith(" --reportPartialResults ${plain.file("Gen-1.vpr")}\n") && plain.file("command-2.txt").readText().endsWith(" --reportPartialResults ${plain.file("Gen.vpr")}\n"))
        // What Silicon said about each attempt is there: the failure of the first one names the program that it was about.
        assertTrue("Assertion h(a) == a + 1 might not hold. (Gen-1.vpr@21.21--21.34)" in plain.file("silicon.txt").readText(), plain.file("silicon.txt").readText())
        assertTrue(plain.file("silicon-2.txt").readText().startsWith(ViperRelease.SILICON + "\n"))
        // The line is what makes the difference: a problem that does not say that it can be left out has one form, and the same verdict.
        check(dir, asked.change("needs") { it.with(definitions = emptyList()) }, into = "one-form").accepted()
        // And without the line in the program, nothing proves the claim.
        val without = forms(needs.replace("inhale use\$DEF()   // definitions", "inhale true   // definitions"))
        check(dir, without, into = "without").rejected("$CORE:11:5 cannot prove in needs: ensures of needs")
    }

    private val lost = $$$"""
        method lost$$proof(a: Int)
        {
          inhale use$DEF()   // definitions
          var c$1: Bool
          if (c$1) { assert f(a, 12) + t(a, 12) >= f(a, 0) + 12   // Core.kt:21:5 ensures of lost
            inhale false }
        }
    """

    @Test fun `a function that Z3 gets lost in with its definitions is proved without them`() {
        val asked = forms(lost)
        // As written first: Z3 reaches its limit, and the second attempt is without the definitions.
        val written = check(dir, asked, small, into = "written").accepted()
        assertEquals(listOf(
            "attempt 1: Gen.vpr, command.txt, silicon.txt", "  failed checks: lost\$\$proof in line 21",
            "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt", "  only the methods: lost\$\$proof", "  without their definitions lines: lost\$\$proof", "  failed checks: none",
            "result: every function is proved; failed checks that stand: none"), written.attempts)
        assertTrue(Regex("1 functions proved \\(1 automatically, 0 by hand\\) in \\d+\\.\\d s\n  bank\\.core\\.lost  automatically\n").matches(written.report), written.report)
        // Without the definitions first: one attempt.
        val plain = check(dir, asked.change("lost") { it.with(plainFirst = true) }, small, into = "plain").accepted()
        assertEquals(listOf("attempt 1: Gen-1.vpr, command.txt, silicon.txt", "  without their definitions lines: lost\$\$proof", "  failed checks: none", "result: every function is proved; failed checks that stand: none"), plain.attempts)
        // A problem that does not say that the line can be left out has one form only, and in that one the claim is not proved.
        val c = check(dir, asked.change("lost") { it.with(definitions = emptyList()) }, small, into = "one-form").rejected("$CORE:21:5 cannot prove in lost: ensures of lost")
        assertEquals("cannot prove in lost: ensures of lost\n  claim: $deep$note", c.texts[0]); assertFalse(c.file("silicon-2.txt").exists())
        // With the limit that a build has, Z3 gets through.
        assertEquals(3, check(dir, asked.change("lost") { it.with(definitions = emptyList()) }, into = "default").accepted().attempts.size)
    }

    private val five = $$$"""
        method needs$$proof(a: Int)
        {
          inhale use$DEF()   // definitions
          var c$1: Bool
          if (c$1) { assert h(a) == a + 1   // Core.kt:11:5 ensures of needs
            inhale false }
        }
        method lost$$proof(a: Int)
        {
          inhale use$DEF()   // definitions
          var c$1: Bool
          if (c$1) { assert f(a, 12) + t(a, 12) >= f(a, 0) + 12   // Core.kt:21:5 ensures of lost
            inhale false }
        }
        method both$$proof(a: Int)
        {
          inhale use$DEF()   // definitions
          assert f(a, 12) + t(a, 12) >= f(a, 0) + 12   // Core.kt:31:5 overflow
          assert h(a) == a + 1   // Core.kt:32:5 null check
        }
        method wrong$$proof(a: Int)
        {
          inhale use$DEF()   // definitions
          assert h(a) == a + MORE   // Core.kt:41:5 overflow
          var c$1: Bool
          if (c$1) { assert f(a, 12) + t(a, 12) >= f(a, 0) + 12 + MORE - 1   // Core.kt:42:5 ensures of wrong
            inhale false }
        }
        method free$$proof(a: Int)
        {
          assert f(a, 3) == f(a, 0) + 3   // Core.kt:51:5 overflow
        }
    """

    /**
     * Five functions in one problem. `both` has two checks that are kept: the first one fails as written and the second one without
     * the definitions, so each is proved in one attempt, behind the failure of the other one or in front of it. `wrong` claims what is
     * false.
     */
    @Test fun `a check that fails in both forms is reported, and one that holds in one of them is not`() {
        val asked = forms(five.replace("MORE", "2"))
        val c = check(dir, asked, small).rejected("$CORE:41:5 cannot prove in wrong: overflow")
        assertEquals("cannot prove in wrong: overflow\n  claim: h(a) == a + 2$note", c.texts[0])
        val overflow = asked.checks.single { it.line == 41 }.at; val ensures = asked.lineOf("ensures of wrong"); val first = asked.checks.single { it.line == 31 }.at; val second = asked.lineOf("null check")
        assertEquals(listOf(
            "attempt 1: Gen.vpr, command.txt, silicon.txt",
            // After the kept check of `wrong` that failed, its claim is known, and with the definitions it contradicts them: the check behind it holds.
            "  failed checks: lost\$\$proof in line ${asked.lineOf("ensures of lost")}; both\$\$proof in line $first; wrong\$\$proof in line $overflow",
            "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt",
            "  only the methods: lost\$\$proof, both\$\$proof, wrong\$\$proof",
            "  without their definitions lines: lost\$\$proof, both\$\$proof, wrong\$\$proof",
            "  failed checks: both\$\$proof in line $second; wrong\$\$proof in line $overflow, $ensures",
            "result: not proved; failed checks that stand: wrong\$\$proof in line $overflow"), c.attempts)
        // The second attempt is the same program, line by line, without the methods that have nothing to gain and without the definitions.
        val needs = asked.functions[0]; val free = asked.functions[4]
        assertEquals(asked.program.lines().mapIndexed { i, line ->
            if (i + 1 in needs.first..needs.last || i + 1 in free.first..free.last) "// not in this attempt" else if (asked.functions.any { i + 1 in it.definitions }) "  inhale true   // left out in this attempt: " + line.trim() else line
        }, c.file("Gen-2.vpr").readText().lines())
        val second2 = c.file("silicon-2.txt").readText()
        assertFalse("needs\$\$proof" in second2 || "free\$\$proof" in second2, second2); assertTrue("(Gen-2.vpr@$second." in second2 && "(Gen-2.vpr@${asked.sanity}." in second2, second2)
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")

        // The same functions with a claim that is true: everything is proved, three of the functions by the two attempts together.
        val right = check(dir, forms(five.replace("MORE", "1")), small, into = "right").accepted()
        assertEquals(listOf(
            "attempt 1: Gen.vpr, command.txt, silicon.txt",
            "  failed checks: lost\$\$proof in line ${asked.lineOf("ensures of lost")}; both\$\$proof in line $first; wrong\$\$proof in line $ensures",
            "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt",
            "  only the methods: lost\$\$proof, both\$\$proof, wrong\$\$proof",
            "  without their definitions lines: lost\$\$proof, both\$\$proof, wrong\$\$proof",
            "  failed checks: both\$\$proof in line $second; wrong\$\$proof in line $overflow",
            "result: every function is proved; failed checks that stand: none"), right.attempts)
        assertTrue(right.report.startsWith("5 functions proved (5 automatically, 0 by hand) in "), right.report)
        assertEquals(listOf("needs", "lost", "both", "wrong", "free").map { "bank.core.$it".padEnd(15) + "  automatically" }, right.report.lines().drop(1).filter { it.isNotEmpty() }.map { it.trim() })
    }

    /**
     * What the two attempts rest on: Silicon goes on behind a check that failed, as if its claim held, and examines every check
     * behind it. So no error at a check means that the check is proved, also in an attempt in which a check before it failed.
     */
    @Test fun `a check behind a failed check is examined all the same`() {
        val after = $$$"""
            method sanity$() {
              assert false   // sanity
            }
            method m$$proof(x: Int)
            {
              assert x > LEAST   // Core.kt:1:1 kept check
              var c$1: Bool
              if (c$1) { assert x > 5   // Core.kt:2:1 independent check behind it
                inhale false }
              assert x > 7   // Core.kt:3:1 kept check behind both
              assert x > 3   // Core.kt:4:1 follows from the kept check before it
              var c$2: Bool
              if (c$2) { assert x > 9   // Core.kt:5:1 independent check at the end
                inhale false }
            }
        """
        // The first check fails. Each of the others is examined: three fail too, and the one that follows from a kept check does not.
        val c = check(dir, problem(after.replace("LEAST", "0"))).rejected(
            "$CORE:1:1 cannot prove in m: kept check", "$CORE:2:1 cannot prove in m: independent check behind it", "$CORE:3:1 cannot prove in m: kept check behind both", "$CORE:5:1 cannot prove in m: independent check at the end")
        assertEquals("cannot prove in m: independent check at the end\n  claim: x > 9$note", c.texts[3])
        assertEquals(listOf("attempt 1: Gen.vpr, command.txt, silicon.txt", "  failed checks: m\$\$proof in line 6, 8, 10, 13", "result: not proved; failed checks that stand: m\$\$proof in line 6, 8, 10, 13"), c.attempts)
        // What the first check claims is known behind it although it failed: nothing else makes the others hold.
        check(dir, problem(after.replace("LEAST", "9")), into = "kept").rejected("$CORE:1:1 cannot prove in m: kept check")
        // A function without definitions lines has one form, so there is no second attempt for it.
        assertFalse(c.file("silicon-2.txt").exists() || c.file("command-2.txt").exists())

        // The same with the jumps of a translated `return`: what the function promises is checked behind a label, on every way to it.
        val jumps = $$$"""
            method sanity$() {
              assert false   // sanity
            }
            method j$$proof(x: Int, b: Bool) returns (r: Int)
            {
              assert x > LEAST   // Core.kt:1:1 kept check
              if (b) {
                r := x
                assert x > 1   // Core.kt:2:1 kept check in front of a jump
                goto end$
              }
              r := x + 1
              var c$1: Bool
              if (c$1) { assert x > 2   // Core.kt:3:1 independent check in front of a jump
                inhale false }
              goto end$
              label end$
              assert r > 5   // Core.kt:4:1 kept check behind the label
              assert r > 4   // Core.kt:5:1 follows from the kept check before it
              var c$2: Bool
              if (c$2) { assert x > 7   // Core.kt:6:1 independent check at the end
                inhale false }
            }
        """
        val j = check(dir, problem(jumps.replace("LEAST", "0")), into = "jumps").rejected(
            "$CORE:1:1 cannot prove in j: kept check", "$CORE:2:1 cannot prove in j: kept check in front of a jump", "$CORE:3:1 cannot prove in j: independent check in front of a jump", "$CORE:4:1 cannot prove in j: kept check behind the label")
        assertEquals("  failed checks: j\$\$proof in line 6, 9, 14, 18, 21", j.attempts[1])
        // Both ways to the label get there with an error behind them, and the check behind it is examined on each.
        assertEquals(3, Regex(Regex.escape("Assertion r > 5 might not hold. (Gen.vpr@18.")).findAll(j.file("silicon.txt").readText()).count())
        check(dir, problem(jumps.replace("LEAST", "7")), into = "jumps-kept").rejected("$CORE:1:1 cannot prove in j: kept check")
    }

    private val calls = $$$"""
        domain Fact$DEF {
          function h(x: Int): Int
          function use$DEF(): Bool
          axiom { use$DEF() ==> (forall x: Int :: { h(x) } h(x) == x + 1) }
        }
        method sanity$() {
          assert false   // sanity
        }
        method helper$$proof(a: Int)
        {
          assert a == a   // Core.kt:5:5 ensures of helper
        }
        method caller$$proof(a: Int)   // plain first
        {
          inhale use$DEF()   // definitions
          var unused: Int
          CALL
          assert h(a) == a + 1   // Core.kt:15:5 ensures of caller
        }
    """

    /**
     * The second attempt has the methods that are tried again and no other method of a function. So the method of a function may
     * not be called by another one: Silicon does not know it there, and what it says then is no failed check.
     */
    @Test fun `a method that calls the method of another function has no second attempt`() {
        val asked = problem(calls.replace("CALL", "helper\$\$proof(a)"))
        val c = check(dir, asked).rejected("${File(dir, "work/Gen.vpr")}:17:3 internal error: the generated Viper does not check in attempt 2 (see silicon-2.txt): undeclared call `helper\$\$proof`, expected function or method")
        assertEquals(listOf(
            "attempt 1: Gen-1.vpr, command.txt, silicon.txt", "  without their definitions lines: caller\$\$proof", "  failed checks: caller\$\$proof in line 18",
            "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt", "  only the methods: caller\$\$proof", "  the answer of Silicon is worth nothing: see the errors of the build"), c.attempts)
        assertEquals(List(4) { "// not in this attempt" }, c.file("Gen-2.vpr").readLines().subList(8, 12))
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
        // With every method there, the call is in order: as written first, the one attempt proves both functions.
        check(dir, asked.change("caller") { it.with(plainFirst = false) }, into = "written").accepted()
        // And without the call, the second attempt proves what the first one could not.
        val alone = check(dir, problem(calls.replace("CALL", "var other: Int")), into = "alone").accepted()
        assertEquals(listOf("  failed checks: caller\$\$proof in line 18", "  failed checks: none", "result: every function is proved; failed checks that stand: none"), alone.attempts.filter { "failed checks" in it })
    }

    private val hard = $$$"""
        domain Hard {
          function k(x: Int, y: Int, z: Int): Bool
          function use$DEF(): Bool
          axiom { use$DEF() ==> (forall x: Int, y: Int, z: Int :: { k(x, y, z) } k(x, y, z) == (x * x * x + y * y * y != z * z * z)) }
        }
        method sanity$() {
          assert false   // sanity
        }
        method quick$$proof(x: Int)
        {
          assert x + 1 > x   // Core.kt:3:3 overflow
        }
        method slow$$proof(x: Int, y: Int, z: Int)   // plain first
          requires x > 0 && y > 0 && z > 0
        {
          inhale use$DEF()   // definitions
          assert k(x, y, z)   // Core.kt:13:3 ensures of slow
        }
    """

    /** The time of a build is for both attempts together. A second attempt that is not done in what the first one left is stopped. */
    @Test fun `a second attempt that takes too long is stopped, and the first one stands`() {
        val asked = problem(hard)
        // With a limit for a single claim, Z3 gives up in the second attempt too, and that is an ordinary failed check. How long that
        // takes, on this machine and now, says how much time the first attempt of the run below needs at most.
        val start = System.nanoTime()
        val limited = check(dir, asked, "viper.limit" to "20", into = "limited").rejected("$CORE:13:3 cannot prove in slow: ensures of slow")
        assertEquals("cannot prove in slow: ensures of slow\n  claim: k(x, y, z)$note", limited.texts[0])
        assertEquals(listOf("attempt 1: Gen-1.vpr, command.txt, silicon.txt", "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt"), limited.attempts.filter { it.startsWith("attempt") })
        val seconds = maxOf(5, ceil(3 * (System.nanoTime() - start) / 1e9).toInt())

        // Without a limit for a single claim, Z3 does not give up on this one. In the first attempt it does not know what `k` is.
        val c = check(dir, asked, "timeout" to "$seconds", "viper.limit" to "0", into = "open").rejected("$CORE:13:3 cannot prove in slow: ensures of slow")
        assertEquals("cannot prove in slow: ensures of slow\n  claim: k(x, y, z)\n  no proof found, and a second attempt had no result when the time limit of $seconds s was over: " +
            "the claim may be false, or it needs a stronger contract or invariant, or more time", c.texts[0])
        assertEquals(listOf(
            "attempt 1: Gen-1.vpr, command.txt, silicon.txt", "  without their definitions lines: slow\$\$proof", "  failed checks: slow\$\$proof in line 17",
            "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt", "  only the methods: slow\$\$proof", "  stopped at the time limit, so it proves nothing; no result for: slow\$\$proof", "  failed checks: none",
            "result: nothing is proved, because Silicon was stopped; failed checks that stand: slow\$\$proof in line 17"), c.attempts)
        // The second attempt got what the first one left, and both together the time of the build.
        assertEquals(seconds.toDouble(), c.allowed(1)); assertTrue(c.allowed(2) > 0 && c.allowed(2) < seconds, "${c.allowed(2)}")
        // Nothing of Silicon and Z3 is left, and nothing was kept.
        assertEquals(0L, ProcessHandle.current().descendants().count())
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
    }

    private val nets = $$$"""
        domain N {
          function g(x: Int): Int
          axiom g$fact { forall x: Int :: { g(x) } FACT }
        }
        method sanity$() {
          assert false   // sanity
        }
        method net$g() {
          var y: Int := g(0)
          assert false   // net
        }
        method net$other() {
          assert false   // net
        }
        method five$$proof(x: Int)
        {
          assert x == x   // Core.kt:5:5 ensures of five
        }
    """

    /** A net is one more check that must fail, behind everything that is said about one kind of value. If it holds, that is a contradiction. */
    @Test fun `a net that holds makes the whole problem worthless`() {
        // What the axiom says is false of every value, and Z3 only sees that where there is a value to say it about.
        val bad = problem(nets.replace("FACT", "g(x) > 0 && g(x) < 0"))
        assertEquals(listOf(10, 13), bad.nets, "the problem of this test is not the one it should be")
        val c = check(dir, bad)
        assertEquals(listOf("${c.file("Gen.vpr")}:10:1 internal error: the generated Viper is inconsistent (it proves false)"), c.heads); assertFalse(c.proved)
        // The check of the whole program did fail: it does not get to the axiom. Only the net shows what is wrong.
        val said = c.file("silicon.txt").readText()
        assertTrue("(Gen.vpr@6.10--6.15)" in said && "(Gen.vpr@13.10--13.15)" in said && "(Gen.vpr@10." !in said, said)
        assertEquals(listOf("attempt 1: Gen.vpr, command.txt, silicon.txt", "  the answer of Silicon is worth nothing: see the errors of the build"), c.attempts)
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
        // A problem that does not name the net is accepted with the same program: nobody looks at a check that is in no table.
        check(dir, bad.with(nets = listOf(13)), into = "unnamed").accepted()
        check(dir, problem(nets.replace("FACT", "g(x) >= g(x)")), into = "consistent").accepted()
    }

    @Test fun `a net has to be a check that can only fail, outside of the methods of the functions`() {
        val fine = problem(nets.replace("FACT", "g(x) >= g(x)")); val five = fine.functions.single()
        check(dir, fine).accepted()
        fun unfit(problem: ViperProblem, vararg flaws: String) {
            val c = check(dir, problem, into = "unfit")
            assertEquals(flaws.map { "${c.file("Gen.vpr")}:${it.substringBefore(' ')}:1 internal error: the Viper problem does not fit together: ${it.substringAfter(' ')}" }, c.heads); assertFalse(c.proved)
            assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        }
        // No claim that is false: `var y: Int := g(0)`, and a check that can hold.
        unfit(fine.with(nets = listOf(9, 13)), "9 the check that must fail has to be an 'assert false', and line 9 is: var y: Int := g(0)")
        unfit(fine.with(nets = listOf(10, 17)), "17 the check that must fail has to be an 'assert false', and line 17 is: assert x == x   // Core.kt:5:5 ensures of five", "17 the check 'ensures of five' is said to be in line 17, which is the check that must fail")
        // In the method of a function, every check behind it would hold.
        val inside = fine.with(program = fine.program.replace("  assert x == x ", "  assert false\n  assert x == x "), functions = listOf(five.with(last = five.last + 1)), checks = fine.checks.map { korrekt.viper.ViperCheck(it.at + 1, it.label, it.line, it.column, it.what, it.order) })
        check(dir, inside.with(nets = listOf(10, 13)), into = "inside-unnamed").rejected("${File(dir, "inside-unnamed/Gen.vpr")}:17:10 internal error: the generated Viper does not check: Assert might fail. Assertion false might not hold.")
        unfit(inside.with(nets = listOf(10, 13, 17)), "17 the check that must fail is in line 17, inside of the method five\$\$proof of a function")
        // Such a line is no line that a form of the proof can leave out, either.
        unfit(inside.with(nets = listOf(10, 13, 17), functions = listOf(five.with(last = five.last + 1, definitions = listOf(17)))),
            "17 the check that must fail is in line 17, inside of the method five\$\$proof of a function", "17 line 17 is said to be a definitions line of the method five\$\$proof, and it is a check that must fail")
        // The same line twice, or the line of the check of the whole program.
        unfit(fine.with(nets = listOf(10, 13, 10)), "10 line 10 is said to be 2 of the checks that must fail")
        unfit(fine.with(nets = listOf(10, 6)), "6 line 6 is said to be 2 of the checks that must fail")
        unfit(fine.with(nets = listOf(10, 99)), "1 the check that must fail is said to be in line 99 of a program with 18 lines")
    }

    private val shapes = $$$"""
        domain D {
          function p(x: Int): Bool
          function use(): Bool
          axiom { use() ==> (forall x: Int :: { p(x) } p(x)) }
        }
        method sanity$() {
          assert false   // sanity
        }
        method shapes$$proof(x: Int, flag: Bool)
        {
          var y: Int := 0
          LINE
          inhale use()   // definitions
          inhale (use() && x == x)   // definitions
          inhale !(x != x)   // definitions
          inhale flag   // definitions
          inhale p(x - 1)   // definitions
          inhale(forall i: Int :: { p(i) } (p(i) ==> p(i)))   // definitions
          assert y == 0 && p(x)   // Core.kt:5:5 ensures of shapes
        }
        method other$$proof(x: Int)
        {
          inhale use()
          assert p(x)   // Core.kt:15:5 ensures of other
        }
    """

    /** One form of a proof leaves these lines out. If it lost more than an assumption with them, it would prove a claim about other code. */
    @Test fun `a definitions line has to be one inhale of a fact and nothing else`() {
        val fine = problem(shapes.replace("LINE", "inhale true   // definitions")); val f = fine.functions[0]
        assertEquals(listOf(12, 13, 14, 15, 16, 17, 18), f.definitions, "the problem of this test is not the one it should be")
        // Every shape that is accepted is a statement that Silicon takes, in both forms.
        check(dir, fine).accepted()
        check(dir, fine.change("shapes") { it.with(plainFirst = true) }, into = "plain").accepted()
        fun unfit(problem: ViperProblem, vararg flaws: String) {
            val c = check(dir, problem, into = "unfit")
            assertEquals(flaws.map { "${c.file("Gen.vpr")}:${it.substringBefore(' ')}:1 internal error: the Viper problem does not fit together: ${it.substringAfter(' ')}" }, c.heads); assertFalse(c.proved)
            assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        }
        val must = "a definitions line has to be one 'inhale' of a fact and nothing else: of a name, of a call, or of a term in parentheses; line 12 of the method shapes\$\$proof is:"
        fun line(text: String, more: String = "") = unfit(problem(shapes.replace("LINE", "$text   // definitions").trimIndent() + more), "12 $must $text   // definitions")
        // A second statement in the line: without the line, y would stay 0.
        line("inhale true y := y + 1"); line("inhale use() y := y + 1"); line("inhale (use()) y := (y + 1)"); line("inhale flag y := (y + 1)"); line("inhale flag; y := 1"); line("inhale use();")
        // Not an inhale at all.
        line("y := y + 1"); line("assume use()"); line("exhale use()"); line("inhale\$x(use())"); line("inhaled(use())"); line("inhale")
        // A term that could go on in the next line, or whose end this checker does not see.
        line("inhale use() &&"); line("inhale use() && x == x"); line("inhale (use()) ==> (x == x)"); line("inhale x == x"); line("inhale x == (x)"); line("inhale use() ? true : false"); line("inhale (use()"); line("inhale !")
        // A permission is no fact: with it, the method is another method.
        line("inhale acc(r.g)"); line("inhale (use() && acc(r.g))"); line("inhale (true --* true)")
        line("inhale P(x)", "\npredicate P(x: Int) { x > 0 }"); line("inhale (use() && M(x))", "\ndefine M(a) (a == a)")
        // A line that is something else in the table of the problem, or not in the method.
        unfit(fine.change("shapes") { it.with(definitions = listOf(12, 19)) }, "19 line 19 is said to be a definitions line of the method shapes\$\$proof, and it is the check 'ensures of shapes'")
        unfit(fine.change("shapes") { it.with(definitions = listOf(11)) }, "11 a definitions line has to be one 'inhale' of a fact and nothing else: of a name, of a call, or of a term in parentheses; line 11 of the method shapes\$\$proof is: var y: Int := 0")
        unfit(fine.change("shapes") { it.with(definitions = listOf(12, 23)) }, "23 line 23 is said to be a definitions line of the method shapes\$\$proof, which is the lines 9 to 20")
        unfit(fine.change("shapes") { it.with(definitions = listOf(7)) }, "7 line 7 is said to be a definitions line of the method shapes\$\$proof, which is the lines 9 to 20")
        unfit(fine.change("shapes") { it.with(definitions = listOf(0, 77)) }, "1 line 0 is said to be a definitions line of the method shapes\$\$proof, which is the lines 9 to 20", "1 line 77 is said to be a definitions line of the method shapes\$\$proof, which is the lines 9 to 20")
        // The same line of the other method is one, if the problem says so.
        check(dir, fine.change("other") { it.with(definitions = listOf(23)) }, into = "other").accepted()
    }

    private val attack = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method attack$$proof(x: Int)   // plain first
        {
          var y: Int := 0
          LINE
          assert y == 0   // Core.kt:5:5 ensures of attack
        }
    """

    /**
     * Viper takes two statements in one line. With this line, `y` is 1 where the claim says that it is 0; without it, `y` stays 0. A
     * checker that only looked at the first word of the line would try the form without it first, and call the function proved.
     */
    @Test fun `a line with a statement behind its inhale is no definitions line`() {
        fun asked(line: String) = problem(attack.trimIndent().replace("LINE", line))
        val c = check(dir, asked("inhale true y := y + 1   // definitions"))
        assertEquals(listOf("${c.file("Gen.vpr")}:7:1 internal error: the Viper problem does not fit together: a definitions line has to be one 'inhale' of a fact and nothing else: " +
            "of a name, of a call, or of a term in parentheses; line 7 of the method attack\$\$proof is: inhale true y := y + 1   // definitions"), c.heads)
        assertFalse(c.proved); assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        // The same code in two lines: only the assumption can be left out, and the claim fails in both forms.
        val two = check(dir, asked("inhale true   // definitions\n  y := y + 1"), into = "two").rejected("$CORE:5:5 cannot prove in attack: ensures of attack")
        assertEquals(listOf("  failed checks: attack\$\$proof in line 9", "  failed checks: attack\$\$proof in line 9", "result: not proved; failed checks that stand: attack\$\$proof in line 9"), two.attempts.filter { "failed checks" in it })
        // Without the assignment the claim is true.
        check(dir, asked("inhale true   // definitions"), into = "fine").accepted()
    }

    private val goes = $$$"""
        domain D {
          function p(x: Int): Bool
          function use(): Bool
          axiom { use() ==> (forall x: Int :: { p(x) } p(x)) }
        }
        method sanity$() {
          assert false   // sanity
        }
        method on$$proof(x: Int)
        {
          inhale use()   // definitions
          NEXT
          assert CLAIM   // Core.kt:5:5 ensures of on
        }
    """

    private val kinds = $$$"""
        domain D {
          function p(x: Int): Bool
          function use(): Bool
          axiom { use() ==> (forall x: Int :: { p(x) } p(x)) }
        }
        method sanity$() {
          assert false   // sanity
        }
        method kinds$$proof(x: Int, c: Bool)
        {
          var y: Int
          inhale use()   // definitions
          var z: Int
          inhale use()   // definitions
          inhale use()   // definitions
          y := 1
          inhale use()   // definitions
          if (c) {
            inhale use()   // definitions
          }
          inhale use()   // definitions
          goto end$
          inhale use()   // definitions
          label end$
          inhale use()   // definitions
          // a note, and a line with nothing in it

          assert p(x) && y == 1   // Core.kt:5:5 ensures of kinds
          inhale use()   // definitions
        }
    """

    /**
     * Viper wants nothing between two statements, and a term can go over lines. Here the term of the definitions line goes on in the
     * next line. As the method is written it assumes `use() ==> false`, which is that `use()` is false. In the other form it assumes
     * `true ==> false`, and after that every claim holds: a checker that ran this would find the claim proved in the second attempt.
     */
    @Test fun `a definitions line whose term goes on in the next line is not accepted`() {
        fun asked(next: String, claim: String = "x > 0") = problem(goes.trimIndent().replace("NEXT", next).replace("CLAIM", claim))
        val begin = "behind a definitions line, a statement has to begin that this checker knows ('}', var, inhale, assert, if, goto, label or an assignment), so that the term of the line ends there; behind line 11 of the method on\$\$proof comes:"
        fun unfit(next: String, comes: String = next) {
            val c = check(dir, asked(next), into = "unfit")
            assertEquals(listOf("${c.file("Gen.vpr")}:11:1 internal error: the Viper problem does not fit together: $begin $comes"), c.heads, next)
            assertFalse(c.proved); assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        }
        unfit("==> false")
        // Everything else that a term can go on with: signs, and words that stand between two terms.
        for (next in listOf("|| true", "&& false", "== true", "? true : false", "(x)", "[0]", ".f", "+ 1", "- 1", "<==> false", "--* true", "in Set(true)", "union x", "subset x")) unfit(next)
        // And what this checker does not know as the beginning of a statement in a method, whatever Viper makes of it.
        for (next in listOf("x", "1", "true", "other(x)", "assume true", "exhale true", "labels(x)", "asserted(x)", "iffy", "variable")) unfit(next)
        // Lines without code are no end of a term: what counts is the next line that has code.
        unfit("// a note\n\n  ==> false", "==> false")
        // Lines of the method that stop behind the definitions line have no such beginning either.
        val cut = asked("inhale true"); val c = check(dir, cut.change("on") { it.with(last = 11) }, into = "cut")
        assertEquals(listOf("9 the lines 9 to 11 are not the method on\$\$proof and nothing else: the brace that opens first does not close in them", "13 the check 'ensures of on' in line 13 is in no method of a function", "11 $begin nothing of the method")
            .map { "${c.file("Gen.vpr")}:${it.substringBefore(' ')}:1 internal error: the Viper problem does not fit together: ${it.substringAfter(' ')}" }, c.heads)

        // With a statement in the next line, the term ends where its line ends. The claim is false, and it fails in both forms.
        val two = check(dir, asked("inhale true"), into = "two").rejected("$CORE:5:5 cannot prove in on: ensures of on")
        assertEquals(listOf("  failed checks: on\$\$proof in line 13", "  failed checks: on\$\$proof in line 13", "result: not proved; failed checks that stand: on\$\$proof in line 13"), two.attempts.filter { "failed checks" in it })
        // A name that only begins like a word of Viper is a name, and an assignment to it a statement.
        check(dir, asked("var vary: Bool\n  inhale use()   // definitions\n  vary := x > 0 ==> false\n  inhale x > 0"), into = "names").accepted()
        // What the definitions prove is proved.
        check(dir, asked("inhale true", "p(x)"), into = "fine").accepted()

        // Every beginning that this checker knows, behind a definitions line: Silicon takes the method in both forms. The claim needs
        // the definitions, so with the other form first there are two attempts.
        val all = problem(kinds); val lines = all.functions.single().definitions
        assertEquals(listOf(12, 14, 15, 17, 19, 21, 23, 25, 29), lines, "the problem of this test is not the one it should be")
        check(dir, all, into = "kinds").accepted()
        val plain = check(dir, all.change("kinds") { it.with(plainFirst = true) }, into = "kinds-plain").accepted()
        assertEquals(listOf("  failed checks: kinds\$\$proof in line 28", "  failed checks: none", "result: every function is proved; failed checks that stand: none"), plain.attempts.filter { "failed checks" in it })
        // In the form without them, each of these lines is a statement that assumes nothing, at the place of the old one.
        val form = plain.file("Gen-1.vpr").readText().lines(); val program = all.program.lines()
        assertEquals(program.size, form.size); assertEquals(lines, program.indices.filter { form[it] != program[it] }.map { it + 1 })
        assertEquals(lines.map { (if (it == 19) "    " else "  ") + "inhale true   // left out in this attempt: inhale use()   // definitions" }, lines.map { form[it - 1] })
    }

    private val halves = $$$"""
        domain D {
          function use(): Bool
        }
        method sanity$() {
          assert false   // sanity
        }
        method two$() returns (p: Int, q: Int)
          ensures p == 1
        {
          p := 1
          q := 2
        }
        method halves$$proof(x: Int)   // plain first
        {
          var a: Int
          var b: Int
          FIRST
          inhale use()   // definitions
          SECOND
          assert a == 1   // Core.kt:5:5 ensures of halves
        }
    """

    /**
     * A definitions line that is left out stays a statement. Here it stands between the two halves of a call, so the program as it is
     * written is no Viper. With a comment in its place, the halves would be one statement, `a, b := two$()`, and the claim would be
     * proved by the first attempt, which is the only one: nobody would ever give Silicon the program as written.
     */
    @Test fun `a definitions line between two halves of a statement is an error in both forms`() {
        fun asked(first: String, second: String) = problem(halves.replace("FIRST", first).replace("SECOND", second))
        val split = asked("a,", "b := two\$()")
        assertEquals(listOf(18), split.functions.single().definitions, "the problem of this test is not the one it should be")
        // What Silicon says about a statement where a name has to be, with the first letters of what it found there.
        fun said(c: Checked, found: String) = "${c.file("Gen.vpr")}:18:3 internal error: the generated Viper does not check: Parse error: Expected (fieldAcc | funcApp | idnuse):18:3, found \"$found\". " +
            "Occurred while parsing: annotated:13:1 / methodDecl:13:8 / stmtBlock:14:1 / braces:14:1 / delimitedTrailing:15:3 / stmt:17:3 / assign:17:3 / delimited:17:3 / assignTarget:18:3"
        val plain = check(dir, split, into = "plain")
        assertEquals(listOf(said(plain, "inhale tru")), plain.heads); assertFalse(plain.proved)
        assertEquals("  inhale true   // left out in this attempt: inhale use()   // definitions", plain.file("Gen-1.vpr").readLines()[17])
        assertEquals(listOf("attempt 1: Gen-1.vpr, command.txt, silicon.txt", "  without their definitions lines: halves\$\$proof", "  the answer of Silicon is worth nothing: see the errors of the build"), plain.attempts)
        // As written first, Silicon says the same about the same place.
        val written = check(dir, split.change("halves") { it.with(plainFirst = false) }, into = "written")
        assertEquals(listOf(said(written, "inhale use")), written.heads); assertFalse(written.proved)
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
        // The call in one line: one attempt without the definitions proves the claim.
        val whole = check(dir, asked("a, b := two\$()", "b := 2"), into = "whole").accepted()
        assertEquals(listOf("attempt 1: Gen-1.vpr, command.txt, silicon.txt", "  without their definitions lines: halves\$\$proof", "  failed checks: none", "result: every function is proved; failed checks that stand: none"), whole.attempts)
    }

    private val ranges = $$$"""
        domain D {
          function use(): Bool
        }
        method sanity$() {
          assert false   // sanity
        }
        method m$$proof(x: Int)
        {
          var y: Int
          y := 1
          y := 0
          inhale use()   // definitions
          assert CLAIM   // Core.kt:5:5 ensures of m
        }
        method far$$proof(x: Int)
        {
          assert x == x   // Core.kt:15:5 ensures of far
        }
        method near$$proof(x: Int)
        {
        }
        // the end
    """

    /**
     * The second attempt leaves a method out by its lines. Here the tables lie about three methods, and agree with each other: the
     * lines of `near` are said to be the assignment `y := 0` in the method of `m`, and the method of `near` is said to be a part of
     * the one of `far`. Every method has its result in the first attempt, and the claim `y != 0` fails there. The second attempt, which
     * tries `m` again, would have a comment in the place of that assignment, and in it the claim holds.
     */
    @Test fun `the lines of a function have to be its method and nothing else`() {
        val wrong = problem(ranges.replace("CLAIM", "y != 0")); val (m, far, near) = wrong.functions
        assertEquals(listOf(7..14, 15..18, 19..21), wrong.functions.map { it.first..it.last }, "the problem of this test is not the one it should be")
        fun unfit(problem: ViperProblem, vararg flaws: String) {
            val c = check(dir, problem, into = "unfit")
            assertEquals(flaws.map { "${c.file("Gen.vpr")}:${it.substringBefore(' ')}:1 internal error: the Viper problem does not fit together: the lines ${it.substringAfter(' ')}" }, c.heads); assertFalse(c.proved)
            assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        }
        unfit(wrong.with(functions = listOf(m.with(first = 12), far.with(last = 21), near.with(first = 11, last = 11))),
            "12 12 to 14 are not the method m\$\$proof and nothing else: line 12 has to start with 'method m\$\$proof('",
            "15 15 to 21 are not the method far\$\$proof and nothing else: the brace that opens first closes in line 18, and that is not the end of line 21",
            "11 11 to 11 are not the method near\$\$proof and nothing else: line 11 has to start with 'method near\$\$proof('")
        // Lines that are less than the method, more than it, or the method of another name.
        unfit(wrong.change("m") { it.with(last = 13) }, "7 7 to 13 are not the method m\$\$proof and nothing else: the brace that opens first does not close in them")
        unfit(wrong.change("near") { it.with(last = 22) }, "19 19 to 22 are not the method near\$\$proof and nothing else: the brace that opens first closes in line 21, and that is not the end of line 22")
        unfit(wrong.change("m") { it.with(first = 8) }, "8 8 to 14 are not the method m\$\$proof and nothing else: line 8 has to start with 'method m\$\$proof('")
        unfit(wrong.with(functions = listOf(korrekt.viper.ViperFunction(far.method, m.readable, CORE, 10, 7, 14, listOf(12)), korrekt.viper.ViperFunction(m.method, far.readable, CORE, 20, 15, 18), near)),
            "7 7 to 14 are not the method far\$\$proof and nothing else: line 7 has to start with 'method far\$\$proof('", "15 15 to 18 are not the method m\$\$proof and nothing else: line 15 has to start with 'method m\$\$proof('")
        unfit(wrong.with(functions = listOf(m, far, korrekt.viper.ViperFunction("near\$\$pro", near.readable, CORE, 30, 19, 21))), "19 19 to 21 are not the method near\$\$pro and nothing else: line 19 has to start with 'method near\$\$pro('")
        // Something else in the first line or in the last one: it would be gone with the method.
        unfit(wrong.with(program = wrong.program.replace("method far", "domain E { } method far")), "15 15 to 18 are not the method far\$\$proof and nothing else: line 15 has to start with 'method far\$\$proof('")
        unfit(wrong.with(program = wrong.program.replace("}\nmethod near", "} domain E { }\nmethod near")), "15 15 to 18 are not the method far\$\$proof and nothing else: the brace that opens first closes in line 18, and that is not the end of line 18")
        // Braces that are not the ones of a body.
        unfit(wrong.with(program = wrong.program.replace("method near\$\$proof(x: Int)\n{", "method near\$\$proof(x: Int) requires forall i: Int :: { i + 1 } i + 1 > i\n{")),
            "19 19 to 21 are not the method near\$\$proof and nothing else: the brace that opens first, in line 19, is the one of a trigger")
        unfit(wrong.with(program = wrong.program.replace("method near\$\$proof(x: Int)\n{", "method near\$\$proof(x: Int)\n}")), "19 19 to 21 are not the method near\$\$proof and nothing else: a brace closes in line 20 that these lines do not open")

        // With the lines that the methods have, the claim fails in both attempts, as it should: `y` is 0.
        val honest = check(dir, wrong, into = "honest").rejected("$CORE:5:5 cannot prove in m: ensures of m")
        assertEquals(listOf("  failed checks: m\$\$proof in line 13", "  failed checks: m\$\$proof in line 13", "result: not proved; failed checks that stand: m\$\$proof in line 13"), honest.attempts.filter { "failed checks" in it })
        assertEquals(listOf("// not in this attempt"), honest.file("Gen-2.vpr").readLines().subList(14, 21).distinct())
        check(dir, problem(ranges.replace("CLAIM", "y == 0")), into = "right").accepted()
        // A contract in front of the body, and a body that begins in the first line, are a method all the same.
        val other = problem(ranges.trimIndent().replace("CLAIM", "y == 0").replace("method far\$\$proof(x: Int)\n", "method far\$\$proof(x: Int)\n  requires x > 0\n").replace("method near\$\$proof(x: Int)\n{", "method near\$\$proof(x: Int) {"))
        assertEquals(listOf(7..14, 15..19, 20..21), other.functions.map { it.first..it.last }, "the problem of this test is not the one it should be")
        check(dir, other, into = "contract").accepted()
    }

    private val returns = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method b$$proof(x: Int)
        {
          // a note about b
          assert x == x   // Core.kt:15:5 ensures of b
        }
        method a$$proof(x: Int)
        {
          inhale true   // definitions
          assert CLAIM   // Core.kt:5:5 ensures of a
          assert x >= x   // Core.kt:6:5 overflow
        }
    """

    /**
     * Silicon ends a line at a carriage return, and the tables of a problem do not. With one in the method `b`, Silicon names line 13
     * for the claim of line 12, and line 13 is a check of the same method. In the second attempt `b` is left out, and its carriage
     * return with it, so there Silicon names line 12. A checker that ran this would find no check that failed in both attempts, and
     * the claim `x > 1` would be proved.
     */
    @Test fun `a program with a carriage return that ends no line is not run`() {
        val wrong = problem(returns.replace("CLAIM", "x > 1")); val right = problem(returns.replace("CLAIM", "x > 1 || x <= 1"))
        assertEquals(listOf(7, 12, 13), wrong.checks.map { it.at }, "the problem of this test is not the one it should be")
        fun unfit(line: Int, how: (String) -> String) {
            val c = check(dir, wrong.with(program = how(wrong.program)), into = "unfit")
            assertEquals(listOf("${c.file("Gen.vpr")}:$line:1 internal error: the Viper problem does not fit together: line $line of the program has a carriage return without a line feed behind it, " +
                "which Silicon takes for the end of a line: the lines behind it would not be the lines of the checks"), c.heads)
            assertFalse(c.proved); assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        }
        unfit(6) { it.replace("a note", "a\rnote") }
        unfit(7) { it.replace("ensures of b\n", "ensures of b\r\r\n") }
        unfit(8) { it.replace("ensures of b\n", "ensures of b\n\r") }
        unfit(11) { it.replace("inhale true", "inhale true\r") }
        unfit(15) { it + "\r" }
        // Without it, and with one in front of each line feed, the lines are the same for Silicon, and the claim fails in both attempts.
        val both = listOf("  failed checks: a\$\$proof in line 12", "  failed checks: a\$\$proof in line 12", "result: not proved; failed checks that stand: a\$\$proof in line 12")
        for ((name, how) in listOf<Pair<String, (String) -> String>>("feeds" to { it }, "returns" to { it.replace("\n", "\r\n") }, "some" to { it.replace("ensures of b\n", "ensures of b\r\n").replace("{\n", "{\r\n") })) {
            val c = check(dir, wrong.with(program = how(wrong.program)), into = name).rejected("$CORE:5:5 cannot prove in a: ensures of a")
            assertEquals(both, c.attempts.filter { "failed checks" in it }, name)
            assertEquals(how(wrong.program), c.file("Gen.vpr").readText(), name)
            check(dir, right.with(program = how(right.program)), into = "$name-right").accepted()
        }
    }

    private val comments = $$$"""
        domain D {
          function f(x: Int): Int
          function use(): Bool
        }
        method sanity$() {
          assert false   // sanity
        }
        method a$$proof(x: Int)
        {
          FIRST   // definitions
          SECOND
          assert f(x) == 0   // Core.kt:5:5 ensures of a
        }
        LAST
    """

    /**
     * The program of an attempt has other text in the place of some lines. A comment that goes over lines, or a text in quotes, could
     * begin in such a line. Here it begins in a definitions line, and the `inhale false` in the next line is inside of it as the
     * program is written. In the other form the definitions line is behind `//`, the comment begins no more, and the `inhale false`
     * is code: a checker that ran this would find the claim proved in the second attempt. An annotation is refused with them.
     */
    @Test fun `a program with a comment or a text that can go over lines is not run`() {
        fun asked(first: String, second: String, last: String = "// the end") = problem(comments.replace("FIRST", first).replace("SECOND", second).replace("LAST", last))
        fun unfit(problem: ViperProblem, line: Int, text: String) {
            val c = check(dir, problem, into = "unfit")
            assertEquals(listOf("${c.file("Gen.vpr")}:$line:1 internal error: the Viper problem does not fit together: the program has a comment between /* and */, a text in quotes or an annotation, which this checker does not read, in line $line: $text"), c.heads)
            assertFalse(c.proved); assertFalse(c.file("silicon.txt").exists(), "Silicon ran")
        }
        unfit(asked("inhale (use() /* )", "inhale false // */ )"), 10, "inhale (use() /* )   // definitions")
        unfit(asked("inhale (@note(\" ))", "inhale false // \") use())"), 10, "inhale (@note(\" ))   // definitions")
        // One that ends in its line is refused as well: this checker does not read them at all.
        unfit(asked("inhale use()", "inhale true", "/* a comment */"), 14, "/* a comment */")
        unfit(asked("inhale use()", "inhale true", "@note(\"a text\") method last() { }"), 14, "@note(\"a text\") method last() { }")
        // An annotation is a part of the method behind it and outside of the lines of its function. An attempt without that method
        // would leave it to the next one. Silicon takes one without a text in quotes, so the quotes are not what refuses it.
        unfit(problem(comments.trimIndent().replace("}\nmethod a\$\$proof", "} @moreJoins()\nmethod a\$\$proof").replace("FIRST", "inhale use()").replace("SECOND", "inhale true").replace("LAST", "// the end")), 7, "} @moreJoins()")
        unfit(asked("inhale use()", "inhale true", "@exhaleMode() method last() { }"), 14, "@exhaleMode() method last() { }")
        // In a comment that ends with its line, these signs mean nothing: the second line is code in both forms. With `inhale false`
        // in it the claim holds as written already, and without, it fails in both attempts.
        check(dir, asked("inhale (use())   // /* \" @moreJoins()", "inhale false // */ \")", "// @exhaleMode()"), into = "hidden").accepted()
        val both = check(dir, asked("inhale (use())   // /* \" @moreJoins()", "inhale true // */ \")", "// @exhaleMode()"), into = "there").rejected("$CORE:5:5 cannot prove in a: ensures of a")
        assertEquals(listOf("  failed checks: a\$\$proof in line 12", "  failed checks: a\$\$proof in line 12", "result: not proved; failed checks that stand: a\$\$proof in line 12"), both.attempts.filter { "failed checks" in it })
    }

    @Test fun `a result is not used again for other definitions lines, another first form or other nets`() {
        fun kept() = File(dir, "cache/proved").listFiles().orEmpty().count { it.extension == "txt" }
        fun Checked.fresh() = apply { assertFalse("reused" in report, report); assertTrue(file("silicon.txt").exists()) }
        fun Checked.reused() = apply { assertTrue(", result reused\n" in report, report); assertFalse(file("silicon.txt").exists()); assertEquals(listOf("Gen.vpr", "checks.txt"), files) }
        val asked = forms(lost)
        val first = check(dir, asked, small, into = "first").accepted().fresh()
        assertEquals(first.report.replaceFirst("\n", ", result reused\n"), check(dir, asked, small, into = "second").accepted().reused().report)
        // The same program whose line may not be left out is another problem, and this one is not proved.
        check(dir, asked.change("lost") { it.with(definitions = emptyList()) }, small, into = "one-form").rejected("$CORE:21:5 cannot prove in lost: ensures of lost")
        // The other form first: the verdict is the same, and it is found anew.
        check(dir, asked.change("lost") { it.with(plainFirst = true) }, small, into = "plain").accepted().fresh()
        check(dir, asked.change("lost") { it.with(plainFirst = true) }, small, into = "plain-again").accepted().reused()
        assertEquals(2, kept())
        // The limit for the questions on the way is part of what a verdict depends on.
        check(dir, asked, small, "viper.check" to "99", into = "check").accepted().fresh()
        check(dir, asked, small, "viper.check" to "99", into = "check-again").accepted().reused()
        // A net less: the same program is another problem then, and one that is not in order, because a check that nobody named fails.
        val net = problem(nets.replace("FACT", "g(x) >= g(x)"))
        check(dir, net, into = "nets").accepted().fresh(); check(dir, net, into = "nets-again").accepted().reused()
        check(dir, net.with(nets = listOf(13)), into = "net").rejected("${File(dir, "net/Gen.vpr")}:10:10 internal error: the generated Viper does not check: Assert might fail. Assertion false might not hold.")
        assertEquals(4, kept())
    }
}
