# korrekt tooling

Three artifacts, all with version 0.1.0:

| Artifact | Task |
|---|---|
| `korrekt-gradle-plugin` (id `dev.korrekt`) | Sets everything up. The only one you mention in a build |
| `korrekt-api` | The contract functions, `Guarded` and `parallel`, for JVM, iOS, macOS, Linux and Windows. Added to your dependencies by the plugin |
| `korrekt-compiler-plugin` | Translates the core to Lean, runs the proofs, reports errors, removes the contracts from the compiled code |

## Use it in your build

You need Kotlin **2.5.0** exactly, Lean **4.37.1** exactly (`mise use lean@4.37.1`, or `elan toolchain install leanprover/lean4:v4.37.1`), and the local repository from `./gradlew -p tooling publish`.

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories { maven("/path/to/tooling/build/repo"); gradlePluginPortal(); mavenCentral() }
}
dependencyResolutionManagement {
    repositories { maven("/path/to/tooling/build/repo"); mavenCentral() }
}

// core/build.gradle.kts
plugins {
    kotlin("jvm") version "2.5.0"        // or kotlin("multiplatform")
    id("dev.korrekt") version "0.1.0"
}

korrekt {                                // everything in here is optional
    packages = listOf("shop.order")      // default: the whole module
    totalBoundary = true                 // public functions must not have `requires` or keep mutable objects
}

// app/build.gradle.kts, if the app uses objects of the core that change
plugins { kotlin("jvm"); id("dev.korrekt") }

korrekt { core = false }                 // nothing to prove, no Lean, but one thread at a time (see below)
```

Every compilation of the module now includes the proofs. `./gradlew korrektVerify` also shows how each function was proved.

| Option | Effect |
|---|---|
| `-Pkorrekt.verify=false` | Compiles without proofs and prints a warning |
| `-Pkorrekt.reuse=false` | Proves again instead of trusting earlier results in `.gradle/korrekt` |
| `-Pkorrekt.timeout=30` | Stops the automatic proofs after 30 seconds instead of five minutes, and says which functions are not finished, with a counterexample if there is one. Useful while you work: a wrong claim often takes much longer than a right one |
| `-Pkorrekt.leanHome=…` or `LEAN_HOME` | Where Lean is. Otherwise mise, elan and `PATH` are searched |

## Contracts

Contracts come first in a function or loop. They are calculated with unlimited integers, so a contract itself never overflows.

```kotlin
import korrekt.*

internal fun feeFor(amount: Long): Long {
    requires { amount in 1..DAILY_LIMIT }             // callers must guarantee this
    ensures { r: Long -> r in 1..amount }             // the function guarantees this
    return (amount * 15 + 9_999) / 10_000
}

data class Policy(val capacity: Long) {
    init { require(capacity in 1..1_000_000) }        // stays in the compiled code, and proofs rely on it
}

data class Cart(val items: Items, val total: Long) {
    init { require(sum(items) == total) }             // may call functions that get properties as arguments
}

