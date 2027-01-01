package korrekt.viper.checker

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** How the text of Silicon is read. The texts are what Silicon 1.1 of Viper 26.08 wrote for small programs, and variations of them that it never writes. */
class SiliconOutputTest {
    private val banner = ViperRelease.SILICON
    private fun read(text: String, whole: Boolean = true) = SiliconOutput.read(text, "Gen.vpr", whole)
    private fun text(lines: String) = lines.trimIndent() + "\n"

    private val sanity = text($$$"""
        entity_failure_message(verifier=silicon, concerning=method sanity$() { assert false }, time=23, result=Verification failed with 1 errors:
          [assert.failed:assertion.false] Assert might fail. Assertion false might not hold. (Gen.vpr@2.10--2.15)
        , cached=false)
    """)
    private val proved = text($$$"""
        entity_success_message(verifier=silicon, concerning=method twice$$proof(x: Int) returns (r: Int) requires 0 <= x { { r := x + x } }, time=20, cached=false)
    """)
    private val oneError = text("""
        Silicon found 1 error in 1.41s:
          [0] Assert might fail. Assertion false might not hold. (Gen.vpr@2.10--2.15)

    """)

    @Test fun `reads a run without errors`() {
        val out = read(text($$$"""
            Silicon 1.1-SNAPSHOT (6b540aa4@(detached))
            entity_success_message(verifier=silicon, concerning=function g(x: Int): Int requires x > 0 { x + 1 }, time=32, cached=false)
            entity_success_message(verifier=silicon, concerning=predicate P(x: Int) { x > 0 }, time=5, cached=false)
            entity_success_message(verifier=silicon, concerning=method sanity$() { assert false }, time=16, cached=false)
            entity_success_message(verifier=silicon, concerning=@moreJoins("2") @other("a", "b") method a$$proof(x: Int) returns (r: Int) requires x > 0 { { r := x } }, time=27, cached=false)
            entity_success_message(verifier=silicon, concerning=method abstract$$proof(x: Int) returns (r: Int) requires x > 0 ensures r > 0 , time=1, cached=false)
            Silicon finished verification successfully in 1.79s.
        """))
        assertEquals(banner, out.banner); assertTrue(out.finished)
        assertEquals(listOf(null, null, "sanity\$", "a\$\$proof", "abstract\$\$proof"), out.members.map { it.method })
        assertTrue(out.members.all { it.errors.isEmpty() }); assertEquals(0, out.errors.size); assertEquals(emptyList<String>(), out.strange)
        // The last method has no body, so this success says nothing about it.
        assertEquals(listOf(true, true, true, true, false), out.members.map { it.body })
    }

    @Test fun `reads the errors of each member and the list at the end`() {
        val out = read(banner + "\n" + sanity + text($$$"""
            entity_failure_message(verifier=silicon, concerning=method g$$proof(x: Int) { exhale x > 0 assert x > 1 assert (forall i: Int :: { f(i) } f(i) > 0) }, time=35, result=Verification failed with 3 errors:
              [exhale.failed:assertion.false] Exhale might fail. Assertion x > 0 might not hold. (Gen.vpr@6.10--6.15)

              [assert.failed:assertion.false] Assert might fail. Assertion x > 1 might not hold. (Gen.vpr@7.12--7.17)

              [assert.failed:assertion.false] Assert might fail. Assertion (forall i: Int :: { f(i) } f(i) > 0) might not hold. (Gen.vpr@8.10--9.15), cached=false)
            Silicon found 4 errors in 01m:05s:
              [0] Assert might fail. Assertion false might not hold. (Gen.vpr@2.10--2.15)

              [1] Exhale might fail. Assertion x > 0 might not hold. (Gen.vpr@6.10--6.15)

              [2] Assert might fail. Assertion x > 1 might not hold. (Gen.vpr@7.12--7.17)

              [3] Assert might fail. Assertion (forall i: Int :: { f(i) } f(i) > 0) might not hold. (Gen.vpr@8.10--9.15)

        """))
        assertEquals(emptyList<String>(), out.strange); assertTrue(out.finished)
        assertEquals(listOf("sanity\$", "g\$\$proof"), out.members.map { it.method })
        val g = out.members[1].errors
        assertEquals(listOf("exhale.failed:assertion.false", "assert.failed:assertion.false", "assert.failed:assertion.false"), g.map { it.id })
        assertEquals(listOf(null, "x > 1", "(forall i: Int :: { f(i) } f(i) > 0)"), g.map { it.claim })
        assertEquals(listOf(6 to 10, 7 to 12, 8 to 10), g.map { it.line to it.column })
        assertEquals("Exhale might fail. Assertion x > 0 might not hold.", g[0].text)
        assertEquals(listOf("false", null, "x > 1", "(forall i: Int :: { f(i) } f(i) > 0)"), out.errors.map { it.claim })
        assertEquals(listOf(2, 6, 7, 8), out.errors.map { it.line }); assertTrue(out.errors.all { it.id == null })
    }

