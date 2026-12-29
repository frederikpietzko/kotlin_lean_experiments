package breaker

import breaker.core.*
import korrekt.BrokenPromise
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.random.Random

class BreakerTest {
    private val failing = statusFrom(500, 599)

    /** The contracts say what a single call does. This compares long sequences of calls with an implementation that remembers everything. */
    @Test fun `behaves like a breaker with a complete memory`() {
        for (seed in 1..2_000) {
            val random = Random(seed); val s = Settings(random.nextInt(1, 5), random.nextLong(1, 20), random.nextInt(1, 4)); val breaker = Breaker(s, failing)
            var state = State.CLOSED; var results = listOf<Boolean>(); var since = 0L; var started = 0; var phase = 0; var now = 0L
            val open = mutableListOf<Pair<Permit, Int>>() // each permit with the phase it is from
            fun change(to: State) { state = to; results = listOf(); since = now; started = 0; phase++ }
            repeat(200) {
                now += random.nextLong(0, 6)
                if (random.nextBoolean()) {
                    if (state != State.CLOSED && now >= since + s.pause) change(State.HALF_OPEN)
                    val expected = state == State.CLOSED || state == State.HALF_OPEN && started < s.trials
                    val permit = breaker.allow(now); assertEquals(expected, permit != null)
                    if (permit != null) { started++; open += permit to phase }
                } else if (open.isNotEmpty()) {
                    val (permit, from) = open.removeAt(random.nextInt(open.size)); val failed = random.nextInt(3) == 0
                    breaker.report(permit, if (failed) 503 else 200, now)
                    if (from == phase) {
                        results = results + failed
                        when {
                            state == State.CLOSED && results.takeLastWhile { it }.size == s.maxFailures -> change(State.OPEN)
                            state == State.HALF_OPEN && failed -> change(State.OPEN)
                            state == State.HALF_OPEN && results.size == s.trials -> change(State.CLOSED)
                        }
                    }
                }
                assertEquals(state, breaker.state)
            }
        }
    }

    @Test fun `a result that arrives late changes nothing`() {
        val breaker = Breaker(Settings(maxFailures = 1, pause = 10, trials = 1), failing)
        val slow = breaker.allow(0)!!; val fast = breaker.allow(0)!!
        breaker.report(fast, 500, 1); assertEquals(State.OPEN, breaker.state); assertNull(breaker.allow(10))
        breaker.report(slow, 200, 10); assertEquals(State.OPEN, breaker.state)
        val trial = breaker.allow(11)!!
        breaker.report(slow, 500, 12); assertEquals(State.HALF_OPEN, breaker.state)
        breaker.report(trial, 200, 13); assertEquals(State.CLOSED, breaker.state)
    }

    /** Several threads at once, with a clock that only this test moves. */
    @Test fun `a service that is down gets no more than the trials`() {
        val clock = AtomicLong(); val down = AtomicBoolean(true); val asked = AtomicInteger(); val changes = ConcurrentLinkedQueue<State>()
        val service = Protected(Settings(maxFailures = 3, pause = 100, trials = 2), failing, onChange = { changes += it }, clock = { clock.get() })
        fun all() = List(16) { thread { repeat(200) { service.call { asked.incrementAndGet(); Thread.yield(); if (down.get()) 503 else 200 } } } }.forEach { it.join() }
        all(); assertEquals(State.OPEN, service.state())
        repeat(5) {
            asked.set(0); clock.addAndGet(100); all()
            assertTrue(asked.get() in 1..2) { "${asked.get()} requests" }; assertEquals(State.OPEN, service.state())
        }
        down.set(false); asked.set(0); clock.addAndGet(100); all()
        // Whoever comes while the two trials are still running is sent away.
        assertEquals(State.CLOSED, service.state()); assertTrue(asked.get() > 2)
        assertEquals(1 + 5 * 2 + 2, changes.size)
    }

    @Test fun `a request without an end does not block the others for ever`() {
        val clock = AtomicLong(); val end = CountDownLatch(1); val begin = CountDownLatch(1)
        val service = Protected(Settings(maxFailures = 1, pause = 100, trials = 1), failing, clock = { clock.get() })
        assertThrows(IllegalStateException::class.java) { service.call { error("no connection") } }
        assertEquals(State.OPEN, service.state()); clock.set(100)
        val hanging = thread { service.call { begin.countDown(); end.await(); 200 } }
        begin.await(); assertNull(service.call { 200 })
        clock.set(200); assertEquals(200, service.call { 200 }); assertEquals(State.CLOSED, service.state())
        end.countDown(); hanging.join()
    }

    /** The proofs trust the function that decides what a failure is. If it throws, nobody can say what state the breaker is in. */
    @Test fun `a broken promise makes the breaker unusable`() {
        val service = Protected(Settings(1, 1, 1), isFailure = { check(it != 418); false })
        assertEquals(200, service.call { 200 })
        assertThrows(BrokenPromise::class.java) { service.call { 418 } }
        assertThrows(IllegalStateException::class.java) { service.call { 200 } }
    }
}
