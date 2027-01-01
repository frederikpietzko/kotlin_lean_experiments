---
name: korrekt-use
description: How to write Kotlin that korrekt verifies - build setup, contracts (requires/ensures/invariant/decreases), ownership markers (@Borrow/@Exclusive/@Unique), lambdas, Guarded, parallel, what to do when a proof fails, and how to measure whether the contracts say enough. Use this whenever you write or change a verified core or the app around it, add or edit anything in korrekt-gradle/samples, set up the dev.korrekt Gradle plugin, get a "[korrekt]" compiler error, or review contracts, even if the user only says "add a sample" or "why doesn't this compile".
---

# Using korrekt

korrekt proves at compile time that a small Kotlin **core** keeps its contracts for every input. The compiler plugin translates the core to Lean, or to Viper if you choose it, and the build fails if something is not proved. Everything around the core stays ordinary Kotlin.

The complete reference is `korrekt-gradle/tooling/README.md`: the subset table, all ownership rules, lambdas, threads, what has to be trusted. Read the section you need, it is kept up to date. This skill has what the reference does not say: how to work, and what goes wrong.

All code below comes from `example/` in this skill. It is proved, so copy from there.

## Workflow

1. **Decide what belongs in the core.** Decisions and state with integers: money, limits, quotas, life cycles, small data structures. Clocks, IO, text, JSON and collections stay outside and hand in plain values (a time is a `Long` parameter). If the idea needs lists, `Double` or `suspend` in the core, say so before you start: these do not exist there.
2. **Write the code first, the usual way**, without looking at the prover. For a sample, keep this version: what the proof finds in it is the most interesting line of the README.
3. **Add contracts**, function by function, starting at the ones that others call.
4. **Prove in a fast loop**, without Gradle:
   ```sh
   L=.claude/skills/korrekt-develop/scripts/lab.py      # from the root of the repository
   python3 $L prove order-book                          # a sample, a folder or a .kt file
   python3 $L users korrekt-gradle/samples/order-book/app/src/main/kotlin --core order-book   # the app, after `prove`
   python3 $L prove order-book timeout=20               # stop early, while a claim is still wrong
   python3 $L prove order-book translator=viper         # the same with Viper
   ```
   The time limit is for the **whole core**, not for each function. `order-book` is correct and takes about 45 s, so with 20 it always says "not finished". That is no result: before you call something proved, run it without a limit.
5. **Measure the contracts** (see below). Do not skip this: "proved" only means that the code does what the contracts say.
6. **Finish with the real build**: `cd korrekt-gradle && mise run check`.

## Build setup

A sample is two modules, registered in `korrekt-gradle/settings.gradle.kts`:

```kotlin
// core/build.gradle.kts
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("dev.korrekt")                 // verifies the whole module
}
kotlin { explicitApi() }

// app/build.gradle.kts
plugins { id("org.jetbrains.kotlin.jvm"); id("dev.korrekt"); application }
korrekt { core = false }              // nothing to prove here, but the use by several threads is checked
dependencies { implementation(project(":samples:NAME:core")) }
```

- Copy both files from `samples/log-merge`. Outside of this repository, see "Use it in your build" in the tooling README.
- Kotlin 2.5.0 and Lean 4.37.1, exactly. `mise install` in `korrekt-gradle` gets both Java and Lean. A build on a machine without Lean fetches it itself into `~/.korrekt` (1 GB, once), unless it runs with `--offline`.
- The app needs the plugin too if it touches mutable objects of the core. Without it there are only warnings.
- To verify one package instead of a module: `korrekt { packages = listOf("shop.order") }`.
- Options: `-Pkorrekt.verify=false` (no proofs), `-Pkorrekt.reuse=false` (prove again), `-Pkorrekt.timeout=20` (stop the whole core after 20 s, and name what is not finished).

### Lean or Viper

Lean is the default. `-Pkorrekt.translator=viper`, or `korrekt.translator=viper` in `gradle.properties`, lets Viper do the proofs: the same contracts, the same errors at the same places. It fetches its tools itself (release 26.08, 190 MB in `~/.korrekt`), or takes them from `VIPER_HOME`. Nothing in the source says which one proves it, so you can change at any time, and `-Pkorrekt.translator=lean,viper` asks both.

| | Lean | Viper |
|---|---|---|
| A wrong claim | often a counterexample that was run | the claim that failed, no input |
| A true claim that is not proved | contracts, or a proof in `.lean` | contracts only, `.lean` files are ignored |
| Who checks a proof again | a small kernel | nobody, Silicon and Z3 have to be right |
| The subset | the table in the reference | the same, minus the second table there |

