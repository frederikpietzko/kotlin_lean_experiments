package korrekt.viper.checker

import korrekt.viper.VIPER_VERSION
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * What the checker makes of two attempts, whatever Silicon says in them: which methods the second one has and in which form, which
 * failures stand, what the time limit does, and that the second answer is read as strictly as the first one. The Silicon of these
 * tests only plays, so each of its answers is exactly the one that a test needs. The same with the real one is in [ViperAttemptsTest].
 */
class ViperProtocolTest {
    @TempDir lateinit var dir: File

    private val fake by lazy { fakeTools(dir, "fake") }
    private val a = "a\$\$proof"; private val b = "b\$\$proof"; private val c = "c\$\$proof"
    /** `a` and `b` have definitions lines, and `b` is tried without them first. `c` has one form. */
    private val asked = problem($$$"""
        method sanity$() {
          assert false   // sanity
        }
        method a$$proof(x: Int)
        {
          inhale use()   // definitions
          assert x > 1 && x > 11   // Core.kt:5:5 ensures of a
          assert x > 2   // Core.kt:6:5 overflow
        }
        method b$$proof(x: Int)   // plain first
        {
          inhale use()   // definitions
          inhale (more() && use())   // definitions
          assert x > 3   // Core.kt:15:5 ensures of b
        }
        method c$$proof(x: Int)
        {
          assert x > 4   // Core.kt:25:5 ensures of c
        }
        method net$() {
          assert false   // net
        }
    """)
    private val gen get() = File(dir, "work/Gen.vpr")
    private val note = "\n  no proof found: the claim may be false, or it needs a stronger contract or invariant"
    private fun late(seconds: Int) = "\n  no proof found, and a second attempt had no result when the time limit of $seconds s was over: the claim may be false, or it needs a stronger contract or invariant, or more time"

    private val sanity = Said.failed("sanity\$", 2 to "false"); private val net = Said.failed("net\$", 21 to "false")
    private fun ok(method: String) = method to emptyList<Pair<Int, String>>()
    private fun bad(method: String, vararg errors: Pair<Int, String>) = method to errors.toList()
    private fun member(result: Pair<String, List<Pair<Int, String>>>) = if (result.second.isEmpty()) Said.ok(result.first) else Said.failed(result.first, *result.second.toTypedArray())
    /** What Silicon says about a program with these methods of functions, each with the checks that failed in it, when it comes to an end. */
    private fun said(vararg methods: Pair<String, List<Pair<Int, String>>>) = Said.banner + sanity + methods.joinToString("") { member(it) } + net +
        Said.list(*(listOf(2 to "false") + methods.flatMap { it.second }.distinct() + listOf(21 to "false")).toTypedArray())
    /** A first attempt in which a check of `a` and the check of `b` fail. */
    private val first = Played(said(bad(a, 7 to "x > 1"), bad(b, 14 to "x > 3"), ok(c)))
    private fun play(vararg runs: Played, settings: Array<Pair<String, String?>> = emptyArray(), into: String = "work", checker: ViperChecker = ViperChecker()) = played(dir, fake, asked, runs.toList(), *settings, into = into, checker = checker)
    private fun Checked.accepted() = apply { assertEquals(emptyList<String>(), texts); assertTrue(proved); assertTrue(report.startsWith("3 functions proved (3 automatically, 0 by hand) in "), report) }
    private fun Checked.rejected(vararg heads: String) = apply { assertEquals(heads.toList(), this.heads); assertFalse(proved); assertEquals("", report) }
    /** The errors of a run whose second answer is worth nothing: all of them are about that answer. */
    private fun internal(c: Checked, vararg errors: String) = c.rejected(*errors.map { "$gen:" + it.replaceFirst(" ", " internal error: the generated Viper does not check in attempt 2 (see silicon-2.txt): ") }.toTypedArray())
    /** The errors of a run whose second answer is no verdict: they do not say that the generated Viper is wrong. */
    private fun none(c: Checked, vararg errors: String) = c.rejected(*errors.map { "$gen:" + it.replaceFirst(" ", " internal error: Silicon gave no verdict in attempt 2, so nothing is proved (what it wrote is in silicon-2.txt): ") }.toTypedArray())

