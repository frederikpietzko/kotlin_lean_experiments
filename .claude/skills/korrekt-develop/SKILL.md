---
name: korrekt-develop
description: How to work on korrekt itself - the compiler plugin, its two backends (Lean and Viper), the Lean runtime and proof automation, the API (Guarded, parallel), the Gradle plugin, their tests and docs. Has the map of the code, the fast loop without Gradle (lab.py), how to find out why a proof fails or takes minutes in either backend, traps that cost hours, and decisions that stand. Use this whenever you change anything in korrekt-gradle/tooling, support a new Kotlin feature, debug a proof, a crash or a slow build, or update korrekt's documentation.
---

# Working on korrekt

**First rule: a wrong translation is much worse than a missing feature.** Everything that is not understood completely has to fail with `fail(element, "…")`, never be approximated. Rejecting right code costs somebody a minute, proving a false statement costs the whole point.

## Map

In `korrekt-gradle/tooling/`. The compiler plugin is a pipeline of stages, and each part is a Gradle project of its own. **The list of stages and steps is `korrekt-compiler-plugin/…/plugin/Standard.kt`: read it first.** The way of a core through it, with sources in `<module>/src/main/kotlin/korrekt/…`:

| Stage: steps | What happens | Module and file |
|---|---|---|
| | Options, entry point, messages to the compiler | `korrekt-compiler-plugin`: `Plugin.kt` |
| | Finding `@Borrow` and `@Exclusive` in front of expressions, in the compiler's frontend | `korrekt-frontend`: `Markers.kt` |
| `select`: core | Which files are verified. The declarations of a core, plain data or not, what mentions what; `fail` | `korrekt-frontend`: `Steps.kt`, `Core.kt` |
| `subset`: structure, lean declarations | What a core may consist of | `korrekt-subset`: `Checks.kt` |
| `lower`: lambdas | `inline` functions and lambdas in place are expanded | `korrekt-frontend`: `Expander.kt` |
| `types`: lean types | Names, types, classes, equality in Lean | `korrekt-lean-translator`: `LeanModel.kt`, `Names.kt` |
| `ownership`: ownership, boundary, init cycles | Who owns what, and what is changed where | `korrekt-ownership`: `FlowChecker.kt`; its words (`Place`, `Flow`, `Effects`) in `korrekt-frontend`: `Ownership.kt` |
| `plan`: plan | In which order definitions come, what a proof may use | `korrekt-frontend`: `Program.kt` |
| `translate`: lean translation | **One function**: statements, expressions, contracts, and the text of its proof. Then the whole `Gen.lean` | `korrekt-lean-translator`: `Functions.kt`, `LeanTranslator.kt` |
| `restore`, `threads`: portable, outside | Code around the core: objects without a lock; `@Portable` | `korrekt-threads`: `Outside.kt`, `Portable.kt`; `korrekt-frontend`: `Facts.kt` |
| `prove`: lean proof | Writing the Lean files, counterexamples, turning Lean's errors into Kotlin's. Starting Lean, time limit, the independent check | `korrekt-lean-checker`: `LeanChecker.kt`, `LeanToolchain.kt` |
| `report`, `code` | Deleting proved contracts from the code, `BrokenPromise`, notes for other modules | `korrekt-compiler-plugin`: `Finish.kt` |

- `korrekt-pipeline`: stages, steps, keys, messages, and the interfaces `Problem`, `Checker`, `Check`, `Extension`. Plain Kotlin without the compiler, like `korrekt-lean` and `korrekt-lean-checker`. The interface `Translator` is in `korrekt-frontend`.
- Everything about Lean is one Gradle project, `korrekt-lean`, with the translator and the checker nested in it: `korrekt-lean/korrekt-lean-translator`, `korrekt-lean/korrekt-lean-checker`, in Gradle `:korrekt-lean:korrekt-lean-translator`.
- `korrekt-lean/src/main/resources/korrekt/lean/Korrekt/Rt.lean`: the model (numbers, errors, loops), then the tactics `kt_…`. `kt_compute` is the heart of the automation. `korrekt-lean` also has what translator and checker agree on: `LeanProblem`, `LEAN_VERSION`.
- `korrekt-api`: contract functions, markers, `Guarded`, `parallel`, for JVM and native. `korrekt-gradle-plugin`: options and dependencies.
- Generated per module with Lean: `Gen.lean` (the program), `Auto.lean` (proofs), `Check.lean`. **When something is strange, read `Gen.lean` first.**

