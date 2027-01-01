package korrekt.viper.checker

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * A Silicon whose answer is no verdict, for a reason that is not in the program: a line of the JVM in the middle of what Silicon
 * writes, a message that is cut off, a prover that has ended. Once in some thousand runs on a machine under load, the build failed
 * with `internal error: the generated Viper does not check: entity_failure_message(verifier=silicon, concerning=method ...`, and
 * then the first 700 characters of a method. Nothing in that said what had happened, and the generated Viper was in order: the same
 * program was proved in the next run. These tests say what such an answer is called now, that nothing is proved by it, and that the
 * JVM of Silicon no longer writes into the text that is read as Silicon's.
 */
class ViperNoVerdictTest {
    @TempDir lateinit var dir: File

    private val a = "a\$\$proof"; private val b = "b\$\$proof"; private val c = "c\$\$proof"
    private val asked = problem($$$"""
        method sanity$() {
          assert false   // sanity
        }
        method a$$proof(x: Int)
          requires x > 4
        {
          assert x > 1   // Core.kt:5:5 ensures of a
        }
        method b$$proof(x: Int)
          requires x > 4
        {
          assert x > 2   // Core.kt:15:5 ensures of b
          assert x > 3   // Core.kt:16:5 overflow
        }
        method c$$proof(x: Int)
          requires x > 4
        {
          assert x > 4   // Core.kt:25:5 ensures of c
        }
    """)
    private val gen get() = File(dir, "work/Gen.vpr")
    private val fake by lazy { fakeTools(dir, "fake") }
    private val sanity = Said.failed("sanity\$", 2 to "false")
    private val none = "internal error: Silicon gave no verdict, so nothing is proved (what it wrote is in silicon.txt):"
    /** What the real Silicon writes about a method of a generated program: longer than what an error shows of a text. */
    private fun long(method: String, errors: String) = "entity_failure_message(verifier=silicon, concerning=method $method(x: Int) { " + "assert x > 0 ".repeat(100) + "}, time=20, result=Verification failed with 1 errors:\n" + errors + ", cached=false)\n"
    private val detail = "  [assert.failed:assertion.false] Assert might fail. Assertion x > 3 might not hold. (PROGRAM@13.10--13.15)\n\n"
    private fun with(said: String, exit: Int = 1, stays: Boolean = false, vararg settings: Pair<String, String?>) = played(dir, fake, asked, listOf(Played(said, exit, stays)), *settings)
    /** Nothing is proved, nothing is reported as proved, and the only errors are the [texts], at the first line of the program. */
    private fun Checked.noVerdict(vararg texts: String) = apply {
        assertEquals(texts.map { "$none $it" }, this.texts); assertFalse(proved); assertEquals("", report)
        assertEquals(List(texts.size) { "$gen:1:1" }, errors.map { "${it.path}:${it.line}:${it.column}" })
    }

    @Test fun `a line of the JVM inside of what Silicon says about a method is named, and is no error of the program`() {
        val line = "[12.921s][warning][codecache] CodeCache is full. Compiler has been disabled."
        val all = Said.list(2 to "false", 13 to "x > 3")
        // The form that was seen: the message about one method is not in order, and everything else is.
        with(Said.banner + sanity + Said.ok(a) + long(b, detail.replaceFirst("\n", "\n$line\n")) + Said.ok(c) + all)
            .noVerdict("its message about the method $b is no result: it has lines that are no errors of a member:\n$line")
        // The same answer without that line is a verdict: the check failed.
        assertEquals(listOf("$CORE:16:5 cannot prove in b: overflow"), with(Said.banner + sanity + Said.ok(a) + long(b, detail) + Said.ok(c) + all).heads)
        // The line in front of the errors, and two of them.
        with(Said.banner + sanity + Said.ok(a) + long(b, "$line\n$detail$line\n") + Said.ok(c) + all)
            .noVerdict("its message about the method $b is no result: it has lines that are no errors of a member:\n$line\n$line")
        // A message that says how many errors it has, and has another number of them, or none.
        with(Said.banner + sanity + Said.ok(a) + long(b, detail + detail) + Said.ok(c) + all).noVerdict("its message about the method $b is no result: it has no end, or another number of errors than it says")
        with(Said.banner + sanity + Said.ok(a) + long(b, "") + Said.ok(c) + all).noVerdict("its message about the method $b is no result: it has no end, or another number of errors than it says")
        // A line between two messages is shown as it is.
        with(Said.banner + sanity + Said.ok(a) + "$line\n" + long(b, detail) + Said.ok(c) + all).noVerdict("it wrote something that is no result: $line")
    }

    @Test fun `an answer that ends in the middle of a message is no verdict`() {
        // Silicon ended while it wrote about `b`: no end of the message, and no result for the program.
        with(Said.banner + sanity + Said.ok(a) + long(b, detail).dropLast(40), exit = 137)
            .noVerdict("its message about the method $b is no result: it has no end, or another number of errors than it says")
        // It ended between two messages: what it said about `a` proves nothing.
        with(Said.banner + sanity + Said.ok(a), exit = 137).noVerdict("it stopped with exit code 137 and without a result")
        // The same for a Silicon that is stopped at the time limit, if the text that is cut off is not at the end.
        with(Said.banner + sanity + long(b, detail).dropLast(40) + "\n" + Said.ok(a), 1, true, "timeout" to "2")
            .noVerdict("its message about the method $b is no result: it has no end, or another number of errors than it says")
    }

