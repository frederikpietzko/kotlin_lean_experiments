package breaker.core

import korrekt.*

public enum class State {
    /** The service works. */ CLOSED,
    /** It is down, so nobody asks it. */ OPEN,
    /** A few requests find out whether it works again. */ HALF_OPEN,
}

/** Stops after [maxFailures] failures in a row, waits for [pause] milliseconds, and needs [trials] successful requests to go on. */
public data class Settings(val maxFailures: Int, val pause: Long, val trials: Int) {
    init { require(maxFailures in 1..1_000 && pause in 1..86_400_000 && trials in 1..100) }
}

/** Whoever has one may send one request, and reports the result with it. */
public data class Permit(val round: Long)

/**
 * Decides whether a service that is down gets a request. It knows nothing about threads, clocks or requests: times are passed in, in milliseconds.
 * The breaker changes in place, so only one thread at a time may use it. The build only accepts callers that make sure of that, usually with a `Guarded`.
 */
public class Breaker(public val settings: Settings, @Trusted public val isFailure: @Portable (Int) -> Boolean) {
    public var state: State = State.CLOSED
        private set
    /** At this time, at the latest, the next request is allowed. */
    public var retryAt: Long = Long.MIN_VALUE
        private set
    /** Changes with the state, so that results from before can be told apart. */
    private var round: Long = 0
    private var failures: Int = 0
    private var started: Int = 0
    private var succeeded: Int = 0

    init {
        require(failures in 0 until settings.maxFailures && (state == State.CLOSED || failures == 0))
        require(succeeded in 0..started && started <= settings.trials && succeeded < settings.trials)
        require(state == State.HALF_OPEN || started == 0)
    }

    /** Asks for permission to send a request at the time [now]. */
    @Exclusive public fun allow(now: Long): Permit? {
        ensures { r: Permit? -> r == null || counts(r) }
        // A service that works gets every request, and one that is down gets none.
        ensures { r: Permit? -> old(state) != State.CLOSED || r != null && state == State.CLOSED }
        ensures { r: Permit? -> old(state) != State.OPEN || (r != null) == (now >= old(retryAt)) }
        // It never stays shut, even if results never arrive.
        ensures { r: Permit? -> r != null || now < old(retryAt) }
        if (state == State.CLOSED) return Permit(round)
        if (now >= retryAt) start(State.HALF_OPEN, now)
        if (state == State.OPEN || started == settings.trials) return null
        started++
        return Permit(round)
    }

    /** Reports the result of a request. */
    @Exclusive public fun report(permit: Permit, status: Int, now: Long) {
        // A result that arrives late, after the state has changed, says nothing about the service now.
        ensures { permit.round == old(round) || !old(counts(permit)) }
        ensures { old(counts(permit)) || state == old(state) && retryAt == old(retryAt) && failures == old(failures) && succeeded == old(succeeded) }
        ensures { !old(counts(permit)) || !isFailure(status) || state == (if (old(state) == State.CLOSED && old(failures) + 1 < settings.maxFailures) State.CLOSED else State.OPEN) }
        ensures { !old(counts(permit)) || isFailure(status) || state == (if (old(state) == State.CLOSED || old(succeeded) + 1 == settings.trials) State.CLOSED else State.HALF_OPEN) }
        // While the state stays the same, failures in a row and successful trials are counted.
        ensures { !old(counts(permit)) || state != State.CLOSED || old(state) != State.CLOSED || failures == (if (isFailure(status)) old(failures) + 1 else 0) }
        ensures { !old(counts(permit)) || state != State.HALF_OPEN || succeeded == old(succeeded) + 1 }
        ensures { state != State.OPEN || old(state) == State.OPEN || retryAt <= now + settings.pause }
        if (!counts(permit)) return
        if (isFailure(status)) {
            if (state == State.HALF_OPEN || failures + 1 == settings.maxFailures) start(State.OPEN, now) else failures++
        } else {
            if (state == State.CLOSED) failures = 0
            else if (succeeded + 1 == settings.trials) start(State.CLOSED, now) else succeeded++
        }
    }

    /** Does the result of this request still count? Not if the state has changed since, or if there are more results than trials. */
    @Borrow public fun counts(permit: Permit): Boolean = permit.round == round && (state == State.CLOSED || state == State.HALF_OPEN && succeeded < started)

    @Exclusive private fun start(next: State, now: Long) {
        ensures { state == next && failures == 0 && started == 0 && succeeded == 0 }
        ensures { retryAt == (if (now > Long.MAX_VALUE - settings.pause) Long.MAX_VALUE else now + settings.pause) }
        ensures { round != old(round) }
        state = next
        retryAt = if (now > Long.MAX_VALUE - settings.pause) Long.MAX_VALUE else now + settings.pause
        round = if (round == Long.MAX_VALUE) 0 else round + 1
        failures = 0
        started = 0
        succeeded = 0
    }
}
