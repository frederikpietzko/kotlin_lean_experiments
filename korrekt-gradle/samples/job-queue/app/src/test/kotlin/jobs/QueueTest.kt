package jobs

import jobs.core.JobQueue
import jobs.core.Outcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.random.Random

class QueueTest {
    /** The order is not part of the contracts, so an ordinary test compares it with an obvious implementation. */
    @Test fun `behaves like a queue made of lists`() {
        for (seed in 1..300) {
            val random = Random(seed); val queue = JobQueue()
            val waiting = ArrayDeque<Int>(); val running = mutableListOf<Int>(); val failed = mutableListOf<Int>(); val failures = HashMap<Int, Int>(); var submitted = 0; var done = 0
            repeat(200) {
                when (random.nextInt(8)) {
                    0, 1, 2 -> { submitted++; assertEquals(submitted, queue.submit()); waiting.addLast(submitted) }
                    3, 4 -> { val next = waiting.removeFirstOrNull(); assertEquals(next, queue.start()); if (next != null) running += next }
                    5, 6 -> {
                        val id = if (running.isEmpty() || random.nextInt(5) == 0) random.nextInt(-1, submitted + 2) else running.random(random); val success = random.nextBoolean()
                        val expected = when {
                            !running.remove(id) -> Outcome.NOT_RUNNING
                            success -> { done++; Outcome.DONE }
                            (failures[id] ?: 0) == 2 -> { failed += id; Outcome.GAVE_UP }
                            else -> { failures.merge(id, 1, Int::plus); waiting.addLast(id); Outcome.RETRY }
                        }
                        assertEquals(expected, queue.finish(id, success))
                    }
                    else -> if (random.nextInt(10) == 0) { assertEquals(failed.size, queue.retryFailed()); waiting += failed; failed.clear() }
                }
                assertEquals(listOf(submitted, waiting.size, running.size, failed.size, done), queue.run { listOf(submitted, waitingCount, runningCount, failedCount, doneCount) })
                for (id in 0..submitted + 1) assertEquals(id in running, queue.isRunning(id))
            }
            while (true) { val id = queue.start() ?: break; assertEquals(waiting.removeFirst(), id) }
            assertEquals(0, waiting.size)
        }
    }

    @Test fun `a long queue needs no recursion`() {
        val queue = JobQueue(); val n = 200_000
        repeat(n) { queue.submit() }
        repeat(n) { assertEquals(it + 1, queue.start()) }
        assertNull(queue.start()); assertEquals(n, queue.runningCount)
    }

    /** One thread at a time uses the queue: the build checks that. This test is about the rest of [SharedQueue], for example that the work is there when a job starts. */
    @Test fun `every job is done once with many workers`() {
        val queue = SharedQueue<Int>(); val done = ConcurrentHashMap<Int, Int>(); val open = AtomicInteger(2_000); val failure = AtomicReference<Throwable>()
        // The queue stays nearly empty, so that a job is started as soon as it is there.
        val submitting = thread { for (item in 0 until 2_000) { while (queue.state().waiting > 0 && failure.get() == null) Thread.onSpinWait(); queue.submit(item) } }
        val working = List(8) { w -> thread {
            try {
                val random = Random(w)
                while (open.get() > 0 && failure.get() == null) {
                    val (id, item) = queue.start() ?: continue
                    when (queue.finish(id, random.nextInt(4) > 0)) {
                        Outcome.DONE -> { done.merge(item, 1, Int::plus); open.decrementAndGet() }
                        Outcome.GAVE_UP -> open.decrementAndGet()
                        else -> {}
                    }
                }
            } catch (e: Throwable) { failure.set(e) }
        } }
        (working + submitting).forEach { it.join() }
        failure.get()?.let { throw it }
        val state = queue.state()
        assertEquals(2_000, state.done + state.failed); assertEquals(state.done, done.size); assertEquals(0, state.waiting + state.running)
        assertEquals(setOf(1), done.values.toSet())
    }
}
