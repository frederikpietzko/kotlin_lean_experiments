# Kotlin contracts can be proved in Lean, if the core stays small

Yes, this is feasible, and a working prototype now exists. A Kotlin 2.5.0 compiler plugin translates one marked package into Lean 4, lets Lean prove the contracts, reports what is unproved as compiler errors at the Kotlin line, and strips the contracts from the bytecode once everything is proved. On a 15-function sample core (money transfer, login decision, bounded arithmetic, sorted insertion) Lean proved 11 functions without help. The other 4 needed 46 lines of Lean, comments included, in files next to the Kotlin sources. The build takes 9.5 seconds instead of 2.2.

Two results matter more than that success. **The proofs are not the weak point, the translator is**: the first version "proved" two false contracts because a Kotlin parameter named `none` or `result` captured a Lean name. Lean's kernel cannot notice that the wrong theorem was stated. And **your restriction to a core in strict Kotlin is what makes the approach work**. It removes the heap, exceptions and open classes, so ordinary Kotlin code becomes ordinary Lean code.

The main open risk is Lean's verification tooling, which is new and marked experimental. The main open gap is data: generics, collections and strings are not covered yet.

*Reading of the task.* "Translating lean into kotlin via a compiler plugin" is read here as Kotlin → Lean, because the plugin, the attached proofs and the features that are "hard to translate" all point that way. The literal direction, Lean → Kotlin, is assessed in its own section below.

"First-hand" results come from runs on one Apple Silicon machine on 23 December 2026 with Kotlin 2.5.0 and Lean 4.37.1. The plugin was run through the Kotlin compiler's command line, not yet through `./kotlin build`. Commands, outputs and all sources are in `research_notes/Lean proofs for a strict Kotlin core/`. The two earlier reports are "the plugin report" and "the strict-subset report".

## Statements stay in Kotlin, only proofs are written in Lean

```kotlin
fun feeCents(amount: Long, basisPoints: Int): Long {
    requires { 0 <= amount && amount <= 100_000_000_000 && 0 <= basisPoints && basisPoints <= 10_000 }
    ensures { r: Long -> 0 <= r && r <= amount }
    return amount * basisPoints / 10_000
}
```

This one is not proved automatically, because multiplying two variables is nonlinear. The proof goes into `Arith.lean` next to `Arith.kt`:

```lean
theorem bank.core.feeCents.proof : bank.core.feeCents.Obligation := by
  intro amount basisPoints
  unfold bank.core.feeCents
  have lo := @Int.mul_nonneg amount.toInt basisPoints.toInt
  have hi := @Int.mul_le_mul_of_nonneg_left basisPoints.toInt 10000 amount.toInt
  vcgen with (try finish)
  all_goals grind
```

`feeCents.Obligation` is generated from the Kotlin contract. The proof file cannot change what is claimed, only show that it holds. A reviewer therefore reads the Kotlin contract and can ignore the Lean file, which is what makes AI-written proofs acceptable. Laws work the same way, as Boolean functions with `ensures { r -> r }`: `append(append(a, b), c) == append(a, append(b, c))` is stated in Kotlin and proved by induction in Lean.

| Question | Design used in the prototype |
|---|---|
| Where does translation happen? | On compiler IR, after desugaring and smart casts. Errors go through the message collector, so `@file:Suppress("ALL")` has no effect. The price is that errors appear at build time, not while typing. |
| What does Kotlin code become? | Lean `do` notation with the same control flow. `Int` → `Int32`, `Long` → `Int64`, `T?` → `Option`, sealed hierarchy → inductive type, data class → structure. |
| Exceptions and overflow? | A function returns, throws or diverges. "Proved" means it returns, and that no `Int` or `Long` operation overflows. |
| Must every function have a contract? | No. Without one it must still be shown to terminate without exceptions or overflow. |
| Loops, recursion? | `invariant { }` and `decreases { }` in Kotlin. For `for` loops the bounds and the measure are generated. |
| Unsupported construct? | Compile error at the construct. Nothing is approximated. |

## What the prototype showed