    /**
     * The time at the end is written by `formatMillisReadably` of Silver: seconds with two decimals below a minute, minutes and seconds
     * below an hour, and hours in front of them from then on. A run of two and a half minutes ends with `in 02m:32s`.
     */
    @Test fun `reads the result line with a time in each of its three forms`() {
        for (time in listOf("0.98s", "1.25s", "59.99s", "01m:00s", "02m:32s", "59m:59s", "1h:00m:00s", "1h:02m:32s", "26h:00m:07s")) {
            val found = read("$banner\n" + sanity + proved + "Silicon found 1 error in $time:\n  [0] Assert might fail. Assertion false might not hold. (Gen.vpr@2.10--2.15)\n\n")
            assertEquals(emptyList<String>(), found.strange, time); assertTrue(found.finished, time); assertEquals(listOf(2), found.errors.map { it.line }, time)
            val fine = read("$banner\n" + proved + "Silicon finished verification successfully in $time.\n")
            assertEquals(emptyList<String>(), fine.strange, time); assertTrue(fine.finished, time); assertEquals(0, fine.errors.size, time)
            // A run of this length that was stopped just before its end.
            assertEquals(emptyList<String>(), read("$banner\n" + proved + "Silicon finished verification successfully in $time.\n", whole = false).strange, time)
        }
        // What is no such line is no result: a time with a blank in it, no time, another end of the line.
        for (line in listOf("Silicon found 1 error in 2 min:", "Silicon found 1 error in :", "Silicon found 1 error in 02m:32s", "Silicon found 1 error:", "Silicon found one error in 02m:32s:")) {
            val out = read("$banner\n" + sanity + proved + "$line\n  [0] Assert might fail. Assertion false might not hold. (Gen.vpr@2.10--2.15)\n\n")
            assertFalse(out.finished, line); assertEquals(line, out.strange.single().lines().first(), line)
        }
        for (line in listOf("Silicon finished verification successfully in 2 min.", "Silicon finished verification successfully in 02m:32s", "Silicon finished verification successfully.")) {
            val out = read("$banner\n" + proved + "$line\n")
            assertFalse(out.finished, line); assertEquals(listOf(line), out.strange, line)
        }
    }

    /** Silicon takes its times from the clock of the machine. If that is set back in the middle of a run, a time is below zero. The results are the same. */
    @Test fun `reads a run in which the clock of the machine was set back`() {
        fun late(text: String) = text.replace(Regex("time=\\d+"), "time=-73").also { assertTrue("time=-73," in it) }
        val found = read("$banner\n" + late(sanity) + late(proved) + oneError.replace("1.41s", "-0.07s"))
        assertEquals(emptyList<String>(), found.strange); assertTrue(found.finished)
        assertEquals(listOf("sanity\$" to listOf(2), "twice\$\$proof" to emptyList()), found.members.map { m -> m.method to m.errors.map { it.line } })
        assertEquals(listOf(2), found.errors.map { it.line })
        val fine = read("$banner\n" + late(proved) + "Silicon finished verification successfully in -0.07s.\n")
        assertEquals(emptyList<String>(), fine.strange); assertTrue(fine.finished); assertEquals(1, fine.members.size)
        // What is no number is no result.
        for (time in listOf("", "-", "--5", "1-5", "x")) assertEquals(1, read("$banner\n" + proved.replace("time=20", "time=$time") + "Silicon finished verification successfully in 1.79s.\n").strange.size, time)
    }

