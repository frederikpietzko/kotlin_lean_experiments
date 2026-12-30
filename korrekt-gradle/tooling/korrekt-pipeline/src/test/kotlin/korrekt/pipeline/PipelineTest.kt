package korrekt.pipeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private val NUMBER = Key<Int>("number")
private val TEXT = Key<String>("text")

/** A step that does [body]. */
private class Do(override val name: String, override val needs: List<Key<*>> = emptyList(), override val provides: List<Key<*>> = emptyList(), override val concurrent: Boolean = false, val body: (Run) -> Unit = {}) : Step {
    override fun run(run: Run) = body(run)
}

private class Collected : Messages {
    val all: MutableList<Message> = Collections.synchronizedList(mutableListOf<Message>())
    override fun report(message: Message) { all += message }
    val texts get() = all.map { "${it.severity.name.lowercase()}: ${it.text}" }
}

private fun settings(vararg values: Pair<String, String>) = Settings(mapOf(*values))

class PipelineTest {
    private val ran: MutableList<String> = Collections.synchronizedList(mutableListOf<String>())
    private fun step(name: String, concurrent: Boolean = false, body: (Run) -> Unit = {}) = Do(name, concurrent = concurrent) { ran += name; body(it) }

    @Test fun `stages run in their order, and the steps of a stage in the order of the list`() {
        val p = Pipeline(Stage("a", step("a1"), step("a2")), Stage("b", step("b1")), Stage("c"))
        assertTrue(p.run(settings(), Collected()))
        assertEquals(listOf("a1", "a2", "b1"), ran)
    }

    @Test fun `after a stage with an error nothing runs, but the other steps of that stage do`() {
        val messages = Collected()
        val p = Pipeline(Stage("a", step("a1") { it.error("wrong"); it.error("File.kt", 3, 7, "wrong there") }, step("a2") { it.warn("odd") }), Stage("b", step("b1")))
        assertFalse(p.run(settings(), messages))
        assertEquals(listOf("a1", "a2"), ran)
        assertEquals(listOf("error: wrong", "error: wrong there", "warning: odd"), messages.texts)
        assertEquals(listOf("File.kt", 3, 7), messages.all[1].let { listOf(it.path, it.line, it.column) })
    }

    @Test fun `warnings and information stop nothing`() {
        val messages = Collected()
        assertTrue(Pipeline(Stage("a", step("a1") { it.warn("odd"); it.info("fine") }), Stage("b", step("b1"))).run(settings(), messages))
        assertEquals(listOf("a1", "b1"), ran)
        assertEquals(listOf("warning: odd", "info: fine"), messages.texts)
    }

    @Test fun `a step sees its own errors, not those of its neighbours`() {
        val seen = mutableListOf<Boolean>()
        Pipeline(Stage("a", step("a1") { seen += it.failed; it.error("wrong"); seen += it.failed }, step("a2") { seen += it.failed })).run(settings(), Collected())
        assertEquals(listOf(false, true, false), seen)
    }

    @Test fun `an error at the start ends the build before the first stage`() {
        val messages = Collected()
        assertFalse(Pipeline(Stage("a", step("a1"))).run(settings(), messages) { it.error("nothing to work with") })
        assertEquals(emptyList<String>(), ran); assertEquals(listOf("error: nothing to work with"), messages.texts)
    }

    @Test fun `stop ends the build without an error`() {
        val p = Pipeline(Stage("a", step("a1") { it.stop() }, step("a2")), Stage("b", step("b1")))
        assertTrue(p.run(settings(), Collected()))
        assertEquals(listOf("a1", "a2"), ran)
    }

    @Test fun `what a step provides is there for later stages, and what is given is there from the start`() {
        var sum = 0
        val p = Pipeline(
            Stage("a", Do("one", needs = listOf(NUMBER), provides = listOf(TEXT)) { it[TEXT] = "n=${it[NUMBER]}" }),
            Stage("b", Do("two", needs = listOf(TEXT, NUMBER)) { sum = it[TEXT].length + it[NUMBER]; assertEquals(null, it.find(Key<String>("nothing"))) }),
        )
        assertTrue(p.run(settings(), Collected()) { it[NUMBER] = 40 })
        assertEquals(44, sum)
        assertEquals("a: one -> text\nb: two", p.describe())
    }

