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
mise run run:desktop            # or run:exchange, run:breaker, run:metrics, run:logs, run:jobs, run:spring-boot, run:ktor, run:java, run:getting-started
```

Without mise: install Java 21 or newer, then use `./gradlew korrektVerify` and `./gradlew check`. A Lean 4.37.1 that is installed already is found (`LEAN_HOME`, mise, elan, `PATH`). Otherwise the first build fetches it into `~/.korrekt`: about 1 GB to download, 3.5 GB on disk.

## What is here

| Module | What it shows |
|---|---|
| [`tooling`](tooling/README.md) | Gradle plugin, compiler plugin and contract API. **How to use it in your own build, the Kotlin subset, and what you have to trust.** Also how the compiler plugin is built: a pipeline in which the translator and the checker can be exchanged |
| [`samples/getting-started`](samples/getting-started/README.md) | Order life cycle. One module, of which one package is verified |
| [`samples/spring-boot`](samples/spring-boot/README.md) | Bank transfers over REST, with a database and transactions |
| [`samples/ktor`](samples/ktor/README.md) | Rate limiter as a Ktor plugin. Contains the only hand-written proof |
| [`samples/java-interop`](samples/java-interop/README.md) | VAT and payment plans, used from plain Java |
| [`samples/job-queue`](samples/job-queue/README.md) | Job queue with retries that changes in place: mutable objects with `@Borrow`, `@Exclusive` and `@Unique`, used by several threads through a `Guarded` |
| [`samples/order-book`](samples/order-book/README.md) | An exchange that matches purchases and sales. **Borrowing**: one step changes two sorted lists |
| [`samples/circuit-breaker`](samples/circuit-breaker/README.md) | Stops asking a service that is down. **Portability**: functions that every thread may call, and results that arrive late or twice |
| [`samples/metrics`](samples/metrics/README.md) | Response times from many threads. **Contention**: who may read and who may change, and one lock against 32 |
| [`samples/log-merge`](samples/log-merge/README.md) | Sorts the logs of several servers with a **`parallel`** merge sort that works in place |
| [`samples/compose-multiplatform`](samples/compose-multiplatform/README.md) | Bill splitter for desktop and iOS with a shared, verified state |

`tooling` is an included build, so the samples always use the current plugin source.

## Is it useful?

**Yes, for a narrow kind of code: small decision logic with integers and states, where a mistake is expensive.** Money, limits, quotas, life cycles, permissions. Since mutable objects are supported, also small data structures that change in place. **Not yet for typical business code**, mainly because lists are missing.

### What it found

Each core was first written the usual way and only then verified. The verifier found a real mistake in the first version of six of the ten cores:

| Core | Mistake in the first version |
|---|---|
| Orders | An order with more paid than its total could be shipped, and `total - paid` could overflow |
| Transfers | `amount + spentToday > DAILY_LIMIT` wraps around for a huge amount, so the daily limit did not apply. A negative `spentToday` was accepted too |
| Rate limiter | `elapsed * perSecond` overflowed for times that the type allowed |
| Bill splitter | The state allowed a tip of 3 %. "Less tip" then led to −2 % and an exception in the UI |
| Job queue | A job that was taken out of a list still pointed to the rest of it, so two jobs owned the same objects |
| Circuit breaker | A result that was reported twice counted as two successful trials, and a made-up permit broke the counters |
| VAT, payment plan | No mistake in the code, but one contract was too weak to build on |
| Metrics | No mistake in the code, but adding up the buckets in an invariant could overflow |
| Order book, log merge | None |

It also **missed** one. The first job queue retried failed jobs in the wrong order. Everything was proved, because no contract mentions the order. An ordinary test found it.

**The more there is to prove, the less it found.** The last three cores in the table need the most contracts and the longest proofs, and their code was right from the start. The proofs are worth something when the code changes, and as a description of what it does.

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

The four samples with borrowing and threads were measured in the same way:

| Core | Changes | Still accepted at first | After improving the contracts |
|---|---|---|---|
| Circuit breaker | 31 | 5 | 0 |
| Metrics | 32 | 2 | 0 |
| Order book | 30 | 1 | 0 |
| Log merge | 34 | 3 | 1, which only makes it slower |

- **The first version of every core had gaps again.** One breaker never stopped asking, one histogram counted almost everything as "over all limits", one exchange charged the wrong price, and one log was sorted backwards. All of them were "proved".
- Closing the gaps took a few lines each. Finding them took the script. **Without such a measurement, I would not rely on contracts**, no matter who wrote them.
- 13 of the 126 rejections came from the ownership check, within 4 seconds. Of the 112 that needed a proof, only 66 came with a counterexample. The tool cannot make up functions, so there is none for the breaker, and random lists rarely hit the right case.

### What it costs

| Core | Code | Contracts, checks, laws | Proved | Compile with proof | Without |
|---|---|---|---|---|---|
| Orders | 37 lines | 11 lines | 2 of 2 automatically | 6 s | 0.5 s |
| Transfers | 35 | 23 | 4 of 4 | 9 s | 0.5 s |
| Rate limiter | 24 | 21, plus 17 lines of Lean | 7 of 8 | 12 s | 0.5 s |
| VAT, payment plan | 28 | 21 | 7 of 7 | 9 s | 0.5 s |
| Bill splitter | 36 | 15 | 8 of 8 | 15 s | 0.5 s |
| Job queue | 105 | 42 | 11 of 11 | 10 s | 0.5 s |
| Circuit breaker | 49 | 22 | 11 of 11 | 10 s | 0.5 s |
| Metrics | 88 | 77 | 25 of 25 | 23 s | 0.5 s |
| Order book | 108 | 102 | 28 of 28 | 46 s | 0.6 s |
| Log merge | 96 | 50 | 13 of 13 | **74 s** | 0.5 s |

- That is about half a line of specification per line of code for decisions, and **up to a whole line for lists that change**: helper functions such as "is sorted" only exist for contracts.
- **Proofs about lists are slow.** More than a minute for 96 lines of code is too long to wait for while typing. `-Pkorrekt.timeout=20` stops earlier, names the functions that are not finished, and still looks for a counterexample.
- The time is only spent when the core changes. An unchanged core costs nothing, and other targets reuse the proof.
- **A failing proof can take longer**: up to 38 s instead of 12 s for the rate limiter. For the log merge it is about the same as for the right version. (Apple Silicon Mac, one build at a time.)

### Pros

- Overflow, division by zero, failing `init` checks and reachable exceptions are found without writing a contract at all.
- Errors appear at the Kotlin line, in the terminal, in Gradle and in Xcode, usually with an input that shows the problem.
- Most proofs need no Lean: 116 of 117.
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
- It is a prototype with one author. The tests here found several bugs in the tool itself, and with some of them [false statements were proved](tooling/README.md#what-you-have-to-trust). They are fixed, but there may be more: **the worst one had been there since the first version** and was only found while writing the last four samples. It could swap the two cases of a null check. No sample was affected, but nobody would have noticed.

### How far to trust this assessment

The same AI assistant wrote the tool, the samples and this text. The samples were chosen to fit the subset or, in the last four cases, the newest features of the tool, they are small (24 to 108 lines), and nobody else has tried to use it. The most telling next test is one of your own core modules.

### Suggested next steps

1. **Lists** with `sumOf`, `all`, `any` and `map`. Without them, most real cores do not fit.
2. Take one real module and count how much of it fits the subset.
3. A quick mode that only searches for counterexamples, without a proof. It would need no hand-written Lean and gives most of the benefit while you are typing. `-Pkorrekt.timeout=5` comes close.
4. A tool that changes the core in small ways and reports what is still proved, like the script that was used here. In the last four samples, it found more gaps in the contracts than the proofs found mistakes in the code.
5. Only then: more automation, nested sealed types, other Kotlin versions.

## Limits of this repository

- Tested on macOS with Apple Silicon only. The API is also built for Linux and Windows, but nothing was run there.
- The iOS app was compiled and linked for the simulator, but never started, because no simulator runtime is installed on this machine.
- The plugin is not published anywhere. `mise run publish` writes a local Maven repository to `tooling/build/repo`.
- Lean is the only prover that was tried. The translator and the checker can be exchanged ([how](tooling/README.md#trying-another-prover)), but nobody has written a second one. So it is not known how well the part that all translators share fits Rocq, Viper or an SMT solver.
