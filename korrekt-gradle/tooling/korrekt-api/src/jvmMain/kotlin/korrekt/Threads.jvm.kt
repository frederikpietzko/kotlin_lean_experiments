package korrekt

import java.util.concurrent.CountDownLatch
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.RecursiveAction
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.locks.ReentrantReadWriteLock

/** What the current thread is using, or the thread that waits for it in [parallel]. */
private val inUse = ThreadLocal<Use?>()
private class Use(val guarded: Guarded<*>, val outer: Use?)
private operator fun Use?.contains(g: Guarded<*>): Boolean { var u = this; while (u != null) { if (u.guarded === g) return true; u = u.outer }; return false }

@Portable
public actual class Guarded<T : Any> actual constructor(private val value: T) {
    private val lock = ReentrantReadWriteLock()
    private var broken: Throwable? = null

    public actual fun <R> change(action: (T) -> R): R {
        val before = inUse.get()
        check(this !in before) { NESTED }
        lock.writeLock().lock()
        try {
            inUse.set(Use(this, before))
            broken?.let { throw IllegalStateException(BROKEN, it) }
            return action(value)
        } catch (e: Error) {
            broken = e
            throw e
        } finally {
            inUse.set(before)
            lock.writeLock().unlock()
        }
    }

    public actual fun <R> look(action: (T) -> R): R {
        val before = inUse.get()
        check(this !in before) { NESTED }
        lock.readLock().lock()
        try {
            inUse.set(Use(this, before))
            broken?.let { throw IllegalStateException(BROKEN, it) }
            return action(value)
        } finally {
            inUse.set(before)
            lock.readLock().unlock()
        }
    }
}

private class Other<B>(private val body: () -> B, private val use: Use?) : RecursiveAction(), ForkJoinPool.ManagedBlocker {
    private val done = CountDownLatch(1)
    private var result: Result<B>? = null

    public override fun compute() {
        val before = inUse.get()
        inUse.set(use)
        result = runCatching(body)
        inUse.set(before)
        done.countDown()
    }

    /** Unlike `join`, this never runs other tasks while it waits. They could need something that this thread has locked. */
    fun await(): Result<B> {
        if (tryUnfork()) compute()
        // More threads than the pool allows are waiting already. The task is running, so this one can wait without a replacement.
        else try { ForkJoinPool.managedBlock(this) } catch (_: RejectedExecutionException) { waitForIt() }
        return result!!
    }
    private fun waitForIt() {
        var interrupted = false
        while (true) try { done.await(); break } catch (_: InterruptedException) { interrupted = true }
        if (interrupted) Thread.currentThread().interrupt()
    }
    override fun block(): Boolean { waitForIt(); return true }
    override fun isReleasable(): Boolean = done.count == 0L
}

public actual fun <A, B, R> parallel(first: @Portable () -> A, second: @Portable () -> B, combine: (A, B) -> R): R {
    val other = Other(second, inUse.get())
    other.fork() // outside of a pool, this uses the common one
    val a = runCatching(first)
    val b = other.await() // also if the first one failed: nothing keeps running
    return combine(a.getOrThrow(), b.getOrThrow())
}
