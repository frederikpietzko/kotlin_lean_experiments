# Metrics: many threads, one result

A server records how long each request took. Hundreds of threads write, and once in a while somebody wants to know what 99 % of all requests stayed below. This sample is about **contention**: who may read and who may change something while others are using it.

```sh
mise run run:metrics
./gradlew :samples:metrics:core:korrektVerify
```

| Module | Content |
|---|---|
| `core` | A mutable [`Histogram`](core/src/main/kotlin/metrics/core/Histogram.kt) with its [buckets](core/src/main/kotlin/metrics/core/Buckets.kt), and an immutable [`Snapshot`](core/src/main/kotlin/metrics/core/Snapshot.kt) that can be added up, verified |
| `app` | [`ResponseTimes`](app/src/main/kotlin/metrics/ResponseTimes.kt): one histogram and one lock for each group of threads, and the [Prometheus](https://prometheus.io/docs/instrumenting/exposition_formats/) text format. Ordinary Kotlin |

## What is proved

- **Every value is counted exactly once, and in the right bucket.** For every limit, the values up to it are one more after recording a value that belongs there, and otherwise as many as before.
- Nothing gets lost when a snapshot is taken and the histogram starts again.
- A snapshot has the same limits as its histogram, and the buckets always add up to the total.
- `plus` adds up exactly the values of both, or says that the limits are different or that it is too much.
- `quantile` returns the *lowest* limit that covers enough values, or null if there is none.
- No overflow, no `!!` that fails, and every recursion ends.

**Not proved:** what `ResponseTimes` does with its locks, and the output for Prometheus.

## Two kinds of objects

| | `Histogram` | `Snapshot` |
|---|---|---|
| | changes in place, no allocation for a value | never changes |
| Several threads | only in a `Guarded` | without a lock, everywhere |
| In the core | `@Exclusive` to record, `@Borrow` to read | ordinary Kotlin |

```kotlin
private val histograms = List(stripes) { Guarded(Histogram(limits)) }

fun record(millis: Int) { … mine.change { it.record(millis) } … }       // one thread at a time
fun snapshot(): Snapshot = sum { h -> h.look { it.snapshot() } }        // several can read, nobody writes
fun takeAll(): Snapshot = sum { h -> h.change { it.takeAll() } }        // reads and clears in one step
```

`look { it.record(1) }` does not compile, because nothing can change inside of `look`. Neither does `look { it }`, because then the histogram could be used without its lock. A `Snapshot` can leave the lock, and the parts are added up while others go on writing.

`record` borrows a bucket **in the middle of the list** and changes it there. Nobody hands the list over and takes it back, as in the [order book](../order-book):

```kotlin
return count(@Exclusive list.next, value, limits?.next)
```

The checker knows that `list` cannot be used in the meantime.

## Does it scale?

Recording 20 million values, on the computer that this was written on:

| | 1 histogram | 32 histograms |
|---|---|---|
| 1 thread | 95 million per second | 112 million per second |
| 8 threads | 53 million per second | 434 million per second |

With one lock, eight threads are slower than one. The proofs are the same for both: they are about one histogram and don't care how many there are.

## What happened while writing it

- **The design changed because of a rule.** `Histogram.add(@Borrow other)` was rejected: a caller outside of the core could write `h.add(h)`, and then it would change the object it is reading. An immutable `Snapshot` with `plus` turned out to be better anyway, because it needs no lock.
- **An invariant was wrong, not the code.** Adding up all buckets could overflow, and the tool showed a counterexample. The second version stopped at a limit, which made a longer list smaller than a shorter one in some cases. Now the sum stays at the largest number.
- **The proof cannot find what nobody claims.** That reading and clearing have to happen in one `change` is a comment in the app, not a contract. `look { it.snapshot() }` followed by `change { it.takeAll() }` compiles, and values that arrive in between are lost.

To measure the contracts, the core was changed in 31 places, one at a time. Two wrong versions were still proved, and one of them is bad: **it counted only what belongs into the first bucket**, and everything else as "over all limits". All totals were right, and no contract said more than that. Now `count` also says what happens up to *any* limit. Since then, all 32 changes are rejected, 28 of them with a counterexample.

An [ordinary test](app/src/test/kotlin/metrics/MetricsTest.kt) that compares the histogram with a list of all the values finds this as well.

## Pros

- Two kinds of objects, and the compiler knows the rules for both. The mistakes that make metrics wrong now and then under load don't compile.
- All 25 functions are proved automatically.
- `record` allocates nothing.

## Cons and limits

- **No lists and arrays in the core.** The limits are a linked list, and `record` walks through it. A real library uses an array.
- **What belongs into one lock** is up to you, see above.
- Recursion again: a test uses 1,000 limits. The proof does not know that the stack ends somewhere.
- The threads are distributed by their id. That is good enough here, but with virtual threads each request has a new one.
- Prometheus histograms usually have a sum of all values as well (`_sum`). It is left out here.
- Compiling takes 23 s with proofs, and half a second without.
