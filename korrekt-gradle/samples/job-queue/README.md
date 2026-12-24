# Job queue: a core that changes in place

Workers take jobs out of a queue, and a job that fails is tried again. The core is **mutable**: linked lists, counters, and jobs that wander from one list to the next. It shows `@Borrow`, `@Exclusive` and `@Unique`, which are explained [here](../../tooling/README.md#objects-that-change).

```sh
mise run run:jobs
./gradlew :samples:job-queue:core:korrektVerify
```

| Module | Content |
|---|---|
| `core` | [`JobQueue`](core/src/main/kotlin/jobs/core/JobQueue.kt) and its [lists](core/src/main/kotlin/jobs/core/Jobs.kt), verified |
| `app` | Threads, a [lock](app/src/main/kotlin/jobs/SharedQueue.kt), and what a job actually does. Ordinary Kotlin |

## What is proved

For every queue and every sequence of calls:

- **No job gets lost, and none exists twice**: waiting + running + failed + done is always the number of submitted jobs.
- The counters always match the lists.
- `start` returns a job exactly if one is waiting, and that job is running afterwards.
- `finish` answers `NOT_RUNNING` exactly if the job is not running. Otherwise one running job less.
- A job that `finish` puts back has one failed attempt more than before. It gives up exactly those jobs that had failed twice already.
- No overflow, no `!!` that fails, and every loop ends.

**Not proved:** the order of the jobs, that `start` leaves the number of failed attempts alone, that the app holds the lock, and what a job does. Ordinary tests check the first three.

## How ownership helps

A job is in exactly one list, because it has exactly one owner:

```kotlin
val job = front ?: return null
front = job.next
val id = job.id
job.next = running
running = job        // no marker, so it is handed over: from here on, `job` cannot be used any more
return id
```

Leaving out `front = job.next` or `job.next = running` is a compile error, not a wrong proof: the job would have been in two lists. Classic mistakes with linked lists never get as far as the prover.

## What happened while writing it

- **A real mistake got through.** The first `retryFailed` started the job that had failed *last* first. Everything was proved, because no contract mentions the order. An [ordinary test](app/src/test/kotlin/jobs/QueueTest.kt), which compares the queue with one made of Kotlin lists, found it.
- **The first contracts were too weak.** Without `job.failures++`, a broken job would have been tried for ever, and the build still passed. One helper function, `failures(list, id)`, closed that gap, and the new contracts were proved at once.
- **The ownership check found a mistake in the design.** The first `take` returned a job that still pointed to the rest of its old list.

To measure the contracts, the core was changed in 40 places, one at a time:

| | |
|---|---|
| Rejected by the ownership check, in about 2 seconds | 8 |
| Rejected by a proof | 28 |
| Still accepted: three change the order, one resets the failed attempts in `start` | 4 |

## Pros

- Fast code stays possible: moving a job allocates nothing.
- All 11 functions are proved automatically, although the contracts talk about recursive lists.
- The invariant is written once, in `init`, and is proved for every function.

## Cons and limits

- **You build your own lists.** Kotlin's `MutableList` and arrays cannot be used in the core.
- A loop cannot change something in the middle of a list. `take` therefore moves the jobs in front to a second list, which turns their order around.
- **The order is hard to express.** "For all jobs" does not exist in contracts, so it takes helper functions and more work.
- Outside of the core there are only ids. Code there cannot hand over a `Job`, because nobody checks what else it does with it.
- The proofs assume **one thread at a time**. The lock is in the app, and only a test checks it.
- Wrong changes to `JobQueue` are rejected without a counterexample: random queues almost never satisfy the invariant. For the list functions there is one.
- Stack and memory are not part of the proof. `length` is recursive and would fail with a `StackOverflowError` for a long list. It is only used in contracts, and once for an empty list in `init`.
- Compiling takes 13 seconds with proofs, 1 second without.
