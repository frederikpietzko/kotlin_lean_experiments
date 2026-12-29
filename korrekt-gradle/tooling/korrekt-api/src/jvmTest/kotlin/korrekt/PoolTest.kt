package korrekt

import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.ForkJoinTask
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PoolTest {
    private fun <T> task(body: () -> T): ForkJoinTask<T> = ForkJoinTask.adapt(Callable { body() })

    /**
     * A thread that waits must not start something else, which could need the object that this thread is using.
     * `ForkJoinTask.join` does that here: the thread that runs the second half still has [unrelated] in its queue.
     */
    @Test fun waitingRunsNoOtherTasks() {
        val g = Guarded(IntArray(1)); val pool = ForkJoinPool(2)
        val changing = CountDownLatch(1); val secondHalf = CountDownLatch(1)
        val result = pool.submit(Callable {
            val change = task { g.change { changing.countDown(); parallel({ assertTrue(secondHalf.await(10, SECONDS)) }, { secondHalf.countDown(); Thread.sleep(100) }); it[0] = 7 } }.fork()
            val unrelated = task { g.look { it[0] } }.fork()
            assertTrue(changing.await(10, SECONDS)) // the other thread took the first task
            change.join() // this one helps, and takes the second half
            unrelated.join()
        })
        assertEquals(7, result.get(30, SECONDS)); pool.shutdown()
    }
}
