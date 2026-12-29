@file:OptIn(ObsoleteWorkersApi::class, ExperimentalNativeApi::class)

package korrekt

import kotlin.concurrent.AtomicInt
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.ThreadLocal
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker

/** What the current thread is using, or the thread that waits for it in [parallel]. */
@ThreadLocal
private var inUse: Use? = null
private class Use(val guarded: Guarded<*>, val outer: Use?)
private operator fun Use?.contains(g: Guarded<*>): Boolean { var u = this; while (u != null) { if (u.guarded === g) return true; u = u.outer }; return false }

@Portable
public actual class Guarded<T : Any> actual constructor(private val value: T) {
    /** -1: a thread changes the object. n > 0: n threads look at it. */
    private val state = AtomicInt(0)
    private val waitingToChange = AtomicInt(0)
    private var broken: Throwable? = null

    public actual fun <R> change(action: (T) -> R): R {
        val before = inUse
        check(this !in before) { NESTED }
        val _ = waitingToChange.addAndGet(1)
        waitUntil { state.compareAndSet(0, -1) }
        val _ = waitingToChange.addAndGet(-1)
        inUse = Use(this, before)
        try {
            broken?.let { throw IllegalStateException(BROKEN, it) }
            return action(value)
        } catch (e: Error) {
            broken = e
            throw e
        } finally {
            inUse = before
            state.value = 0
        }
    }

    public actual fun <R> look(action: (T) -> R): R {
        val before = inUse
        check(this !in before) { NESTED }
        // Whoever wants to change the object goes first. Otherwise many readers could keep it waiting forever.
        waitUntil { val n = state.value; n >= 0 && waitingToChange.value == 0 && state.compareAndSet(n, n + 1) }
        inUse = Use(this, before)
        try {
            broken?.let { throw IllegalStateException(BROKEN, it) }
            return action(value)
        } finally {
            inUse = before
            val _ = state.addAndGet(-1)
        }
    }
}

private inline fun waitUntil(done: () -> Boolean) {
    var tries = 0
    while (!done()) if (++tries > 100) Worker.current.park(if (tries < 1000) 10 else 200)
}

private val running = AtomicInt(0)

public actual fun <A, B, R> parallel(first: @Portable () -> A, second: @Portable () -> B, combine: (A, B) -> R): R {
    // Every thread costs memory, so there are at most as many as the machine has processors.
    if (running.addAndGet(1) >= Platform.getAvailableProcessors()) {
        val _ = running.addAndGet(-1)
        return combine(first(), second())
    }
    val worker = Worker.start()
    try {
        val other = worker.execute(TransferMode.SAFE, { second to inUse }) { (body, use) -> inUse = use; runCatching(body) }
        val a = runCatching(first)
        val b = other.result // also if the first one failed: nothing keeps running
        return combine(a.getOrThrow(), b.getOrThrow())
    } finally {
        worker.requestTermination().result
        val _ = running.addAndGet(-1)
    }
}