    @Test fun `the second attempt has the methods with a failed check in their other form, and no other method`() {
        val c = play(first, Played(said(ok(a), ok(b)))).accepted()
        // Two runs of Silicon, each with a program of its own, and everything about them is left in the work directory.
        assertEquals(listOf("Gen-1.vpr", "Gen-2.vpr"), ran(dir))
        assertEquals(listOf("Gen-1.vpr", "Gen-2.vpr", "Gen.vpr", "attempts.txt", "checks.txt", "command-2.txt", "command.txt", "silicon-2.txt", "silicon.txt"), c.files)
        val program = asked.program.lines()
        assertEquals(asked.program, c.file("Gen.vpr").readText())
        // First everything, `b` without its definitions because the problem wants that form first: a line that is left out stays a
        // statement, one that assumes nothing, and has the same place in its line.
        assertEquals(program.mapIndexed { i, line -> if (i + 1 in 12..13) "  inhale true   // left out in this attempt: " + line.trim() else line }, c.file("Gen-1.vpr").readText().lines())
        assertEquals("  inhale true   // left out in this attempt: inhale (more() && use())   // definitions", c.file("Gen-1.vpr").readLines()[12])
        // Then `a` without its line and `b` with its lines; `c` is no part of it, and the checks that must fail are.
        assertEquals(program.mapIndexed { i, line -> when (i + 1) { 6 -> "  inhale true   // left out in this attempt: inhale use()   // definitions"; in 16..19 -> "// not in this attempt"; else -> line } }, c.file("Gen-2.vpr").readText().lines())
        assertTrue(c.file("command.txt").readText().endsWith(" --reportPartialResults ${c.file("Gen-1.vpr")}\n") && c.file("command-2.txt").readText().endsWith(" --reportPartialResults ${c.file("Gen-2.vpr")}\n"))
        assertTrue("(Gen-1.vpr@14.10--14.15)" in c.file("silicon.txt").readText() && "(Gen-2.vpr@21.10--21.15)" in c.file("silicon-2.txt").readText())
        assertEquals(listOf(
            "attempt 1: Gen-1.vpr, command.txt, silicon.txt",
            "  without their definitions lines: b\$\$proof",
            "  failed checks: a\$\$proof in line 7; b\$\$proof in line 14",
            "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt",
            "  only the methods: a\$\$proof, b\$\$proof",
            "  without their definitions lines: a\$\$proof",
            "  failed checks: none",
            "result: every function is proved; failed checks that stand: none"), c.attempts)
        // Only `b` failed: the second attempt is `b` alone, as it is written.
        val one = play(Played(said(ok(a), bad(b, 14 to "x > 3"), ok(this.c))), Played(said(ok(b))), into = "one").accepted()
        assertEquals(program.mapIndexed { i, line -> if (i + 1 in 4..9 || i + 1 in 16..19) "// not in this attempt" else line }, one.file("Gen-2.vpr").readText().lines())
        assertEquals(listOf("attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt", "  only the methods: b\$\$proof", "  failed checks: none"), one.attempts.subList(3, 6))
    }

    @Test fun `a first attempt without a failure is the only one`() {
        val c = play(Played(said(ok(a), ok(b), ok(this.c)))).accepted()
        assertEquals(listOf("Gen-1.vpr"), ran(dir))
        assertEquals(listOf("Gen-1.vpr", "Gen.vpr", "attempts.txt", "checks.txt", "command.txt", "silicon.txt"), c.files)
        assertEquals(listOf("attempt 1: Gen-1.vpr, command.txt, silicon.txt", "  without their definitions lines: b\$\$proof", "  failed checks: none", "result: every function is proved; failed checks that stand: none"), c.attempts)
    }