    @Test fun `getOrPut makes one value for all steps`() {
        val lists = Collections.synchronizedList(mutableListOf<MutableList<String>>()); val key = Key<MutableList<String>>("list")
        val steps = (1..8).map { i -> Do("s$i", concurrent = true) { run -> lists += run.getOrPut(key) { Collections.synchronizedList(mutableListOf()) }.also { it += "s$i" } } }
        assertTrue(Pipeline(Stage("a", steps)).run(settings(), Collected()))
        assertEquals(1, lists.distinctBy { System.identityHashCode(it) }.size)
        assertEquals((1..8).map { "s$it" }.toSet(), lists[0].toSet())
    }

    @Test fun `steps that cannot work together are found before anything runs`() {
        val needy = Do("needy", needs = listOf(TEXT)); val late = Do("late", provides = listOf(TEXT)) { ran += "late" }
        assertEquals(listOf("step 'needy' in stage 'a' needs 'text', which no step provides"), Pipeline(Stage("a", needy)).flaws())
        assertEquals(emptyList<String>(), Pipeline(Stage("a", needy)).flaws(listOf(TEXT)))
        assertEquals(listOf("step 'needy' in stage 'a' needs 'text', but that only comes from 'late' in stage 'b', which is not in an earlier stage"), Pipeline(Stage("a", needy), Stage("b", late)).flaws())
        // The steps of one stage do not wait for each other.
        assertEquals(1, Pipeline(Stage("a", late, needy)).flaws().size)
        assertEquals(emptyList<String>(), Pipeline(Stage("a", late), Stage("b", needy)).flaws())
        assertEquals(listOf("two stages are called 'a'", "two steps are called 'x'"), Pipeline(Stage("a", step("x")), Stage("a", step("x"))).flaws())

        val e = assertThrows(Misconfigured::class.java) { Pipeline(Stage("a", late), Stage("b", Do("other", needs = listOf(NUMBER)))).run(settings(), Collected()) }
        assertTrue("step 'other' in stage 'b' needs 'number'" in e.message!!, e.message)
        assertEquals(emptyList<String>(), ran)
    }

    @Test fun `a pipeline can be changed before it runs`() {
        val p = Pipeline(Stage("a", step("a1"), step("a2")), Stage("c", step("c1")))
        p.replace("a2", step("a2'")); p.add("a", step("a3")); p.remove("a1")
        p.before("c", Stage("b", step("b1"))); p.after("c", Stage("d", step("d1")))
        assertTrue(p.run(settings(), Collected()))
        assertEquals(listOf("a2'", "a3", "b1", "c1", "d1"), ran)
        assertEquals(listOf("a", "b", "c", "d"), p.stages.map { it.name })
        assertEquals("there is no step 'a1'; the steps are: a2', a3, b1, c1, d1", assertThrows(Misconfigured::class.java) { p.remove("a1") }.message)
        assertEquals("there is no stage 'x'; the stages are: a, b, c, d", assertThrows(Misconfigured::class.java) { p.add("x", step("x1")) }.message)
        assertEquals(null, p.find("x")); assertEquals("b", p.find("b")?.name)
    }

    @Test fun `concurrent steps run at the same time, and their messages come in the order of the list`() {
        val inside = CountDownLatch(3); val threads = Collections.synchronizedSet(HashSet<Thread>()); val messages = Collected()
        fun together(name: String, wait: Long) = Do(name, concurrent = true) { run ->
            threads += Thread.currentThread(); inside.countDown()
            assertTrue(inside.await(20, TimeUnit.SECONDS), "$name ran alone") // every one waits until all three are in here
            Thread.sleep(wait); run.info("$name done")
        }
        val caller = Thread.currentThread(); var alone: Thread? = null
        val p = Pipeline(Stage("a", together("slow", 60), Do("plain") { alone = Thread.currentThread(); it.info("plain done") }, together("quick", 0), together("middle", 30)))
        assertTrue(p.run(settings(), messages))
        assertEquals(listOf("info: slow done", "info: plain done", "info: quick done", "info: middle done"), messages.texts)
        assertEquals(3, threads.size); assertFalse(caller in threads); assertEquals(caller, alone)
    }

    @Test fun `without parallel everything runs on the thread of the caller, in the order of the list`() {
        val threads = HashSet<Thread>()
        val p = Pipeline(Stage("a", step("a1", concurrent = true) { threads += Thread.currentThread() }, step("a2") { threads += Thread.currentThread() }, step("a3", concurrent = true) { threads += Thread.currentThread() }))
        assertTrue(p.run(settings("parallel" to "false"), Collected()))
        assertEquals(listOf("a1", "a2", "a3"), ran); assertEquals(setOf(Thread.currentThread()), threads)
    }

