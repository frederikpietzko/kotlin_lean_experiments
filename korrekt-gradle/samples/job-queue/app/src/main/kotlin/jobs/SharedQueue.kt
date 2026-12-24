package jobs

import jobs.core.JobQueue
import jobs.core.Outcome

/**
 * What the core cannot promise: that only one thread uses the queue at a time, and what the work behind an id is.
 * The queue stays private, so nobody can get around the lock.
 */
class SharedQueue<T : Any> {
    private val lock = Any()
    private val queue = JobQueue()
    private val work = HashMap<Int, T>()

    fun submit(item: T): Int? = synchronized(lock) { queue.submit()?.also { work[it] = item } }
    fun start(): Pair<Int, T>? = synchronized(lock) { queue.start()?.let { it to work.getValue(it) } }
    fun finish(id: Int, success: Boolean): Outcome = synchronized(lock) {
        queue.finish(id, success).also { if (it == Outcome.DONE) work.remove(id) }
    }
    fun retryFailed(): Int = synchronized(lock) { queue.retryFailed() }
    fun state(): State = synchronized(lock) { queue.run { State(submitted, waitingCount, runningCount, failedCount, doneCount) } }

    data class State(val submitted: Int, val waiting: Int, val running: Int, val failed: Int, val done: Int)
}
