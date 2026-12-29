package korrekt

/*
 * What several threads can share. An immutable object needs nothing. A mutable object of the core belongs to one thread at a time:
 * it is either local, or it is inside of a `Guarded`. For functions, the type has to say it, because nobody can see what is in them.
 */

/**
 * On a function type: any thread can call the function, also several at once. Such a lambda cannot use a `var` from around it. Of a mutable
 * object it can only use what never changes, and of other functions only those that are `@Portable` as well.
 *
 * On a class: you promise that several threads can use its objects. Nobody checks this. It is meant for classes that lock by themselves.
 */
@Target(AnnotationTarget.TYPE, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
public annotation class Portable

/**
 * On a parameter with a function type, in a public function or class of the core: the proofs trust whoever passes the function. It has to return
 * for every argument, and always with the same result for the same argument. Without the marker, code that is not verified cannot pass functions to the core.
 *
 * If such a function throws an exception anyway, the core stops with a [BrokenPromise].
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
public annotation class Trusted

/** A `@Trusted` function threw an exception in the middle of verified code. The objects that this code was changing may be broken. */
public class BrokenPromise(cause: Throwable) : Error("a @Trusted function, called by verified code, threw $cause", cause)

/**
 * A mutable object of the core and its lock. The object can only be reached through [change] and [look], so no thread can forget the lock.
 *
 *     val queue = Guarded(JobQueue())
 *     queue.change { it.submit() }
 *     queue.look { it.waitingCount }
 *
 * The compiler plugin checks what the lock alone cannot do: nobody keeps the object that was put in or gets hold of it inside of [change] and [look],
 * and [look] changes nothing.
 *
 * Inside of [change] and [look], the same thread cannot use the same `Guarded` again: that fails with an [IllegalStateException].
 * Two threads that use two of them in different order can wait for each other forever, as with every lock.
 */
@Portable
public expect class Guarded<T : Any>(value: T) {
    /**
     * Gives the object to [action] while no other thread can use it. If an [Error] ends [action], such as a stack overflow or a [BrokenPromise], the
     * object may be only half changed. Nobody can use it afterwards. Exceptions of your own code do no harm: they cannot start in the middle of the core.
     */
    public fun <R> change(action: (T) -> R): R

    /** Gives the object to [action], which can only read it. Several threads can do this at the same time. */
    public fun <R> look(action: (T) -> R): R
}

/**
 * Runs both functions, if possible at the same time, and returns when both are finished.
 *
 * In the core, [first] and [second] can also change objects and variables from around them, if neither of them touches what the other one changes.
 * This is worth it only if both do a lot of work: starting a second thread costs some microseconds.
 */
public fun parallel(first: @Portable () -> Unit, second: @Portable () -> Unit) { parallel(first, second) { _, _ -> } }

/** Computes both results, if possible at the same time, and [combine]s them. */
public expect fun <A, B, R> parallel(first: @Portable () -> A, second: @Portable () -> B, combine: (A, B) -> R): R

internal const val NESTED: String = "this thread already uses this Guarded object: 'change' and 'look' cannot be called again inside of them"
internal const val BROKEN: String = "an error interrupted an earlier change of this object, so it may be only half changed"
