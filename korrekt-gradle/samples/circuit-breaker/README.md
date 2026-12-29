# Circuit breaker: functions that every thread may call

If a service is down, asking it again and again makes everything worse. A circuit breaker counts failures, stops asking after a few, and lets some requests through later to find out whether the service works again. This sample is about **portability**: the breaker gets functions from outside, and all threads call them.

```sh
mise run run:breaker
./gradlew :samples:circuit-breaker:core:korrektVerify
```

| Module | Content |
|---|---|
| `core` | [`Breaker`](core/src/main/kotlin/breaker/core/Breaker.kt), which decides, and [functions](core/src/main/kotlin/breaker/core/Failures.kt) that say what a failure is, verified |
| `app` | [`Protected`](app/src/main/kotlin/breaker/Protected.kt) sends requests, and the [main program](app/src/main/kotlin/breaker/Main.kt) starts a real HTTP server that breaks down. Ordinary Kotlin |

## What is proved

For all settings, all times, and every sequence of calls:

- A service that works gets every request. One that is down gets none before the pause is over.
- **It never stays shut**, even if results never arrive: once the pause is over, a request is allowed.
- It stops after exactly `maxFailures` failures in a row, and after one failure during a trial. It needs exactly `trials` successful requests to go on.
- **A result that arrives late changes nothing.** A request may take so long that the service has broken down and recovered in the meantime.
- No overflow, even if the clock shows the largest possible number.

**Not proved:** that time moves forward, that a caller reports each result once, and what `isFailure` does. See the limits below.

## How portability helps

```kotlin
class Breaker(val settings: Settings, @Trusted val isFailure: @Portable (Int) -> Boolean)
```

Every thread calls `isFailure`, so its type says `@Portable`. The build then checks each lambda that is passed in:

| | |
|---|---|
| `{ it >= limit }` with a `val limit` | accepted |
| `{ failures++; it >= 500 }` with a `var` | rejected: another thread could change it at the same time |
| `{ it in codes }` with a `MutableSet` | rejected: nobody knows if several threads can use it |
| `anyOf(statusFrom(500, 599), statusFrom(429, 429))` | accepted: functions from functions, and what they return is `@Portable` too |

`@Trusted` says that nobody proves what `isFailure` does. The breaker is proved for *every* function there, as long as it returns.

The breaker itself is in a `Guarded`. The build rejects a `Breaker` in a property, in a lambda for another thread, or as the result of `change`.

## What happened while writing it

The first version looked right. The proof found two ways to break it, and a simple test would show neither of them:

- **The same result reported twice** counted as two successful trials, and could push a counter over its limit. Now the breaker ignores more results than it has started trials.
- **A permit for the current round while nothing is allowed** broke the counters. The code never creates one, but `Permit` is public, so anybody can.

It also rejected code that was right: `report` first counted a failure and then called `start`, and in between the invariant did not hold. A function that is called in the middle of a change is a common source of mistakes, so the rule makes sense, but here it only cost time.

To measure the contracts, the core was changed in 31 places, one at a time. **Five wrong versions were still proved**, among them one that never counts failures and so never stops asking, one that counts results from before, and one where `anyOf` means "both". Each showed what the contracts did not say yet. A few more lines of contracts later, all 31 are rejected.

This is worth doing for every core. "Proved" only means that the code does what the contracts say, and nobody checks if they say enough.

## Pros

- The hard cases are results that arrive late, twice, or never. They are hard to test and easy to state.
- Functions as parameters work as usual in Kotlin, and mistakes with threads are compile errors.
- All 11 functions are proved automatically.
- The core knows no clock. Times are parameters, so the tests need no `sleep`.

## Cons and limits

- **A permit reported twice is not always noticed.** If two trials are open, one of them can report twice. `@Unique` would solve that, but a public function cannot take over an object: callers outside of the core are not checked for it.
- **The request must not happen inside of the lock.** `Protected` gets this right, but nobody would complain otherwise: `breaker.change { … request() … }` compiles, and all threads wait for one.
- **If `isFailure` throws**, the breaker may be in the middle of a change. `Guarded` then refuses every further access. That is safe, but the breaker is gone. [A test](app/src/test/kotlin/breaker/BreakerTest.kt) shows it.
- Contracts cannot say "for every status". `anyOfLaw` works around that: a function that nobody calls, with the status as a parameter.
- Wrong changes to `Breaker` are rejected without a counterexample, because the tool cannot make up functions for `isFailure`. You have to read the open claim.
- Compiling takes 10 s with proofs, and half a second without.
