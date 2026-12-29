package breaker

import breaker.core.Breaker
import breaker.core.Settings
import breaker.core.State
import korrekt.Guarded
import korrekt.Portable

/** What [Protected.call] reports if a request ends with an exception. */
const val NO_ANSWER = 599

/**
 * Sends requests to a service as long as it works. All threads share one breaker. The lock is only held while the breaker decides, never during a request.
 *
 * [isFailure], [onChange] and [clock] are called by any thread. That is why their types say `@Portable`: the build rejects lambdas that count in a
 * plain `var`, for example.
 */
class Protected(
    settings: Settings,
    isFailure: @Portable (Int) -> Boolean,
    private val onChange: @Portable (State) -> Unit = {},
    private val clock: @Portable () -> Long = { System.nanoTime() / 1_000_000 },
) {
    private val breaker = Guarded(Breaker(settings, isFailure))

    fun state(): State = breaker.look { it.state }

    /** The status of the answer, or null if the service is not asked at all because it is down. */
    fun call(request: () -> Int): Int? {
        val (permit, before) = changing { it.allow(clock()) }
        if (before != null) onChange(before)
        if (permit == null) return null
        var status = NO_ANSWER
        try {
            status = request()
        } finally {
            val (_, after) = changing { it.report(permit, status, clock()) }
            if (after != null) onChange(after)
        }
        return status
    }

    /** The result, and the new state if there is one. Others are told about it later, without the lock: what they do could take long, or ask for the state. */
    private inline fun <T> changing(crossinline action: (Breaker) -> T): Pair<T, State?> = breaker.change { b ->
        val before = b.state
        val result = action(b)
        result to b.state.takeIf { it != before }
    }
}