**What only Viper refuses** and is easy to run into, with what to write instead. The full list is in the reference, "What it refuses that Lean accepts":

- an `enum class` or a class with a `var` as a case of a sealed hierarchy: `data class Refused(val why: Reason) : Answer`
- a constructor parameter or an `open val` in a sealed class: the property in every case, or an extension with `when (this)`
- `init` in an object or enum class, `val x = 1` in an enum class: a check in the function, `val x get() = 1`
- a lambda as a value that reads `c.v`, with a local `var c` and an object that can change: `val v = c.v` in front of it
- `@Trusted g: (Int) -> Answer`: `(Int) -> Answer?`, because Java can return `null`
- a Java file in the module of the core: a module of its own (Java code in another module can use the core)
- Kotlin's own `contract { … }`, `@JvmField var`, `@JvmName` on a function that takes a value class, `@Suppress` of an error: leave them out

Write cores that way from the start, and the choice stays open. The ten samples are proved by both.

## Contracts

```kotlin
public data class Weight(val grams: Int) {
    init { require(grams in 1..MAX_WEIGHT) }      // stays in the compiled code, and every proof can rely on it
}

public fun check(free: Int, w: Weight): Answer {
    ensures { r: Answer -> r is Fits == (w.grams <= free) }
    ensures { r: Answer -> r !is Fits || r.left == free - w.grams }
    ...
```

- `requires` is for callers inside the core. A **public** function of a core cannot have one: it has to work for all arguments, so put ranges into types or return a refusal.
- `ensures { r: T -> … }` with the type written out. "If A then B" is `!A || B`. `old(x)` is the value at the start.
- `invariant { … }` goes first in a loop, `decreases { … }` is needed for `while` and recursion: a number, or the list that gets shorter.
- With an `ensures`, callers know **only** the contract. Without one, callers see through a function that is a single expression, and **nothing at all** about any other function, not even about `fun set5() { n = 5 }`. If a caller cannot prove something obvious, look here first.
- Contracts can call core functions. The prover computes simple ones that have no `ensures` (`isBefore`, `fits` in `samples/log-merge`), also with early returns.
- Numbers in contracts are unlimited. In the code, every overflow has to be impossible.
- No overflow, no division by zero, no failing `!!`, no reachable `throw`, `init` checks and termination are proved without any contract.

**Patterns that work** (all in `example/core`):

| You want to say | Write |
|---|---|
| for every x, nothing gets lost | one more parameter that nobody looks at: `any: Int` with `count(r.rest, any) == old(count(list, any)) - …` |
| a rule about several calls | a law: a function that nobody calls, `ensures { r: Boolean -> r }` |
| the list is sorted / adds up to n | a recursive function that only contracts call (`total`, `count`) |
| a sum that cannot overflow | stop at `Long.MAX_VALUE`: `if (rest > Long.MAX_VALUE - x) Long.MAX_VALUE else rest + x` |
| two null checks | `if (a == null || b == null) return …` at the start, not one long `&&` |

## Objects that change

Every mutable object has one owner. Nothing is inferred, every borrow is written down, at the parameter **and** at the call:

| | Parameter | Call | Meaning |
|---|---|---|---|
| `@Borrow` | `@Borrow list: Item?` | `total(@Borrow list)` | only look |
| `@Exclusive` | `@Exclusive to: Counter` | `move(@Exclusive a, @Exclusive b, 5)` | may change it, the owner gets it back |
| `@Unique` | `@Unique list: Item?` | `remove(items, id, id)` (no marker) | takes it over |

On a member function the annotation is about `this`, and the call shows nothing: `@Exclusive public fun put(…)`.

Taking a part out leaves a gap that has to be filled before the object is used as a whole or the function ends:

```kotlin
val rest = list.next
list.next = null                     // without this line, `list` is incomplete
...
val removed = remove(items, id, id)  // `items` is gone now
items = removed.rest                 // and has to come back
```

- Read what you need **before** you hand something over: `own.best = insert(own.best, Order(own.rankOf(p)))` is rejected, because `own` is incomplete while its list is away.
- Borrowed things cannot be stored or returned. Do the change where the object is, or take it over and give it back.
- `for` and `while` can look through a list, but to change something in the middle use recursion with `@Exclusive list.next`.
- Recursion in real code means a stack: a list with a million entries needs a loop. In contracts it costs nothing.

## Lambdas and threads

