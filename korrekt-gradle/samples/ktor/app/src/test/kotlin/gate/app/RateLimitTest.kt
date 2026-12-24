package gate.app

import gate.core.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.testing.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Covers what the proof does not see: HTTP, the clock, and many threads. */
class RateLimitTest {
    private var now = 1_000_000L
    private fun limiter(capacity: Long, perSecond: Long) = RateLimiter(Policy(capacity, perSecond)) { now }

    @Test fun `answers 429 and lets a patient client through`() = testApplication {
        application { quotes(limiter(capacity = 2, perSecond = 2)) }
        repeat(2) { assertEquals(HttpStatusCode.OK, client.get("/quote").status) }
        val limited = client.get("/quote")
        assertEquals(HttpStatusCode.TooManyRequests, limited.status)
        assertEquals("1", limited.headers[HttpHeaders.RetryAfter])
        now += 500
        assertEquals(HttpStatusCode.OK, client.get("/quote").status)
        assertEquals(HttpStatusCode.TooManyRequests, client.get("/quote").status)
    }

    @Test fun `many threads together get exactly the capacity`() {
        val limiter = limiter(capacity = 100, perSecond = 1); val allowed = AtomicInteger()
        Executors.newFixedThreadPool(8).use { pool -> repeat(1000) { pool.submit { if (limiter.check("a") is Allowed) allowed.incrementAndGet() } } }
        assertEquals(100, allowed.get())
        assertEquals(true, limiter.check("b") is Allowed)
    }

    @Test fun `a clock that jumps back neither helps nor hurts`() {
        val limiter = limiter(capacity = 1, perSecond = 1)
        limiter.check("a"); now -= 50_000
        assertEquals(1000, (limiter.check("a") as Limited).retryAfterMillis)
    }
}
