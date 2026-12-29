---
name: korrekt-develop
description: How to work on korrekt itself - the compiler plugin, the Lean runtime and proof automation, the API (Guarded, parallel), the Gradle plugin, their tests and docs. Has the map of the code, the fast loop without Gradle (lab.py), how to find out why a proof fails or takes minutes, traps that cost hours, and decisions that stand. Use this whenever you change anything in korrekt-gradle/tooling, support a new Kotlin feature, debug a proof, a crash or a slow build, or update korrekt's documentation.
---

# Working on korrekt

**First rule: a wrong translation is much worse than a missing feature.** Everything that is not understood completely has to fail with `fail(element, "…")`, never be approximated. Rejecting right code costs somebody a minute, proving a false statement costs the whole point.

## Map

In `korrekt-gradle/tooling/`. The way of a core through the plugin:

| Step | File in `korrekt-compiler-plugin/src/main/kotlin/korrekt/plugin/` |
|---|---|
| Options, entry point, errors, deleting proved contracts from the code | `Plugin.kt` |
| Finding `@Borrow` and `@Exclusive` in front of expressions, in the frontend | `Markers.kt` |
| `inline` functions and lambdas in place are expanded | `Expander.kt` |
| Who owns what, and what is changed where | `Ownership.kt` |
| Which declarations there are, in which order, types, what a proof may use | `Translation.kt` |
| Names, types, classes, equality; `fail` | `Translate.kt` |
| **One function**: statements, expressions, contracts, and the text of its proof | `Functions.kt` |
| Writing the Lean files, counterexamples, turning Lean's errors into Kotlin's | `Verifier.kt` |
| Starting Lean, time limit, the independent check | `Lean.kt` |
| Code around the core: objects without a lock; `@Portable` | `Outside.kt`, `Portable.kt`, `Facts.kt` |

- `src/main/resources/korrekt/lean/Korrekt/Rt.lean`: the model (numbers, errors, loops), then the tactics `kt_…`. `kt_compute` is the heart of the automation.
- `korrekt-api`: contract functions, markers, `Guarded`, `parallel`, for JVM and native. `korrekt-gradle-plugin`: options and dependencies.
- Generated per module: `Gen.lean` (the program), `Auto.lean` (proofs), `Check.lean`. **When something is strange, read `Gen.lean` first.**

The model: a computation is `Kt.K α`, with a value, an error (`overflow`, `divByZero`, `nullPointer`, `thrown`) or no end. Objects are values without identity. That is only right because the ownership check allows one owner.

## The fast loop

Gradle takes minutes for all tests. `scripts/lab.py` (in this skill, plain Python) compiles and proves in seconds:

```sh
L=.claude/skills/korrekt-develop/scripts/lab.py       # from the root of the repository
python3 $L --help
python3 $L prove Try.kt                               # result in korrekt-gradle/build/lab/out/Try/lean/Gen.lean
python3 $L prove Try.kt verify=false                  # only translate, 2 s
python3 $L marks parallel2                            # one folder of test data with "// ! …" lines
cd korrekt-gradle && mise exec -- ./gradlew -p tooling :korrekt-compiler-plugin:test --tests '*null checks*'
```

It rebuilds the plugin when the sources changed (by content) and works with a copy of the jar, so long runs are safe while you edit.

For each change:
1. Write the program that shows the problem, and see it fail.
2. Read its `Gen.lean`. Write down by hand what it should be.
3. Change the plugin. For a change of the translation, run `compare` on odd programs and `fuzz` with new seeds, see the skill `korrekt-attack`. A test that you wrote for your own idea is not enough.
4. Prove the four large samples, `order-book`, `metrics`, `circuit-breaker`, `log-merge`: they notice when the automation gets weaker. About two and a half minutes.
5. Add tests, see that they fail without the change (`sabotage`), then the full run.

Full run, before you say that something is done:

```sh
cd korrekt-gradle
mise exec -- ./gradlew -p tooling check               # 3 minutes
mise exec -- ./gradlew --rerun-tasks --no-build-cache -Pkorrekt.reuse=false korrektVerify test jvmTest   # all samples from scratch, 2 minutes
mise run check                                        # as a user would do it, with the iOS framework
```

## Tests

In `korrekt-compiler-plugin/src/test/`. A folder in `data/` is one compilation, `PluginTest.kt` says what is expected:

- `accepted("x")`; `rejected("x", "text of an error", unproved = setOf("f"))`, exactly these functions; `rejectedLines("x")`, exactly the lines with `// ! text`.
- `diff…/Objects.kt`: random programs that behave the same on the JVM and in Lean. The generators are in the skill `korrekt-attack`.
- Every rejection needs a twin that is accepted, otherwise the test also passes if the plugin rejects everything.

## When a proof fails or is slow

Measure before you change anything. Guesses about `grind` were wrong most of the time.

```sh
python3 $L prove order-book && python3 $L times order-book     # which function
python3 $L goals order-book match                             # which goal, in units of work and in ms
python3 $L steps order-book match vc18                        # which step of kt_compute
```

- **Units and time are different things.** Limits count memory allocations. If a goal takes 200 s for few units, something runs that is not counted. Then look at the process itself: `sample <pid> 5` on macOS shows the C functions. That is how it turned out that `grind` compared every `fun v => …` in the goal with every other one, which took minutes for wrong claims. The fix was `grind -funext`.
- `goals` says OPEN for a goal, but only the first main step is measured. Later steps can still prove it.
- Wrong claims take longest, because everything is tried. Measure wrong versions too, not only the samples that pass.
- `kt_compute` tries several things in a row (`first | … | …`). Cheap ones first, and every one needs a limit (`kt_budget`), or it takes the rest from those behind it. A new limit that helps one sample often breaks another, so prove all four.
- If the counterexample search finds nothing, the claim may still be false.

## Traps

**Generated Lean**
- **Layout means something.** One column too far to the left, and a line belongs to another case of a `match`: that was the worst mistake so far. Build nested code with `out.child()`, and never cut or join lines as text.
- Names: everything goes through `lid`/`gid` and the reserved names. A new name that the generator writes has to be reserved in `Translate.kt`.
- Facts that are remembered about a variable (`checked`, `held` in `Functions.kt`) have to go when the variable, its owner or a part of it changes, also in only one branch.

**Lean**
- A timeout is not an ordinary exception, `try … catch` lets it through. Use `tryCatchRuntimeEx`, and wrap the message in a new one (`throwError "budget: {…}"`). A message that is passed on unchanged keeps its mark, and slips through the next `catch`.
- `all_goals` goes on after an error and gives up the goal, except inside of `first` or `try`.
- Lean prints all messages in the order of the file and at the end. What has to be known after a time limit must go to a file (`done.txt`).
- `simp only [f]` with a recursive `f` can go round in circles. `kt_maybe` survives that.
- The automation was tuned for exactly Lean 4.37.1. Another version means testing everything again.

**Kotlin**
- The plugin sees the IR, where `if`, `when`, `?.` and `?:` are blocks with temporary variables. `dump=FILE` as an option writes it.
- The IR differs between a core in the same module and one in another module (class files). Test both.
- Only Kotlin 2.5.0. The compiler interfaces change with every version.

**Shell**
- macOS has no `timeout`: `perl -e 'alarm 60; exec @ARGV' COMMAND`.
- Measure times one after another on an idle machine, and say how. Four builds at once take twice as long.
- If you put a mistake into the sources to test something, check with `git diff` afterwards that it is gone.

## Decisions that stand

The maintainer decided these. Ask before you change one:
- **Borrowing is explicit**, at parameters, calls, `this` and variables. Nothing is inferred until the rules are proved in practice.
- **No lifetimes**, and no `@Local`: what is borrowed cannot be stored or returned.
- **Lambdas have to work in the core.** They are essential to Kotlin, so a missing lambda feature is a gap and not a simplification.
- Data race safety with `@Portable`, `Guarded` and `parallel`, after the modes of OxCaml.
- Only a core module or package is verified, in a strict subset. Only the current Kotlin version.
- Lists and arrays are missing, and the biggest gap for real code.

## Documentation

The docs are part of the result: this project exists to judge whether the approach is useful.
- `tooling/README.md` is the reference. A new feature or rule changes the subset table and the section about it. Numbers in it (tests, compared calls, lines of code) are checked with a command and not remembered.
- Code in the README is compiled as a test (`data/readme`). Keep both the same.
- A mistake that could prove something false goes to "What you have to trust", with how it was found.
- `korrekt-gradle/README.md` has the assessment. Improve numbers only with a new measurement, and leave in what speaks against the tool.
- Keep the skills up to date as well: a new trap belongs here, a new pattern in `korrekt-use`, a new kind of attack in `korrekt-attack`.