| Check (first-hand) | Result |
|---|---|
| Automatic proofs | 11 of 15 core functions, including `transfer` (money is conserved), `decideLogin` and `sort` |
| Seeded bugs | All 4 reported at the right line with an executed counterexample, for example `lo = 1, hi = 2147483647 -> integer overflow` for `(lo + hi) / 2` |
| Wrong loops | A non-inductive invariant and a non-terminating loop were both rejected |
| Constructs outside the subset | 16 kinds rejected, among them `var` properties, `try`, `as`, lambdas, I/O, strings, generics and top-level state |
| Translation vs. JVM | 23 functions on 50,807 inputs: no disagreement. In 1,021 cases the JVM wraps and the model reports overflow, as intended. Three mutations injected into the generated Lean were all detected. |
| Cheating proofs | 5 of 5 rejected in the final version: `sorry`, an extra axiom, a weaker statement, a faked audit command, and a proof smuggled past the kernel |
| Bytecode | No trace of the contracts; `midpoint` is 8 instructions |
| Build time | 15 functions: 7.3 s for Lean. 200 functions: 11.1 s. That is about 4.5 s of fixed cost plus roughly 30 ms per function. |

The sample code is mine, small, and written to fit the subset, so 11 of 15 is not a forecast for your code. The four manual proofs show where the effort goes: two needed nonlinear arithmetic facts, two needed induction or a case split.

**A counterexample is a bonus, not a guarantee.** The prototype runs the Lean model on boundary values. It finds witnesses near 0, ±1 and the type limits and misses rare ones. An SMT solver is better at this.

## Three weaknesses the prototype exposed

**1. The translator is trusted.** The two false "proofs" came from name capture, and both were fixed. A third probe, with a function named `max` and a class named `Option`, hit the same problem but failed safely. All three are now regression tests. The trusted code is about 870 lines of Kotlin plus the definitions in a 237-line Lean runtime file. The differential test against the JVM is the main defence and belongs in the product from day one. A production version should generate Lean terms with systematically mangled names rather than text.

**2. Checking a proof inside Lean is not enough.** The first audit used `#print axioms`. Two of the five cheats got past it, one of them by redefining that very command. The verdict now comes from `lake comparator`, which ships with Lean. It compares the exported statements with the submitted proofs, checks the axioms, and replays everything in a fresh kernel. This costs about 4 seconds and could run only in CI. Its sandbox needs Linux, so on macOS a malicious proof file could still run code during the build.

**3. The boundary is unprotected unless you make it total.** `requires` is erased, so a caller outside the core can break it silently: `clamp(5, 10, 0)` returned 10 although the contract promises a value of at most 0. A run-time check is no safe substitute, because contracts use unbounded integers while a compiled check would wrap. The prototype has an option that enforces the better rule: **a public core function may not have a precondition; it returns a sealed error instead.** This is your idea of sealed types over exceptions, and it is needed for soundness, not just for style.

Some things stay outside the model. Stack depth is one: `sort` on 200,000 elements throws `StackOverflowError` although it is proved to return. Memory limits and other compiler plugins that rewrite the core are two more. A contradictory `requires` also makes a proof trivially true, and the prototype does not warn about that yet.

## Make the core a module, not a package

The prototype selects a package because that was simpler. For the product a module is the better unit:

- `internal` is enforced per module, so helpers with preconditions are really unreachable from unverified code.
- Any file can declare itself part of a package, so a package is not a closed set.
- One module gives one Lean project, one cache entry and one verdict.

The strict subset can be taken from the strict-subset report's core tier almost unchanged. The spike adds four rules: public functions are total, contracts come first in the body, recursion and `while` need `decreases`, and there are no assignments inside expressions.

What a real domain core will miss first is **a collection type, then strings and generics**. Kotlin's `List` is read-only but not immutable, so it cannot simply become Lean's `List`. A small persistent list owned by the core is the likely answer. Until that exists, this is suitable for decision logic, state transitions and money arithmetic, not for a whole domain model.

## This changes the earlier recommendation on Lean

