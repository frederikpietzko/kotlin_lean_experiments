# Ktor: rate limiter

A token bucket in the verified [`core`](core/src/main/kotlin/gate/core/TokenBucket.kt), used as a Ktor plugin in [`app`](app/src/main/kotlin/gate/app/RateLimiter.kt). Each client can send a burst of requests and then a fixed number per second. Whoever is too fast gets `429` with a `Retry-After` header.

```sh
mise run run:ktor               # http://localhost:8080/quote, bursts of 3, then 1 per second
for i in 1 2 3 4; do curl -i localhost:8080/quote; done
```

Ktor 3.6.3 with Netty.

## What is proved

For every policy, bucket and time:

- A bucket never holds more than its capacity, and never more than was earned by waiting.
- Nothing gets lost to rounding, unless the bucket is full.
- A request is allowed exactly if there is enough in the bucket.
- **A client that waits as long as it was told to is let through** (`waitingIsEnough`).
- A clock that jumps back does no harm, and nothing overflows up to the year 2100.

**Not proved:** that each client has one bucket, that updates are atomic (`ConcurrentHashMap.compute`), the clock, the HTTP header, and that a client is recognised by its address.

## What happened while writing it

- **Overflow.** The first version allowed times for which `elapsed * perSecond` does not fit into a `Long`.
- **A promise that nobody had written down.** "Waiting is enough" could not be proved at first, because the contract of `request` never said that `retryAfterMillis` is long enough. The code was right, the contract was silent.
- **A contract that allowed no limit at all.** For a while, the contract of `refill` was also satisfied by "always return a full bucket". The law `fullStaysFull` brought this to light.
- **The same fact, written differently.** `r.updated == (if (now > updated) now else updated)` made two other proofs fail. As inequalities, everything was proved.

## The hand-written proof

`waitingIsEnough` multiplies two unknown numbers, and the automation cannot handle that in general. [`TokenBucket.lean`](core/src/main/kotlin/gate/core/TokenBucket.lean) proves it in 17 lines, comments included. It took about five attempts, with the generated Lean code open next to it. **Without Lean knowledge, this would have been the end of the road**, and the law would have become a test.

## Pros

- Time and rounding are hard to test well, and here they are covered completely.
- Because the core gets the time as a parameter, the tests of the app need no waiting either.
- Laws such as `waitingIsEnough` say more about a rate limiter than any example.

## Cons and limits

- Multiplication and division of two variables are where the automation gives up first.
- Slowest to give feedback: about 11 seconds if all is well, and up to 43 if something is wrong.
- Messages about contracts that call other functions show Lean-like formulas. The counterexample is usually easier to read.
- No `suspend`, no coroutines, no `kotlin.time` in the core. The value class `Time` replaces it.
- The buckets of clients that never come back stay in memory. That is a simplification of this sample, and no proof points it out.
