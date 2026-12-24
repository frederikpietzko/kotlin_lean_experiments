package gate.app

import gate.core.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.response.*
import java.util.concurrent.ConcurrentHashMap

/** Keeps one bucket per client. The core decides; this class owns the state, the clock and the atomic update. */
class RateLimiter(private val policy: Policy, private val clock: () -> Long = System::currentTimeMillis) {
    private val buckets = ConcurrentHashMap<String, Bucket>()

    fun check(client: String): Verdict {
        lateinit var verdict: Verdict
        buckets.compute(client) { _, old -> // atomic per client
            val now = Time(clock())
            verdict = request(policy, old ?: fullBucket(policy, now), now)
            when (val v = verdict) { is Allowed -> v.bucket; is Limited -> v.bucket }
        }
        return verdict
    }
}

class RateLimitConfig { var limiter = RateLimiter(Policy(capacity = 20, perSecond = 5)) }

/** `install(RateLimit) { limiter = RateLimiter(Policy(capacity = 3, perSecond = 1)) }` */
val RateLimit = createApplicationPlugin("RateLimit", ::RateLimitConfig) {
    val limiter = pluginConfig.limiter
    onCall { call ->
        val verdict = limiter.check(call.request.origin.remoteHost)
        if (verdict is Limited) {
            // The header has whole seconds. Rounding up keeps the promise that waiting is enough.
            call.response.header(HttpHeaders.RetryAfter, (verdict.retryAfterMillis + 999) / 1000)
            call.respondText("Too many requests, try again in ${verdict.retryAfterMillis} ms", status = HttpStatusCode.TooManyRequests)
        }
    }
}
