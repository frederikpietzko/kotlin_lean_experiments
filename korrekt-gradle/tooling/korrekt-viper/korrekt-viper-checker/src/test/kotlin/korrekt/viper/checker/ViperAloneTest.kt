package korrekt.viper.checker

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.Collections
import kotlin.concurrent.thread

/**
 * A work directory belongs to one run of the checker, from its first file to its verdict, and an answer of Silicon counts only for
 * the program that the run wrote.
 *
 * Two compilations with one work directory once proved a false claim: the second one replaced `Gen.vpr` between the first one
 * writing it and the Silicon of the first one reading it. The first one read the answer about the other program with its own
 * tables, found no error in it, and kept the claim as proved, also for every later build. The Silicon of these tests only plays.
 */
class ViperAloneTest {
    @TempDir lateinit var dir: File

    private val fake by lazy { fakeTools(dir, "fake") }
    private val f = "f\$\$proof"
    private fun claims(claim: String) = problem($$$"""
        method sanity$() {
          assert false   // sanity
        }
        method f$$proof(x: Int)
        {
          inhale use()   // definitions
          assert CLAIM   // Core.kt:5:5 ensures of f
        }
    """.replace("CLAIM", claim))
    /** The claim of `wrong` does not hold, and the one of `right` does. Nothing else is different. */
    private val wrong = claims("x > 1"); private val right = claims("x == x")
    private val sanity = Said.failed("sanity\$", 2 to "false")
    private val fails = Said.banner + sanity + Said.failed(f, 7 to "x > 1") + Said.list(2 to "false", 7 to "x > 1")
    private val holds = Said.banner + sanity + Said.ok(f) + Said.list(2 to "false")
    private val unproved = "$CORE:5:5 cannot prove in f: ensures of f"
    private fun kept() = File(dir, "cache/proved").listFiles().orEmpty().filter { it.extension == "txt" }
    private fun foreign(program: File, work: File) = "${program.path} is not the program that was written there before Silicon ran, so what Silicon said is about another program and proves nothing. Does another build use the directory $work at the same time?"

    @Test fun `a second run with the same work directory waits for the verdict of the first one`() {
        val gen = File(dir, "work/Gen.vpr"); val seen = Collections.synchronizedList(mutableListOf<String>())
        // Whenever the first run asks for the time, it looks at the program in its directory.
        val looks = ViperChecker().apply { clock = { seen += if (gen.exists()) gen.readText() else "no program"; System.nanoTime() } }
        var first: Checked? = null
        // Its Silicon takes its time for both attempts, and says for both that the claim fails.
        val one = thread { first = played(dir, fake, wrong, listOf(Played(fails, wait = 1500), Played(fails, wait = 500)), checker = looks) }
        val started = File(dir, "work-script/1.ran")
        while (!started.exists() && one.isAlive) Thread.sleep(20)
        // Now a run with the true claim and the same directory. Its Silicon answers at once.
        val script = File(dir, "second-script").apply { mkdirs() }
        File(script, "1.txt").writeText(holds); File(script, "1.exit").writeText("1")
        val second = check(dir, right, "viper" to fake.path, "reuse" to "false", "viper.jvm" to "-Dsaid=$script", "report" to File(dir, "second-report.txt").path)
        // It could not begin before the first one was done: so that one is done now.
        one.join(60_000); assertFalse(one.isAlive, "the first run goes on, and the second one has its verdict")
        val was = first!!; assertEquals(listOf(unproved), was.heads); assertFalse(was.proved)
        assertEquals(emptyList<String>(), second.texts); assertTrue(second.proved)
        // For as long as the first run went, the program in the directory was its own.
        assertTrue(seen.size >= 4, "$seen"); assertEquals(emptyList<String>(), seen.filter { it != wrong.program }.map { if (it == right.program) "the program of the second run" else it })
        assertEquals(1, kept().size, "only the true claim is kept as proved")
        assertTrue(File(dir, "work.lock").exists(), "the lock is next to the directory")
    }

    @Test fun `an answer of Silicon about a program that somebody else wrote proves nothing`() {
        // Silicon says that everything holds: it is the answer about the program of another run, which has the true claim. As soon as
        // the answer is there, that program is in the file.
        fun swapped(into: String, name: String, other: (File) -> Unit) = ViperChecker().apply { clock = { if (File(dir, "$into/silicon${name.removePrefix("Gen").removeSuffix(".vpr").removeSuffix("-1")}.txt").exists()) other(File(dir, "$into/$name")); System.nanoTime() } }
        val c = played(dir, fake, wrong, listOf(Played(holds)), checker = swapped("work", "Gen.vpr") { it.writeText(right.program) })
        assertEquals(listOf(foreign(File(dir, "work/Gen.vpr"), File(dir, "work"))), c.heads); assertFalse(c.proved); assertEquals("", c.report)
        assertEquals(listOf("attempt 1: Gen.vpr, command.txt, silicon.txt", "  the answer of Silicon is worth nothing: Gen.vpr is not what this attempt wrote"), c.attempts)
        assertEquals(emptyList<File>(), kept(), "a result was kept")
        // The same when the file is gone: another run has emptied the directory.
        val gone = played(dir, fake, wrong, listOf(Played(holds)), into = "gone", checker = swapped("gone", "Gen.vpr") { it.delete() })
        assertEquals(listOf(foreign(File(dir, "gone/Gen.vpr"), File(dir, "gone"))), gone.heads); assertFalse(gone.proved)
        // And for the program of the second attempt, which is a file of its own.
        val two = played(dir, fake, wrong, listOf(Played(fails), Played(Said.banner + sanity + Said.ok(f) + Said.list(2 to "false"))), into = "two", checker = swapped("two", "Gen-2.vpr") { if (it.exists()) it.writeText(right.program) })
        assertEquals(listOf(foreign(File(dir, "two/Gen-2.vpr"), File(dir, "two"))), two.heads); assertFalse(two.proved)
        assertEquals(emptyList<File>(), kept(), "a result was kept")
        // Nobody writes there: the same answers are taken as they are.
        val alone = played(dir, fake, wrong, listOf(Played(fails), Played(Said.banner + sanity + Said.ok(f) + Said.list(2 to "false"))), into = "alone")
        assertEquals(emptyList<String>(), alone.texts); assertTrue(alone.proved)
    }
}
