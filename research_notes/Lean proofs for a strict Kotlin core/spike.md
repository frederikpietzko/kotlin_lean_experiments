# Spike: Kotlin core → Lean 4, proofs attached

Date 2026-12-23. macOS arm64, Kotlin 2.5.0, JDK 25, Lean 4.37.1. One machine; timings are single runs or three runs where stated.

## Run it

```sh
cd "research_notes/Lean proofs for a strict Kotlin core/spike"
mise trust && mise install   # JDK 25, Kotlin 2.5.0, Lean 4.37.1; versions and checksums are pinned in mise.lock
mise run demo                # guided tour; `mise tasks` lists the rest, README.md explains them
mise run test                # 19 checks with expected outcomes, then the differential test (48 s)
```

`out/` and `*.olean` are ignored by git. Nothing outside `spike/` is touched. The timings below were taken with the compiler
from the Kotlin Toolchain cache, before the mise setup; the mise setup uses the standalone `kotlinc` 2.5.0. Only macOS on
Apple Silicon was tested. The lock file also covers Linux and Intel Macs.

| Path | Content |
|---|---|
| `dsl/Korrekt.kt` | `requires`, `ensures`, `invariant`, `decreases` as empty inline functions |
| `plugin/src/Translate.kt`, `Functions.kt` | IR → Lean: types, code, clauses, obligations (865 lines, trusted) |
| `plugin/src/Plugin.kt` | Driver: runs Lean, maps goals to Kotlin positions, counterexamples, verdict, erasure |
| `lean/Korrekt/Rt.lean` | Lean meaning of the Kotlin operations. Definitions are trusted, specs are proved |
| `core/` | Sample core: `Foo.kt` with hand-written proofs in `Foo.lean` |
| `t/` | Negative tests, cheats, subset violations, differential test |

## Pipeline

1. `Gen.lean`: types, functions, `f.Contract` (what callers may use), `f.Obligation` (what must be proved: callees by
   contract, recursion by induction on the `decreases` measure).
2. `Challenge.lean`: every `f.verified : f.Contract := sorry`, exported to memory **before** hand-written Lean runs.
3. `Auto.lean` (`vcgen … with (try finish)`) for functions without a manual proof; sidecar files in parallel.
   Open goals come back as `KT-OPEN⟦File.kt:line:col …⟧` and become compiler errors at that position.
4. On failure: run the model on boundary values and report the first violation.
5. `Check.lean` derives `f.verified`; `lake comparator` compares statements, checks axioms, replays in the kernel.
6. Only then are the clauses removed from IR.

Encoding: `K α := ExceptT Err Option α` (`none` diverges, `error` throws or overflows, `ok` returns). Recursive functions
use `partial_fixpoint`, so they always type-check and termination becomes part of the proof. `return` inside a loop becomes
a ghost variable plus `break`, with "a returned value satisfies the postcondition" added to the invariant.
Clauses are read over unbounded integers; an undefined clause (division by zero, failed cast) counts as false.

## Results

| Function | Proof |
|---|---|
| abs, clamp, midpoint, countDown, decideLogin, isSorted, lowerBound, sort, append, transfer, transferTotal | automatic |
| feeCents, sumTo | manual: bounds for a product of two variables (`Arith.lean`, 19 lines) |
| insertSorted | manual: case split, then `grind` (`Sorted.lean`) |
| appendAssociative | manual: induction via a total helper function (`Sorted.lean`, 27 lines in total) |

In `t/loops`: early `return`, `for` over `until`, and `while (true)` with `break` verified automatically.

Lean time in ms, 15 functions: Gen 960, Challenge 790, export 730, Auto 968, sidecars 905 and 1301 (parallel), Check 566,
export 1138, comparator 1751; 7.3 s in total, whole compile 9.5 s (three runs, 9.48 to 9.58 s), 2.2 s without verification.
Before the comparator was added: 3.2 s of Lean. Synthetic scaling, copies of 4 functions: 40 functions 6.0 s, 200 functions 11.1 s.

Differential test: 23 functions × 47 × 47 inputs = 50,807 cases; 49,786 equal, 1,021 "overflow" in the model where the JVM
wraps, 0 different. For `arithI` the 958 overflows were recomputed independently and all match. Mutations of the generated
Lean: `<` to `≤` gave 49 differences, swapped subtraction 1,226, loop bound off by one 138.

## Bugs found in the spike itself

| Problem | Effect | Fix |
|---|---|---|
| Parameter named `none` captured Lean's `none` | **False contract "proved"** (`t/capture`) | Reserved names are renamed |
| Parameter named `result` captured the result variable | **False contract "proved"** (`t/capture2`) | same |
| Core function or class named like a Lean name (`max`, `Option`) | Failed closed (`t/capture3`) | same for global names |
| `#print axioms` audit can be redefined by a sidecar | **False contract "proved"** (`t/cheat4`) | `lake comparator` |
| `debug.skipKernelTC` lets an unchecked proof into the environment | **False contract "proved"** (`t/cheat5`) | `lake comparator` |
| Comparator rejected the cheats for a missing base constant, not for cheating | Would have rejected honest code | All base constants are exported |
| Unknown functions in package `korrekt` were taken for clauses and ignored | Found by reading, not reproduced | Compile error |
| Functions without parameters were always rejected; the first fix did not take effect and the tests did not notice | True contracts not provable | Fixed when the mise setup was added; `t/noparams`, `t/noparams2`, and the test runner now fails on unexpected errors |
| `%` demanded a proof that the remainder fits | Needless open goal | Proved once in `Rt.lean` |

## Not covered or not tested

- Generics, `String`, collections, member functions, default arguments, `copy` on sealed members, `do-while`, `continue` in
  `for`, mutual recursion, nested sealed hierarchies, `init` blocks, several core modules.
- No warning for contradictory preconditions. No result cache. The comparator runs without its sandbox, which is Linux-only.
- Stack and memory limits are not modelled (`sort` on 200,000 elements overflows the stack on the JVM).
- Only run through the command-line compiler; not with Gradle, `./kotlin build` or an IDE. Interaction with other compiler plugins untested.
- An upgrade to another Lean version was not tried.
- Prior art was read, not run: LeanKt, ComposeLife, Kotlean, tenet-jvm, hax, Aeneas.