    /** A function without definitions lines has one form. A second run could only say the same, so there is none for it. */
    @Test fun `a function without definitions lines that fails is not tried again`() {
        val alone = play(Played(said(ok(a), ok(b), bad(c, 18 to "x > 4")))).rejected("$CORE:25:5 cannot prove in c: ensures of c")
        assertEquals("cannot prove in c: ensures of c\n  claim: x > 4$note", alone.texts[0])
        assertEquals(listOf("Gen-1.vpr"), ran(dir)); assertFalse(alone.file("silicon-2.txt").exists())
        assertEquals("result: not proved; failed checks that stand: c\$\$proof in line 18", alone.attempts.last())
        // With a function that has another form, that one is tried again, alone, and the failure of `c` stands.
        val more = play(Played(said(bad(a, 8 to "x > 2"), ok(b), bad(c, 18 to "x > 4"))), Played(said(ok(a))), into = "more").rejected("$CORE:25:5 cannot prove in c: ensures of c")
        assertEquals(listOf("Gen-1.vpr", "Gen-2.vpr"), ran(dir, "more"))
        assertEquals(listOf("  only the methods: a\$\$proof", "  without their definitions lines: a\$\$proof", "  failed checks: none", "result: not proved; failed checks that stand: c\$\$proof in line 18"), more.attempts.takeLast(4))
        // The same problem without the marks at the lines of `a`: nothing has another form.
        val none = played(dir, fake, asked.change("a") { it.with(definitions = emptyList()) }, listOf(Played(said(bad(a, 8 to "x > 2"), ok(b), ok(c)))), into = "none").rejected("$CORE:6:5 cannot prove in a: overflow")
        assertEquals(listOf("Gen-1.vpr"), ran(dir, "none")); assertEquals("cannot prove in a: overflow\n  claim: x > 2$note", none.texts[0])
    }

    @Test fun `a check has failed if it failed in both attempts`() {
        // Two kept checks of one method. The first one fails as written and the second one without the definitions: both are proved.
        play(Played(said(bad(a, 7 to "x > 1"), ok(b), ok(c))), Played(said(bad(a, 8 to "x > 2")))).accepted()
        // The same check fails in both. A check is its line: it is one error, whichever part of its claim failed and on however many
        // ways, and what is reported as its claim is what the first attempt could not prove.
        val both = play(Played(said(bad(a, 7 to "x > 1", 7 to "x > 1", 8 to "x > 2"), ok(b), ok(c))), Played(said(bad(a, 7 to "x > 11", 7 to "x > 11"))), into = "both").rejected("$CORE:5:5 cannot prove in a: ensures of a")
        assertEquals("cannot prove in a: ensures of a\n  claim: x > 1$note", both.texts[0])
        assertEquals(listOf("  failed checks: a\$\$proof in line 7, 8", "  failed checks: a\$\$proof in line 7", "result: not proved; failed checks that stand: a\$\$proof in line 7"), both.attempts.filter { "failed checks" in it })
        // Both parts of the claim in the first attempt, and both checks in both attempts.
        val all = play(Played(said(bad(a, 7 to "x > 1", 7 to "x > 11", 8 to "x > 2"), ok(b), ok(c))), Played(said(bad(a, 8 to "x > 2", 7 to "x > 11"))), into = "all")
            .rejected("$CORE:5:5 cannot prove in a: ensures of a", "$CORE:6:5 cannot prove in a: overflow")
        assertEquals(listOf("cannot prove in a: ensures of a\n  claim: x > 1; x > 11", "cannot prove in a: overflow\n  claim: x > 2$note"), all.texts)
        // A check that fails in the second attempt only has not failed: the first attempt proved it.
        play(Played(said(ok(a), bad(b, 14 to "x > 3"), ok(c))), Played(said(ok(b))), into = "b").accepted()
        play(Played(said(bad(a, 7 to "x > 1"), bad(b, 14 to "x > 3"), ok(c))), Played(said(bad(a, 8 to "x > 2"), bad(b, 14 to "x > 3"))), into = "mixed").rejected("$CORE:15:5 cannot prove in b: ensures of b")
    }