for (i in 0 until n) {
    invariant { sum == base * i }                     // holds before every iteration
    sum += base
}
```

- `decreases { … }` is needed for `while` loops and recursion. It names something that gets smaller: a number, or a value that contains itself, such as a list. It cannot call functions. Keep the number in a variable, and say in an invariant what it stands for ([example](../samples/log-merge/core/src/main/kotlin/logs/core/Sort.kt)).
- Without any contract, these are still proved: no overflow, no division by zero, no failing `!!`, no `throw` that can be reached, every `init` check holds, everything terminates.
- A function that is a single expression and has no `ensures` is its own contract: callers know its value. With an `ensures`, callers know **only** the contract.
- A **law** is a function that nobody calls and that returns true: `ensures { r: Boolean -> r }`. Use it for rules about several calls, such as "backspace undoes a digit".
- "If … then" is written as `r !is Booked || …`.
- **"For all x"** does not exist, but a function can have one more parameter that it never looks at. Its contract then holds for every value: `ensures { r: Entry? -> count(r, any) == old(count(list, any)) }` with `any: Line` says that no line gets lost. The [log merge](../samples/log-merge/README.md#for-every-possible-line) shows it.
- `if (x == null || y == null) return …` at the start helps the prover more than one long condition with `&&`, because it knows both values from there on.

### When a proof fails

1. **There is a counterexample.** The code or the contract is wrong. The input is shown in the message.
2. **There is none.** The claim may still be true. In this order: make the contract of a called function stronger, split the function, write the claim with inequalities instead of `if`, add an invariant.
3. **Write the proof yourself**, in `Foo.lean` next to `Foo.kt`, as `theorem my.pkg.myFunction.proof : my.pkg.myFunction.Obligation`. The generated Lean code to look at is in `build/korrekt/<target>/Gen.lean`. [This is the example](../samples/ktor/core/src/main/kotlin/gate/core/TokenBucket.lean).

## Objects that change

Classes with `var` properties can be part of the core. A proof about such an object is only worth something if nobody else can change it in the meantime, so the plugin checks who owns it. **Every mutable object has exactly one owner. Everybody else can only borrow it for a while.**

The source says what happens, and nothing is inferred:

| | On a parameter | At the call | On a local variable |
|---|---|---|---|
| `@Borrow`: only look | `@Borrow a: Account` | `print(@Borrow a)` | `@Borrow val a = c.main` (or `var`) |
| `@Exclusive`: may change it, the owner gets it back | `@Exclusive a: Account` | `close(@Exclusive a)` | `@Exclusive val a = c.main` |
| Take over: may change, keep or return it, the old owner cannot use it any more | `@Unique a: Account` | `archive(a)` | `val a = c.main` |

Every parameter with a mutable type needs one of the three annotations. Immutable types, constructor parameters (always taken over) and contracts (only look) need none.

**Methods:** the annotation on the function describes `this`. The object in front of the dot is not marked at the call, so this is the only borrow that a call does not show:

```kotlin
internal class Account(val id: Int, var balance: Long = 0) {
    init { require(this.balance in 0..MAX) }

    @Borrow fun covers(amount: Long): Boolean = amount <= balance               // looks at `this`

    @Exclusive fun moveTo(@Exclusive other: Account, amount: Long): Boolean {   // changes `this` and `other`
        requires { amount > 0 && balance + other.balance <= MAX }
        ensures { balance + other.balance == old(balance) + old(other.balance) }
        if (!covers(amount)) return false
        balance -= amount
        other.balance += amount
        return true
    }
}

internal class Customer(var main: Account, var savings: Account?)