The model: a computation is `Kt.K α`, with a value, an error (`overflow`, `divByZero`, `nullPointer`, `thrown`) or no end. Objects are values without identity. That is only right because the ownership check allows one owner.

**The second backend** is `korrekt-viper`, nested in the same way. `translator=viper` chooses it, and its steps are called `viper …` in place of `lean …`. All other stages are shared. Everything generated is in `Gen.vpr`.

| Module | File | What is in it |
|---|---|---|
| `korrekt-viper` | `Viper.kt`, `prelude.vpr` | What translator and checker agree on. Numbers, division, `T?`, strings and function values as axioms |
| `korrekt-viper-translator` | `ViperTranslator.kt` | The order of the work |
| | `Library.kt`, `Compilation.kt` | Guards about the whole core: is a library function really Kotlin's, Java files, annotations, options of the compiler, code that the JVM runs and nobody calls |
| | `ViperModel.kt` | Types and classes as axioms, `init` conditions, which classes are refused (`checkSupported`), and the methods that must fail (`nets`) |
| | `Functions.kt` | **One function.** The same walk as in the Lean translator, with the same names, so read the two next to each other. `notYet(` marks what is missing |
| | `Vpr.kt`, `VprStatements.kt` | Viper as a tree |
| | `VprMethod.kt`, `VprLoops.kt`, `VprDefinition.kt`, `VprProgram.kt` | What is made from the tree: the method with its checks, what a loop forgets, what other proofs know about the function, the whole file |
| | `Proofs.kt`, `Names.kt` | Which facts a proof may use. Names and who owns them |
| `korrekt-viper-checker` | `ViperChecker.kt`, `SiliconOutput.kt`, `ViperToolchain.kt` | The two attempts and the kept results. Reading Silicon. Release, hashes, settings, start |

## The pipeline

- A step gets what earlier stages left under a `Key` (`run[CORE]`), and says so in `needs` and `provides`. The pipeline refuses a list that does not fit before anything runs. `REPORTS` stands for "somebody decided the claims": the steps `report` and `erase contracts` need it, so a list without a proof cannot pass for one with it.
- A stage is a gate: after one with an error, nothing runs. The steps of one stage all run, in the order of the list, so one build shows all there is to fix. **The order decides which mistake is reported first**, and the test `the standard pipeline` shows it. Moving a check to another stage changes what users see.
- A step that reads the compiler's tree of the program is never `concurrent`: the tree creates parts of itself on demand, and nothing in it is made for several threads. Only steps with text, files and processes run at the same time, like checkers.
- A new translator, checker, check or extension needs no change here: the README says how (`Trying another prover`), and `Fakes.kt` in the tests of the compiler plugin has one of each. Everything that reads code keeps the first rule: `fail` inside of `run.guard`.
- `trace=FILE` as an option writes which step took how long. `set=KEY=VALUE` reaches a part as `run.settings["KEY"]`.
- A checker fetches the prover that it needs on its own: `run.settings.fetched.get(name, what, Archive(url, sha256))` in `korrekt-pipeline`, `Tools.kt`. The Lean checker does so when nobody says where Lean is (`LeanRelease` in `LeanToolchain.kt`: one hash for each kind of machine, new ones for a new version of Lean). The tests never fetch 1 GB: they serve small archives from this machine, and `without = setOf("lean")` in `compile` leaves the option out. A compiler holds its messages back until it is done, so the note about a long download comes from the Gradle plugin (`FetchNotice`).

## The fast loop

Gradle takes minutes for all tests. `scripts/lab.py` (in this skill, plain Python) compiles and proves in seconds:

```sh
L=.claude/skills/korrekt-develop/scripts/lab.py       # from the root of the repository
python3 $L --help
python3 $L prove Try.kt                               # result in korrekt-gradle/build/lab/out/Try/lean/Gen.lean
python3 $L prove Try.kt verify=false                  # only translate, 2 s
python3 $L prove Try.kt translator=viper              # the same with Viper: …/Try/lean/Gen.vpr and attempts.txt
python3 $L marks parallel2                            # one folder of test data with "// ! …" lines
cd korrekt-gradle && mise exec -- ./gradlew -p tooling :korrekt-compiler-plugin:test --tests '*null checks*'
```

It rebuilds the plugin when the sources changed (by content) and works with copies of its jars, so long runs are safe while you edit. It gives the compiler the same jars as Gradle does: the list is written by the task `:korrekt-compiler-plugin:pluginClasspath`.

