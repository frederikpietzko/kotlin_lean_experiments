package jobs.core

import korrekt.*

/** How many jobs a queue accepts during its life. */
public const val MAX_JOBS: Int = 1_000_000_000

public enum class Outcome { DONE, RETRY, GAVE_UP, NOT_RUNNING }

/**
 * First in, first out. A job that fails is tried again, three times in all.
 * The queue changes in place, so only one thread at a time may use it. The build only accepts callers that make sure of that, usually with a `Guarded`.
 */
public class JobQueue {
    /** The next jobs to start. */
    private var front: Job? = null
    /** The jobs after those, the newest first. */
    private var back: Job? = null
    private var running: Job? = null
    private var failed: Job? = null

    public var submitted: Int = 0
        private set
    public var waitingCount: Int = 0
        private set
    public var runningCount: Int = 0
        private set
    public var failedCount: Int = 0
        private set
    public var doneCount: Int = 0
        private set

    init {
        require(submitted in 0..MAX_JOBS && waitingCount >= 0 && runningCount >= 0 && failedCount >= 0 && doneCount >= 0)
        // No job gets lost, and none exists twice.
        require(0L + waitingCount + runningCount + failedCount + doneCount == 0L + submitted)
        // The counters are right.
        require(0L + length(front) + length(back) == 0L + waitingCount)
        require(length(running) == runningCount && length(failed) == failedCount)
    }

    /** Adds a job and returns its id, or null if the queue has had [MAX_JOBS] jobs. */
    @Exclusive public fun submit(): Int? {
        ensures { r: Int? -> (r == null) == (old(submitted) == MAX_JOBS) }
        ensures { r: Int? -> r == null || r == submitted && submitted == old(submitted) + 1 && waitingCount == old(waitingCount) + 1 }
        ensures { r: Int? -> r == null || failures(back, r) == 0 } // the new job waits, under this id
        if (submitted == MAX_JOBS) return null
        submitted++
        val job = Job(submitted)
        job.next = back
        back = job
        waitingCount++
        return submitted
    }

    /** Moves the next job to the running ones and returns its id. */
    @Exclusive public fun start(): Int? {
        ensures { r: Int? -> (r == null) == (old(waitingCount) == 0) }
        ensures { r: Int? -> r == null || waitingCount == old(waitingCount) - 1 && isRunning(r) }
        if (front == null) {
            front = moveAll(back, null)
            back = null
        }
        val job = front ?: return null
        front = job.next
        waitingCount--
        val id = job.id
        job.next = running
        running = job // from here on, the job belongs to that list
        runningCount++
        return id
    }

    /** Reports the result of a running job. */
    @Exclusive public fun finish(id: Int, success: Boolean): Outcome {
        ensures { r: Outcome -> (r == Outcome.NOT_RUNNING) == !old(isRunning(id)) }
        ensures { r: Outcome -> r == Outcome.NOT_RUNNING || runningCount == old(runningCount) - 1 }
        ensures { r: Outcome -> r == Outcome.NOT_RUNNING || success == (r == Outcome.DONE) }
        // Nothing is tried for ever: a job that waits again has failed once more, and after the last attempt it gives up.
        ensures { r: Outcome -> r != Outcome.RETRY || failures(back, id) == old(failures(running, id))!! + 1 }
        ensures { r: Outcome -> r != Outcome.GAVE_UP || old(failures(running, id)) == MAX_FAILURES }
        ensures { r: Outcome -> doneCount == old(doneCount) + (if (r == Outcome.DONE) 1 else 0) }
        ensures { r: Outcome -> failedCount == old(failedCount) + (if (r == Outcome.GAVE_UP) 1 else 0) }
        val taken = take(running, id)
        running = taken.rest
        val job = taken.job ?: return Outcome.NOT_RUNNING
        runningCount--
        if (success) {
            doneCount++
            return Outcome.DONE
        }
        if (job.failures == MAX_FAILURES) {
            job.next = failed
            failed = job
            failedCount++
            return Outcome.GAVE_UP
        }
        job.failures++
        job.next = back
        back = job
        waitingCount++
        return Outcome.RETRY
    }

    /** Gives every failed job one more chance, and returns how many there are. */
    @Exclusive public fun retryFailed(): Int {
        ensures { r: Int -> r == old(failedCount) && failedCount == 0 && waitingCount == old(waitingCount) + r }
        // Moving turns the order around. Twice, so that the job that failed first starts first.
        back = moveAll(moveAll(failed, null), back)
        failed = null
        val n = failedCount
        waitingCount += n
        failedCount = 0
        return n
    }

    @Borrow public fun isRunning(id: Int): Boolean = failures(@Borrow running, id) != null
}