    @Test fun `an exception of a step comes out after the messages of its stage, and ends the build`() {
        val messages = Collected()
        val p = Pipeline(Stage("a", step("a1") { it.warn("before") }, step("a2") { it.error("seen"); throw IllegalStateException("broken") }, step("a3")), Stage("b", step("b1")))
        assertEquals("broken", assertThrows(IllegalStateException::class.java) { p.run(settings(), messages) }.message)
        assertEquals(listOf("a1", "a2"), ran)
        assertEquals(listOf("warning: before", "error: seen"), messages.texts)

        val concurrent = Pipeline(Stage("a", step("c1", concurrent = true) { throw IllegalArgumentException("first") }, step("c2", concurrent = true) { it.info("still here") }))
        val more = Collected()
        assertEquals("first", assertThrows(IllegalArgumentException::class.java) { concurrent.run(settings(), more) }.message)
        assertEquals(listOf("info: still here"), more.texts)
    }

    @Test fun `what is deferred runs at the end, the last first, however the build ends`() {
        fun build(end: (Run) -> Unit) = Pipeline(Stage("a", step("a1") { r -> r.defer { ran += "undo 1" }; r.defer { ran += "undo 2" } }), Stage("b", step("b1", body = end)), Stage("c", step("c1")))
        assertTrue(build {}.run(settings(), Collected()))
        assertEquals(listOf("a1", "b1", "c1", "undo 2", "undo 1"), ran); ran.clear()
        assertFalse(build { it.error("wrong") }.run(settings(), Collected()))
        assertEquals(listOf("a1", "b1", "undo 2", "undo 1"), ran); ran.clear()
        assertThrows(IllegalStateException::class.java) { build { throw IllegalStateException() }.run(settings(), Collected()) }
        assertEquals(listOf("a1", "b1", "undo 2", "undo 1"), ran)
    }

    @Test fun `the trace says what ran, how, and what failed`(@TempDir dir: File) {
        val trace = File(dir, "deep/trace.txt")
        val p = Pipeline(Stage("a", step("a1", concurrent = true), step("a2", concurrent = true) { it.error("wrong") }, step("a3")), Stage("b", step("b1")))
        assertFalse(p.run(settings("trace" to trace.path), Collected()))
        assertEquals(listOf("a/a1: N ms, concurrent", "a/a2: N ms, concurrent, failed", "a/a3: N ms"), trace.readLines().map { it.replace(Regex("\\d+ ms"), "N ms") })
    }
}

private class Text(override val format: String, val text: String, override val claims: Int = 1) : Problem {
    override fun write(directory: File) { directory.mkdirs(); File(directory, "problem.$format").writeText(text) }
}

/** Accepts problems that contain [wanted], after [millis]. */
private class Wants(override val name: String, override val format: String, val wanted: String, val silent: Boolean = false, val millis: Long = 0) : Checker {
    val places = mutableListOf<File>()
    override fun check(problem: Problem, work: File, run: Run): Verdict {
        places += work; Thread.sleep(millis)
        if (wanted in (problem as Text).text) return Verdict(true, "$name: ${problem.claims} proved")
        if (!silent) run.error("$name: '$wanted' is missing")
        return Verdict(false)
    }
}

class RolesTest {
    private fun build(dir: File, vararg steps: Step, verify: String = "true"): Pair<Boolean, Collected> {
        val messages = Collected()
        val p = Pipeline(Stage(Stages.TRANSLATE, Do("write", provides = listOf(PROBLEMS)) { run -> run.getOrPut(PROBLEMS) { Problems() }.also { it["t"] = Text("text", "a b", 3); it["u"] = Text("other", "c") } }), Stage(Stages.PROVE, *steps), Stage(Stages.REPORT, WriteReport()))
        return p.run(Settings(mapOf("work" to File(dir, "work").path, "cache" to File(dir, "cache").path, "report" to File(dir, "report.txt").path, "verify" to verify)), messages) to messages
    }

    @Test fun `every checker has to accept, and the reports come in the order of the positions`(@TempDir dir: File) {
        val a = Wants("a", "text", "a", millis = 80); val b = Wants("b", "text", "b") // b is first in the list, and done first
        val (ok, messages) = build(dir, Prove(b, "t", 1, "b proof", "b-t"), Prove(a, "t", 0, "a proof", "a-t"))
        assertTrue(ok)
        assertEquals("a: 3 proved\nb: 3 proved\n", File(dir, "report.txt").readText())
        assertEquals(listOf("info: a: 3 proved\nb: 3 proved"), messages.texts)
        assertEquals(listOf(File(dir, "work/a-t").absoluteFile), a.places); assertEquals(listOf(File(dir, "work/b-t").absoluteFile), b.places)

        val (rejected, why) = build(dir, Prove(a, "t", 0, "a proof"), Prove(Wants("z", "text", "z"), "t", 1, "z proof"))
        assertFalse(rejected)
        assertEquals(listOf("error: z: 'z' is missing"), why.texts)
    }