    @Test fun `the second answer of Silicon is read as strictly as the first one`() {
        // Text that Silicon never writes about a program in order.
        none(play(first, Played(Said.banner + "a warning\n" + sanity + Said.ok(a) + Said.ok(b) + net + Said.list(2 to "false", 21 to "false"))), "1:1 it wrote something that is no result: a warning")
        // A result for a method that is not in the program of this attempt, or none for one that is, or two.
        internal(play(first, Played(said(ok(a), ok(b), ok(c)))), "16:1 Silicon has a result for the method $c of bank.core.c, which is not in the program of this attempt")
        internal(play(first, Played(said(ok(a)))), "10:1 Silicon has no result for the method $b of bank.core.b")
        internal(play(first, Played(said(ok(a), ok(b), ok(b)))), "10:1 Silicon has 2 results for the method $b of bank.core.b")
        // An error at a check of a method that is not in the program.
        internal(play(first, Played(Said.banner + sanity + Said.ok(a) + Said.ok(b) + net + Said.list(2 to "false", 18 to "x > 4", 21 to "false"))), "18:10 Assert might fail. Assertion x > 4 might not hold.")
        // What it says about a method is not what its list says.
        internal(play(first, Played(Said.banner + sanity + Said.failed(a, 7 to "x > 1") + Said.ok(b) + net + Said.list(2 to "false", 21 to "false"))),
            "4:1 Silicon reports errors in the lines [7] of the method $a, and its list of all errors has the lines [] of it")
        internal(play(first, Played(Said.banner + Said.ok(a) + Said.ok(b) + net + Said.list(2 to "false", 21 to "false"))),
            "1:1 Silicon reports errors in the lines [21] of the members of the program, and its list of all errors has the lines [2, 21]")
        // The exit code says something else than the text, and an answer without an end.
        internal(play(first, Played(said(ok(a), ok(b)), exit = 0)), "1:1 Silicon stopped with exit code 0, and reported 2 errors")
        none(play(first, Played(Said.banner + sanity + Said.ok(a), exit = 3)), "1:1 it stopped with exit code 3 and without a result")
        // Another Silicon, or none.
        assertEquals(listOf("korrekt needs the Silicon of Viper $VIPER_VERSION, which is 'Silicon 1.1-SNAPSHOT (6b540aa4@(detached))', but $fake has: Silicon 1.2 (other)"),
            play(first, Played(said(ok(a), ok(b)).replace(Said.banner, "Silicon 1.2 (other)\n"))).texts)
        assertEquals(listOf("Silicon did not run (exit code 9): it wrote nothing"), play(first).texts)
        // Each of these runs had a second attempt, and none of them proved anything or left a result behind.
        assertEquals(listOf("Gen-1.vpr", "Gen-2.vpr"), ran(dir))
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
        // The same second answer without anything wrong.
        play(first, Played(said(ok(a), ok(b)))).accepted()
    }

    /** The second attempt is another program for Z3. That its checks that must fail do fail has to show anew. */
    @Test fun `a check that must fail has to fail in each attempt`() {
        fun inconsistent(c: Checked, line: Int, where: String = "") = c.rejected("$gen:$line:1 internal error: the generated Viper is inconsistent (it proves false)$where")
        val second = " in attempt 2 (see silicon-2.txt)"
        // In the second attempt: the check of the whole program, or a net.
        inconsistent(play(first, Played(Said.banner + Said.ok("sanity\$") + Said.ok(a) + Said.ok(b) + net + Said.list(21 to "false"))), 2, second)
        inconsistent(play(first, Played(Said.banner + sanity + Said.ok(a) + Said.ok(b) + Said.ok("net\$") + Said.list(2 to "false"))), 21, second)
        // Also when Silicon is content with everything, and when the functions still have failed checks.
        play(first, Played(Said.banner + Said.ok("sanity\$") + Said.ok(a) + Said.ok(b) + Said.ok("net\$") + Said.success, exit = 0))
            .rejected("$gen:2:1 internal error: the generated Viper is inconsistent (it proves false)$second", "$gen:21:1 internal error: the generated Viper is inconsistent (it proves false)$second")
        inconsistent(play(first, Played(Said.banner + sanity + Said.failed(a, 7 to "x > 1") + Said.ok(b) + Said.ok("net\$") + Said.list(2 to "false", 7 to "x > 1"))), 21, second)
        // In the first attempt there is no second one.
        inconsistent(play(Played(Said.banner + sanity + Said.failed(a, 7 to "x > 1") + Said.ok(b) + Said.ok(c) + Said.ok("net\$") + Said.list(2 to "false", 7 to "x > 1"))), 21)
        assertEquals(listOf("Gen-1.vpr"), ran(dir))
        inconsistent(play(Played(Said.banner + Said.ok("sanity\$") + Said.ok(a) + Said.ok(b) + Said.ok(c) + net + Said.list(21 to "false"))), 2)
        // A problem that does not name the net is content with answers in which that check holds.
        val one = Played(Said.banner + sanity + Said.failed(a, 7 to "x > 1") + Said.ok(b) + Said.ok(c) + Said.ok("net\$") + Said.list(2 to "false", 7 to "x > 1"))
        val two = Played(Said.banner + sanity + Said.ok(a) + Said.ok("net\$") + Said.list(2 to "false"))
        played(dir, fake, asked.with(nets = emptyList()), listOf(one, two), into = "unnamed").accepted()
        inconsistent(play(one, two), 21)
    }

