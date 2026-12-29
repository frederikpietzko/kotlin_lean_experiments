package jobs

import jobs.core.JobQueue
import jobs.core.Outcome
import korrekt.Guarded
import java.util.concurrent.ConcurrentHashMap

/**
 * What the core cannot promise: that only one thread uses the queue at a time, and what the work behind an id is.
 * The build makes sure that the queue is only used through [Guarded], which holds the lock.
 */
class SharedQueue<T : Any> {
    private val queue = Guarded(JobQueue())
    private val work = ConcurrentHashMap<Int, T>()

    /** Stores the work before the lock is released. Otherwise another thread could start the job without finding it. */
    fun submit(item: T): Int? = queue.change { q -> q.submit()?.also { work[it] = item } }
    fun start(): Pair<Int, T>? = queue.change { it.start() }?.let { it to work.getValue(it) }
    fun finish(id: Int, success: Boolean): Outcome = queue.change { it.finish(id, success) }.also { if (it == Outcome.DONE) work.remove(id) }
    fun retryFailed(): Int = queue.change { it.retryFailed() }
    /** Several threads can look at the same time. */
    fun state(): State = queue.look { State(it.submitted, it.waitingCount, it.runningCount, it.failedCount, it.doneCount) }

    data class State(val submitted: Int, val waiting: Int, val running: Int, val failed: Int, val done: Int)
}
