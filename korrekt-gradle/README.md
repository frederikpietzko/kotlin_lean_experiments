# korrekt: Kotlin rules, proved in Lean

You write the rules of a function next to its code. The compiler plugin translates both to [Lean](https://lean-lang.org), proves that the code keeps the rules **for every input**, and fails the build if it cannot.

```kotlin
fun decideTransfer(from: Account, to: Account, amount: Long, spentToday: Long): TransferDecision {
    // No money appears or disappears.
    ensures { r: TransferDecision -> r !is Booked || from.balance + to.balance == r.from.balance + r.to.balance + r.fee }
    ...
```

Only a small **core** module, or a package, is verified. It has to be written in a strict subset of Kotlin. Everything around it (Spring, Ktor, Compose, Java) stays ordinary code. This is a prototype that is meant to answer the question whether the approach is useful. The answer so far is [below](#is-it-useful).

## Start

```sh
mise trust && mise install      # Java 25 and Lean 4.37.1 (Lean: 690 MB download, 3.3 GB on disk)
mise run prove                  # prove all cores and list how each function was proved
mise run check                  # prove, build and test everything
mise run run:desktop            # or run:spring-boot, run:ktor, run:java, run:getting-started
```

Without mise: install Java 21 or newer and Lean 4.37.1 (for example with elan), then use `./gradlew korrektVerify` and `./gradlew check`.

## What is here

| Module | What it shows |
|---|---|
| [`tooling`](tooling/README.md) | Gradle plugin, compiler plugin and contract API. **How to use it in your own build, the Kotlin subset, and what you have to trust.** |
| [`samples/getting-started`](samples/getting-started/README.md) | Order life cycle. One module, of which one package is verified |
| [`samples/spring-boot`](samples/spring-boot/README.md) | Bank transfers over REST, with a database and transactions |
| [`samples/ktor`](samples/ktor/README.md) | Rate limiter as a Ktor plugin. Contains the only hand-written proof |
| [`samples/java-interop`](samples/java-interop/README.md) | VAT and payment plans, used from plain Java |
| [`samples/job-queue`](samples/job-queue/README.md) | Job queue with retries that changes in place: mutable objects with `@Borrow`, `@Exclusive` and `@Unique`, used by several threads through a `Guarded` |
| [`samples/compose-multiplatform`](samples/compose-multiplatform/README.md) | Bill splitter for desktop and iOS with a shared, verified state |

`tooling` is an included build, so the samples always use the current plugin source.

## Is it useful?

**Yes, for a narrow kind of code: small decision logic with integers and states, where a mistake is expensive.** Money, limits, quotas, life cycles, permissions. Since mutable objects are supported, also small data structures that change in place. **Not yet for typical business code**, mainly because lists are missing.

### What it found

Each core was first written the usual way and only then verified. The verifier found a real mistake in the first version of five of the six cores:

| Core | Mistake in the first version |
|---|---|
| Orders | An order with more paid than its total could be shipped, and `total - paid` could overflow |
| Transfers | `amount + spentToday > DAILY_LIMIT` wraps around for a huge amount, so the daily limit did not apply. A negative `spentToday` was accepted too |
| Rate limiter | `elapsed * perSecond` overflowed for times that the type allowed |
| Bill splitter | The state allowed a tip of 3 %. "Less tip" then led to −2 % and an exception in the UI |
| Job queue | A job that was taken out of a list still pointed to the rest of it, so two jobs owned the same objects |
| VAT, payment plan | No mistake in the code, but one contract was too weak to build on |

It also **missed** one. The first job queue retried failed jobs in the wrong order. Everything was proved, because no contract mentions the order. An ordinary test found it.

### How good are the contracts?

A proof is only as good as its statement. To measure that, a script changed the code of the first five cores in small ways (`<` to `<=`, `+` to `-`, a constant plus one, a line removed) and checked whether the build still passed.

| | Changes | Rejected | Still accepted |
|---|---|---|---|
| Contracts as first written | 126 | 93 | 22, and 11 crashed the tool (fixed since) |
| After improving the contracts | 127 | 117 | 10: three have no effect, seven are real gaps |

- **The first contracts looked complete and were not.** They said what must be true *if* a transfer is booked, so "refuse everything" would have been correct. A contract of the rate limiter even allowed an implementation that never limits anything.
- Improving them was cheap: for orders and transfers the new clauses were proved at once.
- The remaining gaps are mostly facts that no contract can know, such as the VAT rate of 19 %. Those need ordinary tests.
- The [job queue](samples/job-queue/README.md#what-happened-while-writing-it) shows the same: 36 of 40 changes are rejected, 8 of them by the ownership check alone.
- **114 of the 117 rejections came with a concrete counterexample**, found by running random inputs. So contracts plus random testing alone, without any proof, would catch most of these mistakes. What the proof adds is certainty when nothing is found.

### What it costs

| Core | Code | Contracts, checks, laws | Proved | Compile with proof | Without |
|---|---|---|---|---|---|
| Orders | 37 lines | 11 lines | 2 of 2 automatically | 6 s | 0.7 s |
| Transfers | 35 | 23 | 4 of 4 | 8 s | 0.6 s |
| Rate limiter | 24 | 21, plus 17 lines of Lean | 7 of 8 | 14 s | 0.6 s |
| VAT, payment plan | 28 | 21 | 7 of 7 | 8 s | 0.6 s |
| Bill splitter | 36 | 15 | 8 of 8 | 14 s | 0.6 s |
| Job queue | 105 | 42 | 11 of 11 | 13 s | 1 s |

- That is about half a line of specification per line of code.
- The time is only spent when the core changes. An unchanged core costs nothing, and other targets reuse the proof.
- **A failing proof takes longer**: 6 s for simple mistakes, 46 s for the slowest one in the rate limiter. (Apple Silicon Mac, one build at a time.)

### Pros

- Overflow, division by zero, failing `init` checks and reachable exceptions are found without writing a contract at all.
- Errors appear at the Kotlin line, in the terminal, in Gradle and in Xcode, usually with an input that shows the problem.
- Most proofs need no Lean: 39 of 40.
- With mutable objects, the ownership check rules out a whole class of mistakes (two owners, use after handing over) within about two seconds and without any contract.
- [Data races](tooling/README.md#several-threads) on objects of the core are compile errors, also in the unverified code around it.
- It fits into normal builds. Frameworks, Java and iOS do not notice that the core is verified, and contracts are removed from the compiled code.
- A proof cannot be faked by accident or by an AI assistant that takes a shortcut: an independent kernel checks every one of them. That makes it interesting for generated code, where the person reads the contract instead of the code.

### Cons

- **The subset is strict.** No lists, strings beyond equality, `Double`, `BigDecimal` or `suspend`. A shopping cart with a list of items is already out of reach. [Lambdas](tooling/README.md#lambdas) work, but without lists there is no `map` or `filter`.
- **Automation ends suddenly.** Two simple, true laws about the bill splitter were not proved. Stating one fact of the rate limiter with `if` instead of inequalities made two other proofs fail. Then you need Lean knowledge: the one manual proof has 17 lines and took about five attempts.
- **The proof stops at the edge of the core.** With the row lock removed, the verified bank still creates money under parallel transfers. SQL, JSON, clocks and wiring need tests as before.
- You learn a new skill: writing contracts that say enough. The compiler cannot tell you that one is missing.
- It is tied to exactly Kotlin 2.5.0, because compiler plugins use unstable compiler interfaces. Each Kotlin release needs work.
- It is a prototype with one author. The tests here found several bugs in the tool itself, and with some of them [false statements were proved](tooling/README.md#what-you-have-to-trust). They are fixed, but there may be more.

### How far to trust this assessment

The same AI assistant wrote the tool, the samples and this text. The samples were chosen to fit the subset, they are small (24 to 105 lines), and nobody else has tried to use it. The most telling next test is one of your own core modules.

### Suggested next steps

1. **Lists** with `sumOf`, `all`, `any` and `map`. Without them, most real cores do not fit.
2. Take one real module and count how much of it fits the subset.
3. A quick mode that only searches for counterexamples, without a proof. It would need no hand-written Lean and gives most of the benefit while you are typing.
4. Only then: more automation, nested sealed types, other Kotlin versions.

## Limits of this repository

- Tested on macOS with Apple Silicon only. The API is also built for Linux and Windows, but nothing was run there.
- The iOS app was compiled and linked for the simulator, but never started, because no simulator runtime is installed on this machine.
- The plugin is not published anywhere. `mise run publish` writes a local Maven repository to `tooling/build/repo`.