    /** The time of a build is for both attempts together: the second one gets what the first one left. */
    @Test fun `a second attempt that is stopped proves nothing, and what it said before is used`() {
        val limit = 4; val time = arrayOf<Pair<String, String?>>("timeout" to "$limit")
        fun stopped(said: String, into: String) = play(first, Played(said, stays = true), settings = time, into = into).also { assertFalse(it.proved); assertEquals(listOf("Gen-1.vpr", "Gen-2.vpr"), ran(dir, into)) }
        // Nothing came: both failures of the first attempt stand, and the note says that time was missing.
        val nothing = stopped("", "nothing").rejected("$CORE:5:5 cannot prove in a: ensures of a", "$CORE:15:5 cannot prove in b: ensures of b")
        assertEquals(listOf("cannot prove in a: ensures of a\n  claim: x > 1${late(limit)}", "cannot prove in b: ensures of b\n  claim: x > 3${late(limit)}"), nothing.texts)
        assertEquals(listOf(
            "attempt 2: Gen-2.vpr, command-2.txt, silicon-2.txt", "  only the methods: a\$\$proof, b\$\$proof", "  without their definitions lines: a\$\$proof",
            "  stopped at the time limit, so it proves nothing; no result for: a\$\$proof, b\$\$proof", "  failed checks: none",
            "result: nothing is proved, because Silicon was stopped; failed checks that stand: a\$\$proof in line 7; b\$\$proof in line 14"), nothing.attempts.drop(3))
        // It was done with `a`, which is proved in its other form, and not with `b`.
        val half = stopped(Said.banner + sanity + Said.ok(a) + Said.failed(b, 14 to "x > 3").dropLast(30), "half").rejected("$CORE:15:5 cannot prove in b: ensures of b")
        assertEquals("cannot prove in b: ensures of b\n  claim: x > 3${late(limit)}", half.texts[0])
        // It was done with `a`, whose check failed again: that is an ordinary failure, and `b` is open.
        val again = stopped(Said.banner + sanity + Said.failed(a, 7 to "x > 1"), "again").rejected("$CORE:5:5 cannot prove in a: ensures of a", "$CORE:15:5 cannot prove in b: ensures of b")
        assertEquals(listOf("cannot prove in a: ensures of a\n  claim: x > 1$note", "cannot prove in b: ensures of b\n  claim: x > 3${late(limit)}"), again.texts)
        // It said everything, about every method and at the end, and did not end. A Silicon that was stopped proves nothing.
        val all = stopped(said(ok(a), ok(b)), "all").rejected("Silicon did not come to an end within $limit s, so nothing is proved")
        assertEquals(listOf("  stopped at the time limit, so it proves nothing; no result for: no method", "  failed checks: none", "result: nothing is proved, because Silicon was stopped; failed checks that stand: none"), all.attempts.takeLast(3))
        // What a stopped Silicon wrote is read as strictly as the rest.
        stopped(Said.banner + sanity + Said.ok(a) + Said.ok(c), "strict").rejected("$dir/strict/Gen.vpr:16:1 internal error: the generated Viper does not check in attempt 2 (see silicon-2.txt): Silicon has a result for the method $c of bank.core.c, which is not in the program of this attempt")
        stopped(Said.banner + "a warning\n" + sanity, "warning").rejected("$dir/warning/Gen.vpr:1:1 internal error: Silicon gave no verdict in attempt 2, so nothing is proved (what it wrote is in silicon-2.txt): it wrote something that is no result: a warning")
        assertEquals(0L, ProcessHandle.current().descendants().count())
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
        // The same answers from a Silicon that ends: `a` and `b` are proved.
        play(first, Played(said(ok(a), ok(b))), settings = time, into = "ends").accepted()
    }