`prove`, `marks` and `mutate` take `translator=viper`. `compare`, `fuzz`, `times`, `goals`, `steps` and `lean` work with Lean only. The script takes the Viper tools from `VIPER_HOME` or `~/.korrekt`, and wants to find a Lean in any case.

For each change:
1. Write the program that shows the problem, and see it fail.
2. Read its `Gen.lean`. Write down by hand what it should be.
3. Change the plugin. For a change of the translation, run `compare` on odd programs and `fuzz` with new seeds, for the Viper translator `jvm.py`, see the skill `korrekt-attack`. A test that you wrote for your own idea is not enough.
4. Prove the four large samples, `order-book`, `metrics`, `circuit-breaker`, `log-merge`: they notice when the automation gets weaker. About two and a half minutes. A change of a shared stage has to hold in both backends.
5. Add tests, see that they fail without the change (`sabotage`, also for `Rt.lean` and `prelude.vpr`), then the full run.

Full run, before you say that something is done:

```sh
cd korrekt-gradle
mise exec -- ./gradlew -p tooling check               # both backends
mise exec -- ./gradlew --rerun-tasks --no-build-cache -Pkorrekt.reuse=false korrektVerify test jvmTest   # all samples from scratch, 2 minutes. Once more with -Pkorrekt.translator=viper
mise run check                                        # as a user would do it, with the iOS framework
```

## Tests

The pipeline has tests of its own in `korrekt-pipeline/src/test` (order, gates, concurrent steps), and `ExchangeTest.kt` puts other translators, checkers and checks into the plugin. Everything else is in `korrekt-compiler-plugin/src/test/`. A folder in `data/` is one compilation, `PluginTest.kt` says what is expected:

- `accepted("x")`; `rejected("x", "text of an error", unproved = setOf("f"))`, exactly these functions; `rejectedLines("x")`, exactly the lines with `// ! text`.
- `diff…/Objects.kt`: random programs that behave the same on the JVM and in Lean. The generators are in the skill `korrekt-attack`.
- Every rejection needs a twin that is accepted, otherwise the test also passes if the plugin rejects everything.
- `ViperPluginTest` runs all of `PluginTest` with Viper, so a new test there counts for both backends. Where they may differ, the test asks which one it is. A test that calls `leanOnly()` is skipped with Viper.
- `programs/` are programs with a recorded answer of the Viper backend (`ViperProgramsTest`). After a change, `-p tooling :korrekt-compiler-plugin:recordAnswers -Pkorrekt.record=loops/l_new` writes what is new. Read `programs/README.md` first: an answer is recorded only after it was compared with the JVM and with Lean.
- Parts of the Viper backend alone: `-p tooling :korrekt-viper:korrekt-viper-translator:test :korrekt-viper:korrekt-viper-checker:test`. Without `VIPER_HOME`, the tests fetch the tools as a build does.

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

**With Viper**, everything is in the folder of `Gen.vpr`:

1. `attempts.txt` has the result in its last line, with the lines of `Gen.vpr` that failed in every attempt. If it says that Silicon was stopped, the time limit is the reason.
2. Go to such a line. `assert <claim>   // File.kt:3:5 overflow`: is this what Kotlin means? If not, it is a mistake in the translation, and not a weak prover.
3. Read upwards. Known are the `inhale` lines, the assignments, the conditions of the branches around the line, and an `assert` that stands alone, such as one for an overflow. An `assert` inside of `if (c$…) { …; inhale false }` is not known behind it. `inhale use$K$k$bank$core$f()` at the top switches on the contract of `bank.core.f`, `use$DEF$…` its definition. If the one you need is not there, the function needs an `ensures`, or `Proofs.kt` leaves it out.
4. Copy `Gen.vpr`, put `assert` lines into it to see where the knowledge ends, and run it with the command in `command.txt`. That takes no compiler.
5. `set=viper.limit=3000` tells a claim that is only expensive from one that lacks a fact. `set=viper.solver='smt.arith.solver=6 smt.random_seed=3'` shows if it was luck.
6. An axiom is only used where a term of its trigger `{ … }` is written. A true fact that does nothing is usually that.

`set=viper.smoke=true` puts the claim `false` at the end of every proof. All of them have to fail; one that is proved has a contradiction in its conditions or in the axioms. `set=viper.selfcheck=true` also asks for each function if its definition says what its code does.

