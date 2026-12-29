# Log merge: sorting with several threads, proved

Several servers write logs, and somebody wants to read them as one, by time. The core collects lines and sorts them with a merge sort that works **in place** and, for long lists, **with several threads**. This sample is about `parallel` inside of the core.

```sh
mise run run:logs
./gradlew :samples:log-merge:core:korrektVerify
```

| Module | Content |
|---|---|
| `core` | The [merge sort](core/src/main/kotlin/logs/core/Sort.kt), and a [`Log`](core/src/main/kotlin/logs/core/Log.kt) that uses it, verified |
| `app` | [`LogMerger`](app/src/main/kotlin/logs/LogMerger.kt) reads one file per thread. Ordinary Kotlin |

## What is proved

- **The result is sorted**, and lines of the same time keep the order in which their server wrote them.
- **No line gets lost, and none is there twice**: for *every possible line*, the result contains it exactly as often as the input.
- `next` never hands out a line if the one behind it belongs before it: by time, then by server, then in the order in which it was written.
- The threads never touch the same entry, and every loop and recursion ends.

**Not proved:** that `next` returns the first of *all* lines. The list is proved to be sorted, and `next` takes its first entry, but the last step from "every entry fits the next one" to "the first one fits all" is in no contract. An ordinary test compares everything with the library's sorting. Reading files is not proved either.

## How `parallel` is proved

```kotlin
val halves = split(list, any)
var a = halves.a
var b = halves.b
if (size < LONG) {
    a = sort(a, size / 2, !up, any)
    b = sort(b, size - size / 2, !up, any)
} else {
    parallel({ a = sort(a, size / 2, !up, any) }, { b = sort(b, size - size / 2, !up, any) })
}
return merge(a, b, size, !up, any)
```

For the prover, both branches are the same: one half after the other. That is only true if the halves have nothing in common, and **ownership** makes sure of it: every entry is in exactly one list, `split` returns two lists, and each lambda uses only one of them. If the second lambda used `a` as well, the code would not compile.

So nobody has to prove anything about threads. The proof is the one for a sequential merge sort.

## For every possible line

A contract cannot say "for all lines". But a function can have one more parameter that it never looks at:

```kotlin
internal fun sort(@Unique list: Entry?, size: Int, up: Boolean, any: Line): Entry? {
    ensures { r: Entry? -> ordered(r, up) && size(r) == size.toLong() && count(r, any) == old(count(list, any)) }
```

The proof holds for every value of `any`, so it holds for all lines. The price is a parameter that looks odd, and that is really passed along at run time.

## Is it fast?

Sorting 1,000,000 lines, on the computer that this was written on:

| | Median of 15 runs |
|---|---|
| Core, 5,000 lines or more with `parallel` | 80 to 90 ms |
| Core, one thread | 430 ms |
| Kotlin's `sortedWith`, one thread | 130 ms |
| Java's `Arrays.parallelSort` | 10 ms |

**No.** `parallel` makes the core five times faster, on a computer with 18 cores, and that is enough to beat the usual `sortedWith`. But Java's own parallel sort is eight times faster than the proved one. It works on an array, where the next element is right behind the last one. The core has no arrays, so it follows pointers through a linked list. Use this sample to see how threads are proved, not to sort.

## What happened while writing it

- **The code was right from the start**, and the proof took most of the time: what a loop with three lists keeps true at each step takes three invariants, for order, length, and content.
- **One helper is only there for the prover.** That one of two lines can always come first follows from three comparisons, but the prover did not see that this was needed. `oneFits` says it, and the loop calls it.
- **The prover itself had gaps.** A fact about division sent it round in circles, and it did not know that `!!up` is `up`. Wrong versions of `merge` even ran into the time limit of five minutes, and the message did not say which function was the problem. All of this is fixed.
- **The contracts are recursive, the code is not.** A million entries are too many for a recursive `merge`, so it is a loop. `size` and `ordered` may be recursive, because only contracts call them, and those cost nothing at run time.

To measure the contracts, the core was changed in 34 places, one at a time:

| | |
|---|---|
| Rejected by the ownership check, in 2 to 4 seconds. Two of them used the same list in both threads | 8 |
| Rejected by Kotlin itself | 1 |
| Rejected by a proof, 20 of them with a counterexample | 24 |
| Accepted | 1 |

The one that is accepted sorts a list again that is sorted already, so it is only slower.

**At first, two more got through, and they were bad:** `isBefore` with the latest line first, and `isBefore` without the server. The contracts of `sort` and `next` called `isBefore` as well, so the claim was wrong in the same way as the code, and the proof was fine with it. Now the contract of `next` says in its own words what the order is. A function that is used by the code *and* by its contract needs a second description somewhere.

## Pros

- Code with threads is proved like code without them.
- The contracts say all there is to say about sorting. Whoever changes the code, a person or an AI, hardly gets it wrong without noticing: see the table above.
- All 13 functions are proved automatically.

## Cons and limits

- **Compiling takes 74 s with proofs**, most of it for `merge` alone, and half a second without. The result is kept as long as the core doesn't change, but every change costs that much again. While working on it, `-Pkorrekt.timeout=20` helps: it stops after 20 seconds, says which functions are not finished, and still looks for a counterexample.
- `parallel` takes only what the checker can tell apart. Two halves of an *array* would not work, because nobody sees that the indices are different. In the core, there are no arrays anyway.
- That `LONG` is a good number is measured, not proved. The same goes for how fast anything is.
- `add` checks each line under the lock. `LogMerger` therefore adds 1,000 lines at a time.