    @Test fun `reads a list of more than ten errors, which Silicon numbers in two columns`() {
        val list = (0..10).joinToString("") { "  [%2d] Assert might fail. Assertion x > $it might not hold. (Gen.vpr@${it + 5}.3--${it + 5}.9)\n\n".format(it) }
        val out = read("$banner\nSilicon found 11 errors in 2.00s:\n$list")
        assertEquals(emptyList<String>(), out.strange); assertEquals((5..15).toList(), out.errors.map { it.line }); assertEquals("x > 10", out.errors[10].claim)
    }

    @Test fun `knows the place of an error only if it is in the program`() {
        fun only(error: String) = read("$banner\nSilicon found 1 error in 1.00s:\n  [0] $error\n").errors.single()
        only("Assert might fail. Assertion x might not hold. (Gen.vpr@7.3)").let { assertEquals(7 to 3, it.line to it.column); assertEquals("x", it.claim) }
        only("Assert might fail. Assertion x might not hold. (Other.vpr@7.3--7.4)").let { assertEquals(0 to 0, it.line to it.column); assertNull(it.claim) }
        only("Assert might fail. Assertion x might not hold. (<no position>)").let { assertEquals(0, it.line); assertNull(it.claim) }
        only("Parse error: Expected (parens | atom):7:1, found \"}\\n\". (Gen.vpr@7.1--7.1)").let { assertEquals(7 to 1, it.line to it.column); assertNull(it.claim) }
        // Only an assert with the reason that its claim may not hold is a failed check.
        only("Assert might fail. There might be insufficient permission to access x.f (Gen.vpr@7.3--7.4)").let { assertEquals(7, it.line); assertNull(it.claim) }
        assertNull(SiliconError("exhale.failed:assertion.false", "Assert might fail. Assertion x might not hold.", 7, 3).claim)
    }

