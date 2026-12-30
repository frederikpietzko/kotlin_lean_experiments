package korrekt.pipeline

import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Runs work at the same time: steps of one stage, and parts of a step, such as one process for each proof. There are as many threads as
 * there is work, because nearly all of it is waiting for other programs. With [parallel] off, everything runs where it is started.
 */
class Workers(val parallel: Boolean = true) : AutoCloseable {
    private val count = AtomicInteger()
    private val threads = Executors.newCachedThreadPool { work -> Thread(work, "korrekt-${count.incrementAndGet()}").apply { isDaemon = true } }

    /** Starts [body]. The function that comes back waits for the result, or throws what [body] threw. */
    fun <T> start(body: () -> T): () -> T {
        if (!parallel) { val result = runCatching(body); return { result.getOrThrow() } }
        val result = threads.submit(body)
        return { try { result.get() } catch (e: ExecutionException) { throw e.cause ?: e } }
    }

    /** [body] for every item at the same time; the results are in the order of the items. */
    fun <A, B> map(items: List<A>, body: (A) -> B): List<B> = items.map { start { body(it) } }.map { it() }

    override fun close() { threads.shutdown() }
}