    @Test fun `the second attempt gets the time that the first one left`() {
        // The first attempt takes a second and a half of five, and the second one does not end.
        val c = play(Played(first.said, wait = 1500), Played("", stays = true), settings = arrayOf("timeout" to "5")).rejected("$CORE:5:5 cannot prove in a: ensures of a", "$CORE:15:5 cannot prove in b: ensures of b")
        assertEquals(5.0, c.allowed(1)); assertTrue(c.allowed(2) > 0.0 && c.allowed(2) <= 3.5, "the second attempt was allowed ${c.allowed(2)} s")
        assertEquals("cannot prove in b: ensures of b\n  claim: x > 3${late(5)}", c.texts[1])
        // The report counts both attempts.
        val slow = play(Played(first.said, wait = 800), Played(said(ok(a), ok(b)), wait = 800), into = "slow").accepted()
        val seconds = Regex("3 functions proved \\(3 automatically, 0 by hand\\) in (\\d+\\.\\d) s\n").find(slow.report)!!.groupValues[1].toDouble()
        assertTrue(seconds >= 1.6, slow.report); assertEquals(300.0, slow.allowed(1)); assertTrue(slow.allowed(2) <= 299.2, "${slow.allowed(2)}")
        // What it takes to get the tools ready is no part of that time. Here their Z3 needs three seconds to say which one it is.
        val tools = fakeTools(dir, "slow-tools", z3 = "Z3 version 4.16.0 - 64 bit'; sleep 3; echo '")
        val ready = played(dir, tools, asked, listOf(first, Played(said(ok(a), ok(b)))), "timeout" to "10", into = "ready").accepted()
        assertEquals(10.0, ready.allowed(1)); assertTrue(ready.allowed(2) > 7.0, "the second attempt was allowed ${ready.allowed(2)} s")
        assertTrue(Regex(" in (\\d+\\.\\d) s\n").find(ready.report)!!.groupValues[1].toDouble() >= 3.0, ready.report)
    }

    /** That happens when the first attempt ends just before the limit. For this test the clock says so. */
    @Test fun `without time left there is no second attempt, and the first one stands`() {
        // As soon as Silicon has answered for the first time, an hour has gone by.
        val late = ViperChecker().apply { clock = { System.nanoTime() + if (File(dir, "work/silicon.txt").exists()) TimeUnit.HOURS.toNanos(1) else 0L } }
        val c = play(first, Played(said(ok(a), ok(b))), checker = late).rejected("$CORE:5:5 cannot prove in a: ensures of a", "$CORE:15:5 cannot prove in b: ensures of b")
        assertEquals(listOf("cannot prove in a: ensures of a\n  claim: x > 1${late(300)}", "cannot prove in b: ensures of b\n  claim: x > 3${late(300)}"), c.texts)
        assertEquals(listOf("Gen-1.vpr"), ran(dir)); assertFalse(c.file("silicon-2.txt").exists() || c.file("Gen-2.vpr").exists())
        assertEquals(listOf("attempt 2: not run, because attempt 1 took the 300 s that both attempts have together", "result: not proved; failed checks that stand: a\$\$proof in line 7; b\$\$proof in line 14"), c.attempts.takeLast(2))
        assertEquals(emptyList<File>(), File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }, "a result was kept")
        // With a clock that goes as clocks do, the second attempt runs and proves both.
        play(first, Played(said(ok(a), ok(b))), into = "in-time").accepted()
        // A first attempt that was stopped has no second one either. What it found is reported, and what it did not get to.
        val stopped = play(Played(Said.banner + sanity + Said.failed(a, 7 to "x > 1") + Said.ok(b), stays = true), settings = arrayOf("timeout" to "2"), into = "stopped")
        stopped.rejected("$CORE:5:5 cannot prove in a: ensures of a", "$CORE:30:1 cannot prove c: the proof was not finished after 2 s, so nobody knows if it is right; split the function, or make its contract shorter")
        assertEquals("cannot prove in a: ensures of a\n  claim: x > 1${late(2)}", stopped.texts[0]); assertEquals(listOf("Gen-1.vpr"), ran(dir, "stopped"))
    }
}
