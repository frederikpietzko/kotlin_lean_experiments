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
    totalBoundary = true                 // public functions must not have `requires`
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

## The Kotlin subset

Each line was tried out. Everything in the right column gives a compile error with an explanation.

| | Works | Does not work |
|---|---|---|
| Types | `Int`, `Long`, `Boolean`, nullable types, `String` as an opaque value | `Double`, `BigDecimal`, `Char`, `Short`, `Byte`, `UInt`, dates, **lists, arrays**, `Pair` |
| Classes | data and value classes with `val`, enums, sealed hierarchies, recursive types, `init { require(…) }`, computed properties, member functions | `var` properties, open classes, interfaces with methods, generics, companion objects, objects with functions, enum constructors, sealed inside sealed |
| Expressions | arithmetic, comparison, `if`, `when`, smart casts, `?:`, `?.`, `!!`, `copy`, `in a..b`, `until`, default and named arguments | bit operations, destructuring, `as`, `coerceIn`, `abs`, string length and templates, `<` on enums |
| Statements | local `var`, `for` over a range, `while`, `break`, early `return` | `do while`, `try`, lambdas, `suspend` |
| Functions | public, internal, private, extension, recursive | generic functions, overloads, mutual recursion, calls to anything outside the core, including the standard library |
| Contracts | everything above, calls to other core functions | "for all x in …" (use a loop or a law) |
| Files | `const val` | other top-level properties |

`expect`/`actual` in the core has not been tried.

## What you have to trust

**Checked independently:** the statements are fixed before any hand-written Lean runs. At the end, Lean's `comparator` replays all proofs in a fresh kernel, compares the statements, and allows only Lean's three standard axioms. Five test cases try to cheat (`sorry`, own axioms, changed statements, a forged proof term), and all are rejected.

**Has to be right:**
- **The translation from Kotlin to Lean** (about 1,600 lines of Kotlin and 400 lines of Lean). If it misreads Kotlin, a proof is about different code. A test compares it with the JVM on 61,852 calls. The only differences are the 1,021 calls where the JVM wraps around, which the model reports as an overflow on purpose.
- Lean's kernel, the Kotlin compiler after the plugin, and the machine.
- **Your contracts.** The tool proves what you wrote, not what you meant.

**Proof files are programs.** A `.lean` file runs on the build machine with your permissions, without a sandbox, and could for example forge the stored results. Review `.lean` files from others like build scripts, before you build. In CI, use a clean checkout and `-Pkorrekt.reuse=false`.

**Unverified callers** are kept in check by three rules: public functions must work for all arguments (`totalBoundary`), `init` checks stay in the compiled code, and Kotlin's null checks stay as well. This does not stop code that creates objects without calling the constructor, as some reflection-based libraries (Gson) can do.

## Behaviour in a build

- Incremental compilation is off for a verified module, because a proof needs all functions. Keep the core small.
- Configuration cache, build cache and parallel builds work. Contracts and `.lean` files are inputs of the compilation.
- In a multiplatform module every target is verified. The targets share the result if the code is the same.
- Test source sets are not verified.
- Limits per proof step are counted in work, not in time, so the result does not depend on how busy the machine is. Exception: a file is stopped after five minutes.

## Tests

`./gradlew -p tooling check` (1.6 minutes) runs 28 tests of the compiler plugin (correct code, wrong code, cheating proofs, names that are special in Lean, code outside of the subset, bytecode, comparison with the JVM) and 8 of the Gradle plugin, which are separate builds with the published artifacts.