## Traps

**Generated Lean**
- **Layout means something.** One column too far to the left, and a line belongs to another case of a `match`: that was the worst mistake so far. Build nested code with `out.child()`, and never cut or join lines as text.
- Names: everything goes through `lid`/`gid` and the reserved names. A new name that the generator writes has to be reserved in `Names.kt`.
- **The same code has to give the same Lean every time**, otherwise a result that is already there is not found again, neither in the next build nor by the next target. A `HashMap` or `HashSet` with parts of the compiler's tree as keys has no order of its own: it follows numbers that the JVM hands out. Never let its order reach the output; use a `LinkedHashMap`, or sort. To see if it does, compile a few times with `-XX:+UnlockExperimentalVMOptions -XX:hashCode=0`, which draws these numbers at random, and compare `Gen.lean`. Plain runs show nothing: six of six gave the same order, so a new JVM seems to start with the same numbers. They change when something else does, such as the code of the plugin. With `-XX:hashCode=2` all numbers are equal, and a small map keeps the order in which it was filled. This is how the order of the `…_before` lines of a loop was found to follow such numbers (`rootNames` in `Functions.kt`, seen with `difflambdas`). It is a `LinkedHashMap` now, and the test with `data/frames` notices when it is not.
- Facts that are remembered about a variable (`checked`, `held` in `Functions.kt`) have to go when the variable, its owner or a part of it changes, also in only one branch.

**Generated Viper**
- **An axiom has to be true for every value of its Viper type**, also for those that no Kotlin code makes: the value in a `null`, a property of another case, an object whose `init` condition does not hold. Otherwise the axiom carries the condition. And none may say that a type has no value. One that breaks this proves everything, everywhere, and only the `nets` may notice.
- **Code is a tree and never text.** The method with the checks and the definition that other proofs use come from the same tree, so they cannot differ. A new kind of statement needs an answer in `VprMethod.kt`, `VprLoops.kt` and `VprDefinition.kt`, and "no definition" is always a right one.
- A `Check` has two switches. `kept`: the code behind it may build on the claim, right only if the operation ends the code otherwise (an overflow, a null check). `runtime`: the check is part of what the code does, so the definition says it. A wrong `kept` hides the next mistake, a wrong `runtime` makes a definition that is false.
- Viper has one space of names and no shadowing. Every name comes from `Names`, and everything that is declared goes through `Owners`, which refuses a second owner.
- A call is never what its name says: another module or a Java class can have a `kotlin.repeat` too. Each library function that the translator knows needs the guard in `Library.kt`.
- The order of errors is part of the result. `Method.print` has the rule by which it is the one of Lean.
- Raise `RULES` in `ViperChecker.kt` when something else counts as proved. Otherwise old results are used again.
- Silicon says "no" and "I gave up" in the same words. A check has failed only if every attempt says so. A run that was stopped, that says something unknown, or whose exit code does not fit what it says, proves nothing.
- The same code has to give the same `Gen.vpr`, as above for Lean. No test shows it, because the one with `data/frames` is only for Lean. Compare a few runs with `-XX:hashCode=0`.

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
- The compiler cuts the value of a plugin option at each comma: `checker=lean,count` arrives as garbage, on the command line and from Gradle. The tests do not see that, because they hand the options over as a list. So a list is an option that may occur several times (`package`, `translator`, `checker`), and no value has a comma.

**Shell**
- macOS has no `timeout`: `perl -e 'alarm 60; exec @ARGV' COMMAND`.
- Measure times one after another on an idle machine, and say how. Four builds at once take twice as long.
- If you put a mistake into the sources to test something, check with `git diff` afterwards that it is gone.
- **`File.deleteRecursively()` goes through symbolic links** to directories and empties what is behind them. A test that put a link to the Lean installation into its folder, and cleaned the folder that way, emptied the installation on its second run. Delete with `remove(file)` from `korrekt-pipeline` (`Files.kt`), which deletes a link as a link, and never link to a real installation from a directory of the tests: a small script that prints a version is enough to see which program the checker runs.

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
- What only one backend refuses goes to the table "What it refuses that Lean accepts", with what to write instead, and both programs are tried with both.
- `korrekt-gradle/README.md` has the assessment. Improve numbers only with a new measurement, and leave in what speaks against the tool.
- Keep the skills up to date as well: a new trap belongs here, a new pattern in `korrekt-use`, a new kind of attack in `korrekt-attack`.