    /** The lines that the real Silicon wrote when its Z3 was ended from outside in the middle of a run. */
    @Test fun `a prover that has ended is no error of the program`() {
        val crashed = "Interaction with prover yielded null. This might indicate that the prover crashed."
        val thrown = "00:21:42.763 [ForkJoinPool-1-worker-1] ERROR viper.silicon.verifier.DefaultMainVerifier-00 - An exception was thrown while verifying method `$c`.\n" +
            "Verification aborted exceptionally: java.util.concurrent.ExecutionException: java.util.concurrent.ExecutionException: viper.silicon.reporting.ProverInteractionFailed: $crashed\n" +
            "\tat java.base/java.util.concurrent.FutureTask.report(FutureTask.java:124)\n  Cause: java.util.concurrent.ExecutionException: viper.silicon.reporting.ProverInteractionFailed: $crashed\n"
        val late = "00:21:42.779 [ForkJoinPool-1-worker-1] ERROR viper.silicon.verifier.DefaultMainVerifier-00 - An exception was thrown while verifying method `sanity\$`.\n"
        with(Said.banner + Said.ok(a) + Said.failed(b, 13 to "x > 3") + thrown + "Silicon found 1 error in 8.49s:\n  [0] Interaction with prover (instance 01) failed: $crashed\n" + late).noVerdict(
            "its prover gave it no answer that it could use: Interaction with prover (instance 01) failed: $crashed",
            "it wrote something that is no result: " + thrown.trim(), "it wrote something that is no result: " + late.trim())
        // An error of the program next to it is still one: both are reported, each as what it is.
        val both = with(Said.banner + sanity + Said.ok(a) + "Silicon found 2 errors in 8.49s:\n  [0] Interaction with prover (instance 01) failed: $crashed\n  [1] found incompatible type `Bool`, expected `Int` (PROGRAM@9.3--9.4)\n")
        assertEquals(listOf("$gen:9:3 internal error: the generated Viper does not check: found incompatible type `Bool`, expected `Int`",
            "$gen:1:1 $none its prover gave it no answer that it could use: Interaction with prover (instance 01) failed: $crashed"), both.heads)
        assertFalse(both.proved)
    }

    /** An answer with everything but its first line was called "Silicon did not run", and then showed what Silicon had written. */
    @Test fun `results of Silicon without its name in front are no verdict, and Silicon did run`() {
        val begins = "Silicon gave no verdict, so nothing is proved: what it wrote (see silicon.txt) does not begin with its name, but with: "
        val fine = sanity + Said.ok(a) + Said.ok(b) + Said.ok(c) + Said.list(2 to "false")
        with(fine).let { assertEquals(listOf(begins + fine.lineSequence().first()), it.texts); assertFalse(it.proved); assertEquals("", it.report) }
        // One result is enough to know that it ran, and so is the line at the end.
        with(Said.ok(a), exit = 137).let { assertEquals(listOf(begins + Said.ok(a).trim()), it.texts); assertFalse(it.proved) }
        with(Said.success, exit = 0).let { assertEquals(listOf(begins + Said.success.trim()), it.texts); assertFalse(it.proved) }
        // Text that is none of Silicon's is what a JVM says that could not start it.
        with("Error: Could not find or load main class viper.silicon.SiliconRunner\n").let { assertEquals(listOf("Silicon did not run (exit code 1): Error: Could not find or load main class viper.silicon.SiliconRunner"), it.texts); assertFalse(it.proved) }
    }

    /** Does this JVM write a line of its own to the standard output when its archive of classes cannot be read? The one of Java 25 does. */
    private fun writesIntoTheOutput(java: File, archive: File): Boolean {
        val process = ProcessBuilder(java.path, "-XX:SharedArchiveFile=${archive.path}", "-version").redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val out = process.inputStream.readBytes().toString(Charsets.UTF_8)
        return process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0 && "[cds]" in out
    }

    /**
     * The JVM that runs Silicon has something to say itself: here that it cannot read its archive of classes, which is what a JVM
     * said on a machine under load, in front of Silicon's first line. The checker called that "Silicon did not run".
     */
    @Test fun `what the JVM of Silicon has to say does not get into what Silicon says`() {
        val archive = File(dir, "empty.jsa").apply { writeText("") }
        val java = File(System.getProperty("java.home"), "bin/java")
        assumeTrue(writesIntoTheOutput(java, archive), "this JVM says nothing about an archive that it cannot read")
        val fine = Said.banner + sanity + Said.ok(a) + Said.ok(b) + Said.ok(c) + Said.list(2 to "false")
        val script = File(dir, "work-script")
        val checked = with(fine, 1, false, "viper.jvm" to "-Dsaid=$script -XX:SharedArchiveFile=$archive")
        assertEquals(emptyList<String>(), checked.texts); assertTrue(checked.proved)
        assertEquals(fine.replace("PROGRAM", "Gen.vpr"), checked.file("silicon.txt").readText())
        assertTrue("[cds]" in checked.file("silicon-errors.txt").readText(), checked.file("silicon-errors.txt").readText())
        // The two options come first, so an option of `viper.jvm` can ask for a log of its own. Whoever sends one to the standard
        // output gets an answer that does not begin with Silicon's name, and is told so: Silicon did run.
        assertTrue(checked.file("command.txt").readText().startsWith("$java -Xlog:disable -Xlog:all=warning:stderr -Xss64m -Dsaid="), checked.file("command.txt").readText())
        val logged = played(dir, fake, asked, listOf(Played(fine)), "viper.jvm" to "-Dsaid=${File(dir, "logged-script")} -Xlog:gc", into = "logged")
        assertEquals(1, logged.errors.size); assertFalse(logged.proved)
        assertTrue(Regex("Silicon gave no verdict, so nothing is proved: what it wrote \\(see silicon\\.txt\\) does not begin with its name, but with: \\[[0-9.]+s]\\[info]\\[gc] .*").matches(logged.texts[0]), logged.texts[0])
    }
}