    @Test fun `keeps what does not fit`() {
        fun strange(text: String) = read(text).strange
        val fine = banner + "\n" + sanity + proved + oneError
        assertEquals(emptyList<String>(), strange(fine))
        // A warning, and what a log and an exception leave: lines that follow each other are one text.
        val warning = "Verifier warning: No triggers provided or inferred for quantifier. (Gen.vpr@3.21--3.48)"
        assertEquals(listOf(warning), strange(banner + "\n" + warning + "\n" + sanity + proved + oneError))
        val trace = "18:12:07.570 [ForkJoinPool-1-worker-1] ERROR viper.silicon.verifier.DefaultMainVerifier-00 - An exception was thrown while verifying method `sanity\$`.\n" +
            "Verification aborted exceptionally: java.util.concurrent.ExecutionException: viper.silicon.reporting.ProverInteractionFailed\n\tat java.base/java.util.concurrent.FutureTask.report(FutureTask.java:124)"
        assertEquals(listOf(trace, "late"), strange(banner + "\n" + trace + "\n" + proved + "late\n" + oneError))
        // A list that is not the one it was said to be.
        assertEquals(listOf("Silicon found 2 errors, and its list has 1"), strange(fine.replace("found 1 error ", "found 2 errors ")))
        assertEquals(listOf("  [1] Assert might fail. Assertion false might not hold. (Gen.vpr@2.10--2.15)", "Silicon found 1 errors, and its list has 0"), strange(fine.replace("  [0] ", "  [1] ")))
        assertEquals(listOf("  [1] Assert might fail. Assertion x might not hold. (Gen.vpr@9.1--9.2)"), strange(fine + "  [1] Assert might fail. Assertion x might not hold. (Gen.vpr@9.1--9.2)\n"))
        // Something after the result, or a second result.
        assertEquals(listOf("more"), strange("$banner\nSilicon finished verification successfully in 1.79s.\nmore\n"))
        assertEquals(listOf("Silicon finished verification successfully in 1.79s."), strange(fine + "Silicon finished verification successfully in 1.79s.\n"))
        // Members that this checker does not know, and results that were not calculated now.
        val domain = "entity_success_message(verifier=silicon, concerning=domain D { }, time=1, cached=false)"
        assertEquals(listOf(domain), strange(banner + "\n" + domain + "\n" + sanity + proved + oneError))
        assertEquals(listOf(proved.trim().replace("cached=false", "cached=true")), strange(banner + "\n" + sanity + proved.replace("cached=false", "cached=true") + oneError))
        // A message about a member that is not complete: another number of errors, a line that is no error, no end.
        assertEquals(listOf(sanity.trim()), strange(banner + "\n" + sanity.replace("with 1 errors", "with 2 errors") + proved + oneError).map { it.replace("with 2 errors", "with 1 errors") })
        assertEquals(listOf(sanity.trim().replace("\n, cached", "\n  and more\n, cached")), strange(banner + "\n" + sanity.replace("\n, cached", "\n  and more\n, cached") + proved + oneError))
        val open = sanity.substringBefore(", cached=false)")
        assertEquals(listOf(open.trim()), strange(banner + "\n" + open + proved + oneError))
        assertEquals(listOf(open.trim()), strange(banner + "\n" + open))
        // No first line of Silicon.
        read("Error: Could not find or load main class viper.silicon.SiliconRunner\n").let { assertNull(it.banner); assertEquals(listOf("Error: Could not find or load main class viper.silicon.SiliconRunner"), it.strange); assertFalse(it.finished) }
        read(oneError).let { assertNull(it.banner); assertTrue(it.finished) }
        read("").let { assertNull(it.banner); assertEquals(emptyList<String>(), it.strange); assertFalse(it.finished) }
    }

    /** A Silicon that was stopped has written up to some point, and nothing after it. */
    @Test fun `leaves out what is cut off at the end of a run that was stopped`() {
        val begun = banner + "\n" + sanity + proved
        fun stopped(text: String) = read(text, whole = false).also { assertEquals(emptyList<String>(), it.strange, text); assertFalse(it.finished); assertEquals(banner, it.banner) }
        assertEquals(listOf("sanity\$", "twice\$\$proof"), stopped(begun).members.map { it.method })
        // In the middle of a line, and in the middle of what is said about a member.
        assertEquals(listOf("sanity\$", "twice\$\$proof"), stopped(begun + "entity_success_message(verifier=silicon, concerning=method b").members.map { it.method })
        assertEquals(listOf("sanity\$"), stopped(banner + "\n" + sanity + proved.trimEnd().dropLast(3)).members.map { it.method })
        val open = sanity.substringBefore(", cached=false)").replace("sanity\$", "next")
        assertEquals(listOf("sanity\$", "twice\$\$proof"), stopped(begun + open).members.map { it.method })
        assertEquals(listOf("sanity\$", "twice\$\$proof"), stopped(begun + open.substringBefore("\n") + "\n").members.map { it.method })
        assertEquals(listOf("sanity\$", "twice\$\$proof"), stopped(begun + open.trimEnd().dropLast(9)).members.map { it.method })
        // The same text from a Silicon that came to an end does not fit.
        assertEquals(listOf(open.trim()), read(begun + open).strange)
        // What does not fit before the end is strange in a stopped run as well.
        assertEquals(listOf("a warning"), read(banner + "\na warning\n" + sanity + "entity_succ", whole = false).strange)
        assertEquals(listOf(open.trim().lines().first()), read(banner + "\n" + open + proved + "entity_succ", whole = false).strange.map { it.lines().first() })
    }
}