- Lambdas in place (`let`, `run`, `repeat`, own `inline` functions) can do everything. All others are values and cannot change anything.
- A function from outside of the core is `@Trusted` (nobody proves that it returns, and always the same), and `@Portable` if several threads call it: `@Trusted val allowed: @Portable (Int) -> Boolean`.
- In the app, a mutable object lives in a `Guarded` and nowhere else:
  ```kotlin
  private val shelf = Guarded(Shelf(capacity))
  fun put(id: Int, w: Weight) = shelf.change { it.put(id, w) }   // one thread
  fun weight() = shelf.look { it.weight }                        // several, nobody changes
  ```
- **Put what belongs together into one `change`.** `look` and then `change` are two steps, and others come in between. Nothing complains about that, and nothing complains about slow requests inside of the lock or a lock inside a lock.
- `parallel({ … }, { … })` in the core: two halves with nothing in common. It is worth it only for long work, measure where.

## When it does not compile

| Message | What it means |
|---|---|
| `outside the strict core: …` | Not in the subset, or an ownership rule. Comes within seconds, before any proof. The text says what to do |
| `cannot prove in f: …` with `counterexample (executed)` | Code or contract is wrong. Believe it, it was run |
| the same without a counterexample | Maybe true. See below. For functions as arguments or random lists there often is none, and with Viper never |
| `the proof was not finished after … s` | Unknown. First check that the limit is long enough for the whole core. Then split the function, or shorten the contract |
| `not safe with several threads: …` | In the app: the object could be used without its lock |

True but not proved, in this order: make the contract of a called function stronger; split the function (an `if` in the middle doubles the cases); write inequalities instead of `if`; add an invariant; state the missing step as a law and call it where it is needed (`oneFits` in `samples/log-merge`); only then write Lean by hand (`samples/ktor` has the one example).

With Viper there are two more things to know. A contract cannot use the value of a recursive function without `ensures` for a fixed argument (`r == down(2)`), so give the function an `ensures`. And `attempts.txt` in `build/korrekt/<target>` lists what failed in each of the two attempts. To find the input that breaks a claim, prove the same core once with Lean.

## Do the contracts say enough?

A proof is as good as its statement. **In most samples, the first contracts had gaps**, and code with a mistake in it was still "proved": a circuit breaker that never stops asking, trades at the wrong price, a log sorted backwards, a histogram that puts nearly everything into the last bucket. One mistake in `job-queue` was not even planted, an ordinary test found it.

Write 15 to 30 small wrong changes, in the format of the files in `changes/`, and let the tool try them:

```sh
python3 $L mutate order-book .claude/skills/korrekt-use/changes/order-book.txt -j 3      # with Viper: translator=viper behind the file
```

Change comparisons (`<` to `<=`), signs, constants, swap arguments, remove a line, return early, and always try the lazy versions: do nothing, always refuse, always return null. For each `ACCEPTED`, either add a contract or write down why it does not matter.

Typical gaps:
- **"If it worked, then …"** allows a function that never works. Say when it works: `r is Fits == (…)`.
- **The empty case.** If `null` means "not found", say so, and say what happened to what was handed over.
- **A definition that code and contract share.** If the contract calls the same `isBefore` as the code, a mistake in it is in the claim as well. Say it once in other words.
- **Conditions that nothing satisfies.** For `requires { x > 3 && x < 3 }`, everything is proved, without a warning. Check with a test or a real caller that each `requires` and `init` can be true. As a canary, add `ensures { false }` for a moment: it has to fail. `python3 $L prove NAME translator=viper set=viper.smoke=true` does that for all functions at once: each one has to be reported with `smoke`, and one that is missing has conditions that nothing satisfies.

## Writing a sample

Two modules, tests in `app`, a `mise run run:…` task, a row in `korrekt-gradle/README.md` (module table, cost table, what it found). The README of a sample has these sections, see `samples/order-book`: what it is and how to run it, modules, **what is proved and what is not**, how the feature of this sample works, what happened while writing it, pros, cons and limits.

The samples exist to judge whether the approach is useful. So be exact, also where it hurts:
- Only write what you checked. Measure times one at a time on an idle machine (`--rerun -Pkorrekt.reuse=false`), and compare speed with the best alternative and not with the slowest.
- If the proof found no mistake, say so. If a wrong change got through, say which.
- Test the app with wrong uses too (`lab.py users`), and name what is accepted although it is wrong.

## Don'ts

- Don't weaken a contract or add a `requires` only to make the proof pass. If you have to, tell the user what is no longer proved.
- Don't add fields that only the proof needs. A function that only contracts call does the same without state.
- Don't use `@Trusted`, `-Pkorrekt.verify=false` or a hand-written `.lean` file to get around an open proof without saying so.
- Don't raise the time limit for a slow proof. Slow usually means wrong, or a function that does too much.
