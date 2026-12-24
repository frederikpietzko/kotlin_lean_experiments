# korrekt tooling

Three artifacts, all with version 0.1.0:

| Artifact | Task |
|---|---|
| `korrekt-gradle-plugin` (id `dev.korrekt`) | Sets everything up. The only one you mention in a build |
| `korrekt-api` | The contract functions, for JVM, iOS, macOS, Linux and Windows. Added to your dependencies by the plugin |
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
```

Every compilation of the module now includes the proofs. `./gradlew korrektVerify` also shows how each function was proved.

| Option | Effect |
|---|---|
| `-Pkorrekt.verify=false` | Compiles without proofs and prints a warning |
| `-Pkorrekt.reuse=false` | Proves again instead of trusting earlier results in `.gradle/korrekt` |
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

- `decreases { … }` is needed for `while` loops and recursion. It names something that gets smaller.
- Without any contract, these are still proved: no overflow, no division by zero, no failing `!!`, no `throw` that can be reached, every `init` check holds, everything terminates.
- A function that is a single expression and has no `ensures` is its own contract: callers know its value. With an `ensures`, callers know **only** the contract.
- A **law** is a function that nobody calls and that returns true: `ensures { r: Boolean -> r }`. Use it for rules about several calls, such as "backspace undoes a digit".
- "If … then" is written as `r !is Booked || …`.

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

## The Kotlin subset

Each line was tried out. Everything in the right column gives a compile error with an explanation.

| | Works | Does not work |
|---|---|---|
| Types | `Int`, `Long`, `Boolean`, nullable types, `String` as an opaque value | `Double`, `BigDecimal`, `Char`, `Short`, `Byte`, `UInt`, dates, **lists, arrays**, `Pair` |
| Classes | data and value classes, final classes with `var`, enums, sealed hierarchies, recursive types, `init { require(…) }`, computed properties, member functions | `var` in sealed hierarchies, open classes, interfaces with methods, generics, companion objects, objects with functions, enum constructors, sealed inside sealed, own getters and setters for stored properties, `lateinit` |
| Expressions | arithmetic, comparison, `if`, `when`, smart casts, `?:`, `?.`, `!!`, `copy`, `in a..b`, `until`, default and named arguments | `===`, `==` between mutable objects without `data`, bit operations, destructuring, `as`, `coerceIn`, `abs`, string length and templates, `<` on enums |
| Statements | local `var`, `for` over a range, `while`, `break`, early `return` | `do while`, `try`, lambdas, `suspend` |
| Functions | public, internal, private, extension, recursive | generic functions, overloads, mutual recursion, calls to anything outside the core, including the standard library |
| Contracts | everything above, calls to other core functions | "for all x in …" (use a loop or a law) |
| Files | `const val` | other top-level properties |

`expect`/`actual` in the core has not been tried.

## What you have to trust

**Checked independently:** the statements are fixed before any hand-written Lean runs. At the end, Lean's `comparator` replays all proofs in a fresh kernel, compares the statements, and allows only Lean's three standard axioms. Five test cases try to cheat (`sorry`, own axioms, changed statements, a forged proof term), and all are rejected.

**Has to be right:**
- **The translation from Kotlin to Lean** (about 1,600 lines of Kotlin and 550 lines of Lean). If it misreads Kotlin, a proof is about different code. A test compares it with the JVM on 61,852 calls. The only differences are the 1,021 calls where the JVM wraps around, which the model reports as an overflow on purpose.
- **The ownership check** (another 700 lines of Kotlin). In Lean, objects are values without an identity. If the check allowed a second reference to something that changes, a false statement could be proved. More on that below.
- Lean's kernel, the Kotlin compiler after the plugin, and the machine.
- **Your contracts.** The tool proves what you wrote, not what you meant.

**How the ownership check was tested.** This is the youngest and most delicate part, and nobody has proved it.

- **Rust as a referee.** The same programs were written in Kotlin and in Rust, and both had to come to the same verdict: all 111,872 programs that can be built from up to four statements of a fixed set (some with a loop or an `if`), and 100,000 longer random ones. The only differences are the first two named above; the third was left out by translating such calls as `a.add(…)`. These programs contain no nullable parts, lists or recursion.
- **JVM against Lean.** About 23,800 random programs that the check accepts, also with lists, nullable parts, recursion, and changes in the middle of an expression, ran on the JVM and in Lean: 3.4 million calls, no difference. 200 of these programs are part of the tests.
- **False claims.** Twelve contracts ignore a change that happens through a borrowed name, in loops, calls and methods. None of them is proved.
- **Broken on purpose.** 84 conditions of the ownership and class checks were switched off or changed, one at a time. The tests notice 81 of them. The other three are safeguards for cases that should never happen.
- **Mistakes were found on the way.** The serious one was in an earlier version, which still inferred borrows: a function could change an object and get a second look at it through a local `var`, so a false statement could have been proved. In the current version, the comparisons found a crash and two cases where a borrow of a whole object did not end when a part of it changed. Those two could not lead to a wrong proof. Everything is fixed and has tests. That there is another mistake cannot be ruled out.

**One thread at a time.** The proofs assume that nobody else changes an object during a call. Code that shares a mutable object between threads needs a lock around the core.

**Stack and memory are not modelled.** A recursion that is too deep still ends with a `StackOverflowError`, although it is proved to end.

**Proof files are programs.** A `.lean` file runs on the build machine with your permissions, without a sandbox, and could for example forge the stored results. Review `.lean` files from others like build scripts, before you build. In CI, use a clean checkout and `-Pkorrekt.reuse=false`.

**Unverified callers** are kept in check by four rules: public functions must work for all arguments (`totalBoundary`), they cannot take over mutable objects or hand out inner ones, `init` checks stay in the compiled code, and Kotlin's null checks stay as well. If only a package is verified, the first two rules also apply to everything `internal` that the rest of the module uses. This does not stop code that creates objects without calling the constructor, as some reflection-based libraries (Gson) can do.

## Behaviour in a build

- Incremental compilation is off for a verified module, because a proof needs all functions. Keep the core small.
- Configuration cache, build cache and parallel builds work. Contracts and `.lean` files are inputs of the compilation.
- In a multiplatform module every target is verified. The targets share the result if the code is the same.
- Test source sets are not verified.
- Limits per proof step are counted in work, not in time, so the result does not depend on how busy the machine is. Exception: a file is stopped after five minutes.

## Tests

`./gradlew -p tooling check` (1.8 minutes) runs 44 tests of the compiler plugin (correct code, wrong code, cheating proofs, 189 lines that break the ownership, class or boundary rules, names that are special in Lean, code outside of the subset, bytecode, comparison with the JVM) and 8 of the Gradle plugin, which are separate builds with the published artifacts.