The plugin report called Lean "the right second tier for goals a solver cannot close, such as proofs by induction, and the wrong first tier". That judgement assumed Lean would be slow and mostly manual. For a small strict core the measurements point the other way.

| | Lean only | Z3 only (plugin report) |
|---|---|---|
| Routine contracts | Automatic on the sample, about 30 ms per function after 4.5 s of fixed cost | Automatic, milliseconds per goal |
| Induction and lemmas | Yes, through attached proofs | Awkward |
| Way out when automation fails | Write a proof, or let an AI write one that the kernel checks | Rephrase the code or add hints |
| Counterexamples | Sampling only | Strong |
| Trust | Translator, plus a small kernel with independent re-checkers | Translator plus the whole solver |
| Installation | 690 MB download, 3.3 GB unpacked | One small binary |
| Maturity | Experimental, changing monthly | Stable |

**My recommendation is Lean as the only prover for the core.** Two backends would mean two trusted translations. Z3 can be added later purely to find counterexamples, where a mistake would be harmless. One warning from the plugin report still stands: published AI success rates on Lean are lower than on Dafny for the same algorithms ([AlgoVeri](https://arxiv.org/abs/2602.09464)), so hard proofs will cost effort.

The reason this looks different now is recent. Lean has its own verification support for imperative code: loops take `invariant` and `decreasing` clauses, and the `vcgen` tactic turns a program into proof goals ([reference](https://lean-lang.org/doc/reference/latest/The--vcgen--tactic/)). The prototype uses both. Native contract clauses on definitions followed in July 2026; the plugin report did not mention any of this. Lean still labels `vcgen` "experimental and subject to change", and a new minor version arrives about monthly ([releases](https://github.com/leanprover/lean4/releases)). Pin one version and expect upgrade work.

## The reverse direction works but answers a different question

Writing the core in Lean and generating Kotlin has been done. ComposeLife merged [Lean-verified logic](https://github.com/alexvanyo/composelife/pull/3543) in September 2026 and [Lean-generated Kotlin](https://github.com/alexvanyo/composelife/pull/3544) in November, using its own build of the Lean compiler. [Kotlean](https://github.com/kbr-/kotlean) keeps the app logic in Lean and calls it from a thin Android host. I read these projects but did not run them.

This route avoids modelling Kotlin source code. In exchange, the core is no longer written in Kotlin, the team has to read Lean, and you depend on a custom code generator, because I found no official Lean backend for Kotlin or the JVM. It fits a project whose authors already work in Lean. It does not bring verification to Kotlin.

## I found nobody who already does this for Kotlin

- [LeanKt](https://github.com/ahugenb333/leankt) is closest: a Kotlin → Lean plugin published on 3 December 2026. It covers a smaller pure subset without loops, nullables or division, lets `Int` wrap, and expects theorems to be written in Lean. Contracts in Kotlin are on its roadmap. It is MIT-licensed and worth watching.
- [Aeneas](https://github.com/AeneasVerif/aeneas) and [hax](https://pereq.dev/hax/manual/lean/quick_start/) do the same for Rust. The way hax separates generated code from hand-written proofs is the model for the sidecar files here.
- [tenet-jvm](https://github.com/keithadler/tenet-jvm) is an independent Lean proof checker in Java. It might allow re-checking proofs in a JVM build without installing Lean. I have not tried it.

## Next steps, in order

1. **Try the subset on real code.** Pick one real decision or calculation module and count what does not fit. This is the cheapest way to find out whether the idea carries, and nothing here answers it.
2. **Decide on the collection type**, then add generics, since almost every domain core needs both.
3. **Harden the translator**: mangled names, the differential test on generated programs, a warning for contradictory preconditions.
4. **Make it a product**: a real module, Lean as a managed download, results cached by content, comparator in Linux CI.
5. **Automate proof writing**: give an AI the open goal and the counterexample search, and accept whatever the kernel accepts.

Stop or rethink if step 1 shows that most of a typical core needs `List`, `String` and library calls in every function, or if a Lean upgrade breaks the runtime file badly twice in a row.