internal fun save(@Exclusive c: Customer, amount: Long): Boolean {
    requires { amount > 0 && c.main.balance + (if (c.savings == null) 0L else c.savings!!.balance) <= MAX }
    @Exclusive val savings = c.savings
    if (savings == null) return false
    return c.main.moveTo(@Exclusive savings, amount)
}
```

### The rules

1. **A borrow lasts until its last use.** Until then, nobody may change an object that is borrowed with `@Borrow`, and nobody may use one that is borrowed with `@Exclusive`. If it happens anyway, the borrow ends, and using it afterwards is an error.
2. **A call cannot get the same object twice** if it may change it: `a.moveTo(@Exclusive a, 5)` does not compile. This is what makes the contract of `moveTo` true.
3. **Different parts are independent.** While `c.savings` is borrowed, `c.main` can change.
4. **A borrowed object cannot be stored, returned or handed over.** A function cannot return "the third node, for changing"; it has to make the change itself. In exchange there are no lifetimes to write.
5. **Taking a part out leaves a gap.** It has to be filled before the whole object can be used again or goes back to its owner: `val rest = job.next; job.next = null`.

For proofs, this also matters:

- What a function never touches does not have to be mentioned in its contract: callers know that it stays the same.
- `init` checks hold whenever another function gets the object. Inside a function they may be broken for a moment.
- With `totalBoundary`, code outside of the core can neither hand over mutable objects nor get at the inner ones, because nobody checks what else it does with them.

### Where it is stricter than necessary

- A borrowed argument has to be one particular object. For `look(@Borrow (if (x) a else b))`, decide first: `@Borrow val c = if (x) a else b`.
- `a.b?.c?.change()` does not compile, `a.b?.change()` does. Go step by step: `@Exclusive val b = a.b`, then `if (b != null) b.c?.change()`.
- Only a `val` can be `@Exclusive`. A loop can walk through a list and look, but not change something in the middle.
- Kotlin reads `@Borrow (x)` as an annotation with arguments. So there can be no parenthesis after a marker.

### Compared to Rust and OxCaml

The rules are those of **Rust**, without lifetimes. There are three differences:
- A part can be taken out of an `@Exclusive` object if something else is put back before the function ends. Rust needs `mem::replace` for that.
- In `a.b.n = f(…)`, Kotlin finds `a.b` first and then calls `f`. So `f` cannot replace `a.b` here, while Rust evaluates `f` first.
- `add(@Exclusive a, a.n)` compiles, because `a.n` is read before `add` starts. Rust allows this only for the object in front of the dot: `a.add(a.n)`.

In **[OxCaml](https://oxcaml.org/documentation/uniqueness/borrow/)**, borrowing is written at the call as well (`borrow_ x`). What a function may do with a parameter is said by modes there: `local` forbids storing it. Here, nothing that is borrowed can be stored, so there is no `@Local`.

[This sample](../samples/job-queue/README.md) shows a mutable core.

## Lambdas

There are two kinds, and they are verified in different ways. All examples in this section and the next one are [compiled and proved as a test](korrekt-compiler-plugin/src/test/data/readme).

**Lambdas that run in place** can do whatever the code around them can do, also change objects and variables. That is `let`, `run`, `with`, `also`, `apply`, `takeIf`, `takeUnless`, `repeat`, and your own `inline` functions:

```kotlin
internal inline fun <T> booking(@Exclusive a: Account, fee: Long, action: (Account) -> T): T? {
    if (a.balance < fee || fee < 0) return null
    a.balance -= fee
    return action(a)
}
fun withdraw(@Exclusive a: Account, cents: Long): Boolean {
    ensures { r: Boolean -> a.balance == old(a.balance) - (if (r) cents + 5 else 0) }
    if (cents < 0 || a.balance - 5 < cents) return false
    return booking(@Exclusive a, fee = 5) { it.balance -= cents; true } ?: false
}
```

An `inline` function is verified where it is used, because only there it is known what the lambda does. So it has no contract, and it has to be `internal` or `private`. The lambda of a loop can start with an `invariant`: `repeat(years) { i -> invariant { total == 100 + 3 * i }; total += 3 }`.

**All other lambdas are values.** They can be passed, stored and returned, and contracts can talk about what they do:

```kotlin
data class Discount(val percent: Int, @Trusted val applies: (Long) -> Boolean) { init { require(percent in 0..100) } }

fun price(d: Discount, cents: Long): Long {
    ensures { r: Long -> cents !in 0..1_000_000 || r in 0..cents && (d.applies(cents) || r == cents) }
    return if (cents in 0..1_000_000 && d.applies(cents)) cents - cents * d.percent / 100 else cents
}
fun atLeast(limit: Long): (Long) -> Boolean {
    ensures { f: (Long) -> Boolean -> f(limit) }
    return { it >= limit }
}
```

- Nobody knows when a value is called, so it **cannot change anything**: neither an object nor a variable from around it. Of a mutable object it can only use the `val`s, because they never change.
- It has to work for all arguments, because its callers only see its type. Put conditions into the type, such as `(Percent) -> Percent`. A `requires` in it can only talk about what it captures. It may have an `ensures`.
- It gets up to three arguments. Arguments and results are immutable.

**`@Trusted`** is needed where unverified code hands a function to the core. The proofs rely on two things that nobody checks there: the function returns, and it returns the same result for the same argument. If it throws, the exception leaves the core as a `BrokenPromise`.

## Several threads

The proofs assume that nobody else changes an object in the meantime. Three things make sure of that.

**1. `Guarded` in the app.** The core knows nothing about threads. A `Guarded` holds an object of the core, and hands it out to one thread at a time:

```kotlin
class Till {
    private val account = Guarded(Account(1))