    @Test fun `one checker works in the work directory itself`(@TempDir dir: File) {
        val a = Wants("a", "text", "a")
        assertTrue(build(dir, Prove(a, "t")).first)
        assertEquals(listOf(File(dir, "work").absoluteFile), a.places)
    }

    @Test fun `a checker that says no without a reason does not pass`(@TempDir dir: File) {
        val (ok, messages) = build(dir, Prove(Wants("quiet", "text", "z", silent = true), "t"))
        assertFalse(ok)
        assertEquals(listOf("error: the checker 'quiet' did not accept the claims, and did not say why"), messages.texts)
    }

    @Test fun `a checker gets only problems in its format`(@TempDir dir: File) {
        val e = assertThrows(IllegalStateException::class.java) { build(dir, Prove(Wants("a", "text", "a"), "u")) }
        assertEquals("korrekt: the checker 'a' reads text problems, and the translator 'u' wrote a other problem", e.message)
        assertTrue("has not written a problem" in assertThrows(IllegalStateException::class.java) { build(dir, Prove(Wants("a", "text", "a"), "nobody")) }.message!!)
    }

    @Test fun `without verification the problems are written, with a warning`(@TempDir dir: File) {
        val (ok, messages) = build(dir, Unproved(), verify = "false")
        assertTrue(ok)
        assertEquals(listOf("warning: NOT VERIFIED: verification is switched off (3 functions)", "info: NOT VERIFIED: verification is switched off (3 functions)"), messages.texts)
        assertEquals("a b", File(dir, "work/t/problem.text").readText()); assertEquals("c", File(dir, "work/u/problem.other").readText())
        assertEquals("NOT VERIFIED: verification is switched off (3 functions)\n", File(dir, "report.txt").readText())
    }

    @Test fun `settings have the defaults of the plugin`() {
        val none = Settings(emptyMap())
        assertEquals(listOf(true, true, true, false, false), listOf(none.verify, none.reuse, none.parallel, none.onlyUsers, none.totalBoundary))
        assertEquals(300L, none.timeout); assertEquals(emptyList<String>(), none.packages); assertEquals(null, none.report); assertEquals(null, none["lean"])
        val some = Settings(mapOf("package" to "a.b, c ,", "boundary" to "total", "check" to "users", "verify" to "false", "timeout" to "7", "translator" to "x,y", "solver" to "z3"))
        assertEquals(listOf("a.b", "c"), some.packages); assertEquals(listOf("x", "y"), some.list("translator")); assertEquals("z3", some["solver"])
        assertEquals(listOf(false, true, true), listOf(some.verify, some.onlyUsers, some.totalBoundary)); assertEquals(7L, some.timeout)
    }

    @Test fun `workers keep the order and pass on what was thrown`() {
        for (parallel in listOf(true, false)) Workers(parallel).use { w ->
            assertEquals(listOf(2, 4, 6), w.map(listOf(1, 2, 3)) { Thread.sleep(30L - it * 10); it * 2 })
            assertEquals(parallel, w.start { Thread.currentThread() }() != Thread.currentThread())
            val wait = w.start<Int> { throw IllegalArgumentException("no") }
            assertEquals("no", assertThrows(IllegalArgumentException::class.java) { wait() }.message)
        }
    }

    @Test fun `a name for parts depends on where one part ends`() {
        assertEquals(sha256(listOf("ab", "c")), sha256(listOf("ab", "c")))
        assertFalse(sha256(listOf("ab", "c")) == sha256(listOf("a", "bc")))
        assertEquals(64, sha256(emptyList()).length)
    }

    @Test fun `a lock lets one in at a time`(@TempDir dir: File) {
        var inside = 0; var most = 0; val lock = File(dir, "deep/x.lock")
        Workers().use { w -> w.map((1..6).toList()) { locked(lock) { synchronized(this) { inside++; most = maxOf(most, inside) }; Thread.sleep(15); synchronized(this) { inside-- } } } }
        assertEquals(1, most)
    }
}
