@file:OptIn(ExperimentalAtomicApi::class)

package korrekt

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private class Box(var a: Int = 0, var b: Int = 0)
private class Broken : Error("broken")

/** Runs [body] 2^[depth] times, on as many threads as there are. */
private fun many(depth: Int, body: () -> Unit) { if (depth == 0) body() else parallel({ many(depth - 1, body) }, { many(depth - 1, body) }) }

/** True as soon as two threads are here at the same time. */
private class Meeting { private val here = AtomicInt(0)
    fun meet(): Boolean { here.incrementAndFetch(); val end = TimeSource.Monotonic.markNow() + 10.seconds; while (here.load() < 2) if (end.hasPassedNow()) return false; return true }
}

class ThreadsTest {
    @Test fun onlyOneThreadChangesTheObject() {
        val g = Guarded(Box())
        many(5) { repeat(20_000) { g.change { it.a++ } } }
        assertEquals(32 * 20_000, g.look { it.a })
    }

    @Test fun nobodySeesAHalfFinishedChange() {
        val g = Guarded(Box()); val wrong = AtomicInt(0)
        many(5) { repeat(5_000) { i -> if (i % 4 == 0) g.change { it.a++; it.b++ } else if (g.look { it.a - it.b } != 0) wrong.incrementAndFetch() } }
        assertEquals(0, wrong.load()); assertEquals(32 * 1_250, g.look { it.b })
    }

    @Test fun bothHalvesRunAtTheSameTime() { val m = Meeting(); assertTrue(parallel({ m.meet() }, { m.meet() }) { a, b -> a && b }) }

    @Test fun severalThreadsCanLookAtOnce() {
        val g = Guarded(Box()); val m = Meeting()
        assertTrue(parallel({ g.look { m.meet() } }, { g.look { m.meet() } }) { a, b -> a && b })
    }

    @Test fun usingItTwiceFailsInsteadOfWaitingForever() {
        val g = Guarded(Box()); val other = Guarded(Box())
        assertFailsWith<IllegalStateException> { g.change { g.change { } } }
        assertFailsWith<IllegalStateException> { g.change { g.look { } } }
        assertFailsWith<IllegalStateException> { g.look { g.change { } } }
        assertFailsWith<IllegalStateException> { g.look { g.look { } } }
        assertFailsWith<IllegalStateException> { g.change { other.change { g.look { } } } }
        repeat(200) {
            assertFailsWith<IllegalStateException> { g.change { parallel({ }, { g.look { } }) } }
            assertFailsWith<IllegalStateException> { g.look { parallel({ g.change { } }, { }) } }
        }
        assertEquals(3, g.change { it.a = 3; other.change { o -> o.a = it.a; o.a } }) // still usable
    }

    @Test fun nobodyGetsAnObjectThatABugLeftHalfChanged() {
        val g = Guarded(Box())
        assertFailsWith<Broken> { g.change { it.a = 1; throw Broken() } }
        assertTrue(assertFailsWith<IllegalStateException> { g.change { it.b } }.cause is Broken)
        assertTrue(assertFailsWith<IllegalStateException> { g.look { it.b } }.cause is Broken)
    }

    @Test fun otherFailuresKeepItUsable() {
        val g = Guarded(Box())
        assertFailsWith<IllegalArgumentException> { g.change { throw IllegalArgumentException() } }
        assertFailsWith<Broken> { g.look { throw Broken() } }
        assertEquals(1, g.change { it.a++; it.a })
    }

    @Test fun parallelWaitsForBothHalves() {
        repeat(200) {
            val end = AtomicInt(0); val e = Broken()
            assertSame(e, assertFailsWith<Broken> { parallel({ throw e }, { repeat(1_000) { end.incrementAndFetch() } }) })
            assertEquals(1_000, end.load())
            assertSame(e, assertFailsWith<Broken> { parallel({ throw e }, { throw IllegalStateException() }) })
            assertSame(e, assertFailsWith<Broken> { parallel({ end.store(7) }, { throw e }) }); assertEquals(7, end.load())
        }
    }

    @Test fun deeplyNested() {
        fun fib(n: Int): Int = if (n < 2) n else parallel({ fib(n - 1) }, { fib(n - 2) }) { a, b -> a + b }
        assertEquals(6765, fib(20))
        fun chain(n: Int): Int = if (n == 0) 0 else parallel({ 1 }, { chain(n - 1) }) { a, b -> a + b }
        assertEquals(300, chain(300))
    }
}