    fun deposit(cents: Long): Boolean = account.change { it.deposit(cents) }          // one thread at a time
    fun covers(cents: Long): Boolean = account.look { it.covers(cents) }              // several can look at once
}
```

The build checks the code around the core, in the same module (unless `totalBoundary` is off) and in every module with `korrekt { core = false }`:

- A mutable object of the core is either local or in a `Guarded`. It cannot be in a property, a collection, or a lambda that may run later.
- Only a new object can go into a `Guarded`, so that nobody else has it.
- What `change` and `look` hand out cannot leave them. In `look`, only functions with `@Borrow` can be called.
- A function that gets or returns such an object has to say so in its type. `account.change(::println)` is rejected, because `println` takes an `Any`, and then nobody can see what happens to the account.
- A module without the plugin gets a compiler warning when it uses such an object.

Using the same `Guarded` again inside of `change` or `look` fails at once instead of waiting for ever. After an `Error` inside of `change`, for example a `BrokenPromise`, the object may be half changed, and the `Guarded` refuses to hand it out again. Ordinary exceptions of your own code do no harm: every call into the core was finished before.

**2. `@Portable` functions.** `val onTick: @Portable (Int) -> Int` says that any thread can call the function. Then the compiler checks each lambda that ends up there: it can only use what never changes, or what several threads can use, such as another `@Portable` function, a `Guarded`, or `java.util.concurrent`. A `Guarded` only takes objects whose functions are `@Portable`. If a class of yours is safe although the compiler cannot see why, mark the class with `@Portable`. That is a promise.

**3. `parallel` in the core.** Two halves run at the same time and have to be separate:

```kotlin
internal fun depositBoth(@Exclusive a: Account, @Exclusive b: Account, cents: Long) {
    requires { cents in 0..1000 && a.balance <= 1000 && b.balance <= 1000 }
    parallel({ a.deposit(cents) }, { b.deposit(cents) })
}
```

If one half changes something that the other one uses, that is a compile error. So the order makes no difference, and the proof treats them like code that runs one after the other. `parallel(first, second) { a, b -> … }` combines two results.

**What this does not cover:**

- **Java code, libraries, tests, and Kotlin modules without the plugin** are not checked. If a library runs your lambda in another thread and its type does not say so, nobody notices for `@Portable`. Objects of the core are safe anyway, because no lambda that may run later can use them.
- **Initial values of top-level `val`s** are not checked for `@Portable`. They are computed when their file is first used, which may be in any thread.
- **Two `Guarded`s can still block each other** if one thread locks A and then B, and another one B and then A.
- **Between two calls, everything can change.** `if (till.covers(5)) till.deposit(5)` are two calls, and the proof is about each one alone. Put what belongs together into one `change`.
- `List`, `Set` and `Map` count as immutable, although somebody could still have the same collection as a `MutableList`.
- No coroutines: `change` cannot be suspended, and `suspend` does not exist in the core.

In terms of **[OxCaml](https://oxcaml.org/documentation/parallelism/intro/)**, `@Portable` is the mode of the same name. What a portable function captures is `contended`, so only its immutable parts can be used. There is no marker for `contended` here. `Guarded` does the job of a capsule with a lock, without the keys and passwords in the types.

## The Kotlin subset

Each line was tried out. Everything in the right column gives a compile error with an explanation.

| | Works | Does not work |
|---|---|---|
| Types | `Int`, `Long`, `Boolean`, nullable types, `String` as an opaque value | `Double`, `BigDecimal`, `Char`, `Short`, `Byte`, `UInt`, dates, **lists, arrays**, `Pair` |
| Classes | data and value classes, final classes with `var`, enums, sealed hierarchies, recursive types, `init { require(…) }`, computed properties, member functions | `var` in sealed hierarchies, open classes, interfaces with methods, generics, companion objects, objects with functions, enum constructors, sealed inside sealed, own getters and setters for stored properties, `lateinit` |
| Expressions | arithmetic, comparison, `if`, `when`, smart casts, `?:`, `?.`, `!!`, `copy`, `in a..b`, `until`, default and named arguments | `===`, `==` between functions or between mutable objects without `data`, bit operations, destructuring, `as`, `coerceIn`, `abs`, string length and templates, `<` on enums |
| Statements | local `var`, `for` over a range, `while`, `break`, early `return` | `do while`, `try`, `suspend`, `break` out of an outer loop |
| Lambdas | [in place and as values](#lambdas), `::f`, `parallel` | `map`, `filter` and everything else on collections, function values that get or return mutable objects, `return@label` out of a loop or in the middle of an expression |
| Functions | public, internal, private, extension, recursive, generic if `inline` | other generic functions, overloads, mutual recursion, calls of a function that a class inherits from its sealed class, calls to anything outside the core, including the rest of the standard library |
| Contracts | everything above, calls to other core functions | "for all x in …" (use a loop or a law) |
| Files | `const val` | other top-level properties |

`expect`/`actual` in the core has not been tried.

## What you have to trust

**Checked independently:** the statements are fixed before any hand-written Lean runs. At the end, Lean's `comparator` replays all proofs in a fresh kernel, compares the statements, and allows only Lean's three standard axioms. Five test cases try to cheat (`sorry`, own axioms, changed statements, a forged proof term), and all are rejected.

**Has to be right:**
- **The translation from Kotlin to Lean** (about 2,400 lines of Kotlin and 800 lines of Lean). If it misreads Kotlin, a proof is about different code. Tests compare it with the JVM on about 154,000 calls. The only differences are the 1,021 calls where the JVM wraps around, which the model reports as an overflow on purpose.
- **The ownership check** (another 700 lines of Kotlin). In Lean, objects are values without an identity. If the check allowed a second reference to something that changes, a false statement could be proved. More on that below.
- **The checks for several threads** (570 lines of Kotlin), and `Guarded` and `parallel` themselves (240 lines). If they let something through, two threads could use an object at the same time, and the proofs would say nothing about the result.
- Lean's kernel, the Kotlin compiler after the plugin, and the machine.
- **Your contracts.** The tool proves what you wrote, not what you meant.

**How the ownership check was tested.** This is the youngest and most delicate part, and nobody has proved it.

- **Rust as a referee.** The same programs were written in Kotlin and in Rust, and both had to come to the same verdict: all 111,872 programs that can be built from up to four statements of a fixed set (some with a loop or an `if`), and 100,000 longer random ones. The only differences are the first two named above; the third was left out by translating such calls as `a.add(…)`. These programs contain no nullable parts, lists or recursion.
- **JVM against Lean.** About 23,800 random programs that the check accepts, also with lists, nullable parts, recursion, and changes in the middle of an expression, ran on the JVM and in Lean: 3.4 million calls, no difference. 200 of these programs are part of the tests.
- **False claims.** Twelve contracts ignore a change that happens through a borrowed name, in loops, calls and methods. None of them is proved.
- **Broken on purpose.** 84 conditions of the ownership and class checks were switched off or changed, one at a time. The tests notice 81 of them. The other three are safeguards for cases that should never happen.
- **Mistakes were found on the way.** The serious one was in an earlier version, which still inferred borrows: a function could change an object and get a second look at it through a local `var`, so a false statement could have been proved. In the current version, the comparisons found a crash and two cases where a borrow of a whole object did not end when a part of it changed. Those two could not lead to a wrong proof. Everything is fixed and has tests. That there is another mistake cannot be ruled out.

**How lambdas and threads were tested.** This part is even younger, and it had more mistakes.

- **JVM against Lean.** About 17,300 random programs with lambdas in place, returns out of them, function values and `parallel`, 2.5 million calls, no difference at the end. For `parallel`, the two sides ran the halves in opposite order, so a conflict between the halves would have shown up. The 300 or so programs that are part of the tests also give the same results as native programs.
- **Attacks by hand.** Almost 400 lines that try to share an object without a lock, to change it inside of `look`, or to let two halves of `parallel` get into each other's way. All of them are part of the tests, and are rejected.
- **`Guarded` and `parallel` at run time.** 19 tests on the JVM and native. Nine mistakes were put into them on purpose, and the tests notice all of them.
- **Broken on purpose.** About 160 rules of these checks and of the code for lambdas were removed or changed, one at a time. In the first runs, about 30 of them went unnoticed. Now each of them has a test, or turned out to be unnecessary and is gone.
- **Mistakes that were found, all fixed and with tests:**
  - *False statements could be proved.* Two of these mistakes were older than the lambdas: `break@outer` was treated like `break`, and the left side of `&&` and `||` ran twice in Lean if it changed something. One was new: `if (c) { n = 5 } else return@let 1` lost the `n = 5`. The first random programs did not find it, because they had only simple returns.
  - *The worst one was in the very first version*, and survived all tests named above. It only came to light when the samples needed better null checks, and these were compared with the JVM on random programs of their own. If the block after `if (x == null)` or `if (x !is A)` had several statements and ended with a `return`, Lean could take the last ones for the code *after* the `if`. The two cases were swapped, and a false statement about them could be proved. The cause was one missing space in the generated code. None of the samples was affected: with the corrected translation, all of them were proved again from scratch.
  - *Data races got through.* The first version of the check for `@Portable` and `Guarded` passed all its tests, and still had more than a dozen gaps, for example `look(Counter::inc)`, a `var` in a superclass, or a `(Any) -> Unit` in the place of an `(Account) -> Unit`. Removing rules one by one cannot find a rule that is missing. The attacks by hand did.
  - *`parallel` in a thread pool* could run unrelated tasks while it waited, and these failed because they seemed to use a `Guarded` twice.

After that many finds in one day, more are to be expected, above all in the checks for unverified code, because those have to know all of Kotlin and not only the subset.

**Stack and memory are not modelled.** A recursion that is too deep still ends with a `StackOverflowError`, although it is proved to end.

**Proof files are programs.** A `.lean` file runs on the build machine with your permissions, without a sandbox, and could for example forge the stored results. Review `.lean` files from others like build scripts, before you build. In CI, use a clean checkout and `-Pkorrekt.reuse=false`.

**Unverified callers** are kept in check by four rules: public functions must work for all arguments (`totalBoundary`), they cannot take over mutable objects or hand out inner ones, `init` checks stay in the compiled code, and Kotlin's null checks stay as well. If only a package is verified, the first two rules also apply to everything `internal` that the rest of the module uses. This does not stop code that creates objects without calling the constructor, as some reflection-based libraries (Gson) can do.

## Behaviour in a build

- Incremental compilation is off for a verified module, because a proof needs all functions. Keep the core small.
- Configuration cache, build cache and parallel builds work. Contracts and `.lean` files are inputs of the compilation.
- In a multiplatform module every target is verified. The targets share the result if the code is the same.
- Test source sets are not verified.
- Limits per proof step are counted in work, not in time, so the result does not depend on how busy the machine is. Exception: the automatic proofs of a module are stopped after five minutes (`-Pkorrekt.timeout`). The message then names every function whose proof was not finished.

## Tests

`./gradlew -p tooling check` (about 3 minutes) runs

- 91 tests of the compiler plugin: correct code, wrong code, cheating proofs, 681 lines that break a rule, names that are special in Lean, code outside of the subset, bytecode, comparison with the JVM, and modules that use a core from another module,
- 10 tests of `Guarded` and `parallel` on the JVM, and 9 on native targets,
- 10 tests of the Gradle plugin, which are separate builds with the published artifacts.
