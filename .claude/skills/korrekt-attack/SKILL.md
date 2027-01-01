---
name: korrekt-attack
description: How to attack korrekt and find out whether its proof system is correct - false claims that get proved, data races that are accepted, differences between the JVM and the model in Lean or Viper, gaps in the ownership and thread checks, and contracts that say too little. Use this whenever someone asks if korrekt is sound, wants to break, fuzz, audit or stress it, asks "should this really compile?", or after any change to the translation, the ownership check, the thread checks, Guarded or parallel, even if nobody asked for a test.
---

# Attacking korrekt

A verifier that proves one false statement is worse than none, because people rely on it. So look for these, in this order:

1. **A false claim is proved.** The worst one.
2. **A data race or a second reference to a mutable object is accepted.** Then the proofs are about something else than what runs.
3. **The plugin crashes, or the generated Lean does not check.** Harmless by itself, but often the visible end of (1), see below.
4. A right program is rejected, or a proof takes forever. Annoying, not dangerous.

Expect to find something. The worst mistake so far was in the tool from the first version on, and survived more than 3 million comparisons, 84 rules that were broken on purpose, and more than 200,000 programs compared with Rust, because none of these programs had a null check whose early return had two statements.

## Where a mistake can be

| Part | Can it prove something false? |
|---|---|
| With Lean: prover tactics (`Rt.lean`, the `kt_…` part), hand-written proofs | **No.** Lean's kernel checks the result independently. Don't spend time here |
| **Translation** (`korrekt-lean-translator`: `Functions.kt`, `LeanModel.kt`, `LeanTranslator.kt`; `korrekt-frontend`: `Core.kt`, `Program.kt`, `Expander.kt`; `korrekt-subset`) and the model in the first part of `Rt.lean` | **Yes.** If it misreads Kotlin, the proof is about another program |
| **Ownership check** (`korrekt-ownership`: `FlowChecker.kt`; `korrekt-frontend`: `Ownership.kt`) | **Yes.** Lean's objects are values. A second reference that is not noticed makes them wrong |
| **Thread checks** (`korrekt-threads`: `Outside.kt`, `Portable.kt`; `korrekt-frontend`: `Facts.kt`), `Guarded`, `parallel` (`korrekt-api`) | Yes, for programs with several threads |
| **With Viper: everything.** `korrekt-viper-translator`, the axioms in `prelude.vpr` and those that the translator writes, `korrekt-viper-checker`, Silicon, Z3 | **Yes.** No kernel checks a proof again. See [below](#the-viper-backend) |
| **The pipeline** (`korrekt-pipeline`, and `Standard.kt` in `korrekt-compiler-plugin`) and what the Lean checker does with Lean's answer (`korrekt-lean-checker`) | **Yes.** A check that does not run, a stage that goes on after an error, or a "no" that gets lost lets unproved code compile |
| Removing contracts from the bytecode (`Finish.kt` in `korrekt-compiler-plugin`) | Yes, if it removes or changes other code |
| Contracts of a core | Not a mistake of the tool, but the most common reason why "proved" code is wrong. See `korrekt-use`, "Do the contracts say enough?" |

"What you have to trust" in `korrekt-gradle/tooling/README.md` lists what has been tried and found. Read it first, and the known errors in `known-bugs/README.md` next to it, so you attack something new.

## Tools

```sh
L=.claude/skills/korrekt-develop/scripts/lab.py           # from the root of the repository
python3 $L compare Try.kt                                 # your own functions, on the JVM and in Lean
python3 $L fuzz nulls --seeds 1-10 --count 300            # random programs. Also: objects, lambdas, returns, functions, parallel
python3 $L fuzz objects --seeds 1-10 --rust               # ownership rules, with Rust as a referee
python3 $L prove False.kt                                 # false claims: each one has to be rejected. Once more with translator=viper
python3 .claude/skills/korrekt-attack/scripts/jvm.py Try.kt   # your own functions, on the JVM and as claims for Viper
python3 $L marks FOLDER                                   # lines with "// ! message" have to be rejected, all others not
python3 $L users FOLDER --core NAME                       # ordinary code around a core
python3 $L sabotage changes.txt --tests '*null checks*'   # break the plugin, see if its tests notice
```

Use seeds that nobody has used, large and arbitrary ones. The same seed always gives the same programs.

## Method 1: odd programs, JVM against Lean

The best return for the time. Write functions `fun f(x: Int, y: Int): Int` that do something unusual with a feature, without any contract, and `compare` runs all of them for 144 pairs of numbers. Any difference except a wanted `!overflow` is a mistake in the translation, and with it, something false can be proved. This one shows the worst mistake, in ten seconds:

```kotlin
fun number(x: Int?, n: Int): Int {
    if (x == null) {
        if (n > 3) return 1
        return 2                  // Lean took this line for the code after the `if`
    }
    return 3
}
fun early(x: Int, y: Int): Int = number(if (x > 2) x else null, y)
```

Every line should change the result in some way, otherwise a mistake in it stays invisible: collect in `h = h * 7 + …`, with a remainder so that nothing overflows.

**Combine two features.** Single features work, the mistakes were always in combinations:
- early `return`, `break`, `continue`, `return@label` **with** null checks, `when`, loops, lambdas, and more than one statement in front
- something that changes an object **inside** an expression: left and right of `&&`, `||`, `?:`, in arguments, in conditions, in the receiver
- a fact that is remembered (`if (a != null)`, `is`), and then the variable, the object or its owner changes, in only one branch or in a loop
- order: receiver, arguments, default values, `a.b.n = f(…)`, `i++` in the middle
- names: shadowing in nested lambdas, names that mean something in Lean or in the generated code (`some`, `K`, `Contract`, `proof`, `at`, `x1`)
- edges of numbers: `Int.MIN_VALUE`, division and remainder of negative numbers, `Int` with `Long`, `toInt()`
- `copy`, equality of data classes with nullable or recursive parts, `inline` functions that are used twice

**"Unknown identifier" in generated Lean is an alarm.** It means that a line ended up in the wrong place. In most programs that gives an error, in a few it still checks and means something else. The worst mistake was found this way. Find out why, never just rename.

## Method 2: random programs

Run the existing generators after every change to the translation. For a new feature, write a new one: a module in `scripts/generators/` with `PRELUDE` and `Gen(seed).function(k)`, which returns the lines of one program with `fun w<k>(x: Int, y: Int): Int`. `returns.py` is a good model.

What makes a generator useful:
- **Look at the first line of the output**, not only at `0 DIFFERENCES`. If few programs are accepted, or there are few different results, it tests little. When these generators were moved here, one threw away most of its programs because of a variable with a wrong name, and still said "0 DIFFERENCES".
- Something has to happen in every branch. The first generator for returns had only branches with a single `return`, so it could not find the mistake.
- Let it find a known mistake. Put one into the plugin (git has old ones), run it, and restore the file. If it finds nothing, the generator is not good enough, or the wrong plugin was tested.
- `--rust` prints programs that are accepted here and not by Rust. There should be none. The other way round is only stricter, but look at new kinds. The wanted differences are in the tooling README, "Compared to Rust and OxCaml".

## Method 3: false claims

For a suspicion about facts, ownership or contracts, write a claim that is false on the JVM, but would be true if your suspicion is right. **Next to it, a twin that is true**, so that you notice if the first one is only rejected for another reason.

```kotlin
// false: x == null || r == 5            true twin
fun number(x: Int?, n: Int): Int { ensures { r: Int -> x == null || r == 5 }; if (x == null) { require(n == n); return 5 }; return n }
fun number2(x: Int?, n: Int): Int { ensures { r: Int -> r == (if (x == null) 5 else n) }; if (x == null) { require(n == n); return 5 }; return n }
```

- Count: the number of rejected functions has to be the number of false claims. One missing line in a long output is easy to overlook.
- Every false claim that is accepted: run it on the JVM with an input that breaks it, before you call it a false proof.
- Also try to cheat: `sorry` or axioms in `.lean` files, contracts that change something, `ensures` about an object that was handed over, `old` around everything.

## Method 4: get around the checks

Removing rules cannot show that a rule is **missing**. Only an attacker finds that. The goal is always the same: use an object at two places, or without its lock. Go through **all** ways in which Kotlin moves a value, one line each, in a file with `// ! ` marks:

- lambdas, function references (`Counter::inc`, `c::inc`), property references, SAM conversion, `fun interface`, anonymous objects
- types that hide it: `Any`, generics, `*`, a function `(Any) -> Unit` where `(Account) -> Unit` is expected, type aliases, casts
- places that store: properties, `lazy` and other delegates, collections, `vararg` and `*`, default values, companion objects, singletons, enum entries, top-level `val`s, `Pair`, exceptions
- superclasses with a `var`, interfaces, overriding, sealed classes, extension functions, `inline` functions, infix and operators
- the same across modules, where the check only sees class files, and in the same module outside of the core
- `look` that changes something, `change` that gives the object away, a `Guarded` that takes an object somebody still has

## Method 5: break the plugin

`sabotage` applies each change to a copy of the plugin and runs the tests you name, those of the compiler plugin or of another part (`--task :korrekt-pipeline:test`, or `--task :korrekt-viper:korrekt-viper-checker:test` for a nested one). `NOT NOTICED` means that a test is missing or that the rule is superfluous. Do it for every new rule. Name tests narrowly, all of them take minutes per change.

## The Viper backend

`translator=viper` chooses it, and methods 3, 4 and 5 work with it as they are (`prove`, `marks`, `sabotage`). For a change in `prelude.vpr`, name tests that prove something with it, such as `*ViperLoopsTest*`. Methods 1 and 2 do not: generated Viper cannot be executed, so `compare` and `fuzz` have nothing to run. **The JVM is still the reference.** Its results become claims:

```sh
python3 .claude/skills/korrekt-attack/scripts/jvm.py Odd.kt --numbers -3,-1,0,1,2,5
```

It runs every `fun f(a: Int, b: Int): Int { … }` without a contract that nothing else in the file calls (the result can also be a `Long` or a `Boolean`) for all pairs of these numbers, and proves two programs: in one, each function promises what the JVM returned, in the other one, something else. `PROVED AGAINST THE JVM` is the find. `NOT PROVED` is one too, or only a proof that Z3 does not find. To keep the second kind rare:
- Small functions, a few in a file. Random programs of the generators are too much for it: their helper functions have no `ensures`, or the time limit ends the run.
- A function that the tested one calls is a single expression without recursion, or has an `ensures` that says its exact value. `number` from method 1 needs `ensures { r: Int -> r == (if (x != null) 3 else if (n > 3) 1 else 2) }`.
- The invariant of a loop says the exact values too.
- `no run of the model gets past` is no difference: the JVM wraps around there, and the model reports the overflow.

Where to look, with a false claim and its true twin for each:

- **Ask both backends.** A false claim that one of them proves is a mistake in that one, and if both do, in a stage that they share. If they reject different lines, one misreads something, or only does not find a proof.
- **A contradiction in the axioms** proves everything. Write a core with every kind of class (recursive, nullable, a sealed hierarchy with one case, value classes), and prove it with `set=viper.smoke=true`: that puts `false` at the end of each proof, and every one has to fail, unless its own conditions contradict each other. In a copy of `Gen.vpr`, write `assert false` behind terms that no Kotlin code makes, such as a property of another case, and run it with the command in `command.txt`.
- **The same code twice.** A function is a method with checks, and a fact that the proofs of others use. Call it from a contract, with arguments for which its code does not return, with a `return` in the middle, when it changes an object. `set=viper.selfcheck=true` compares the two for its own arguments.
- **Something that only has the right name.** Functions of your own called `repeat`, `let` or `compareTo`, in another module, or static methods of a Java class. Names that differ only in `_`, `$` or a digit.
- **Code that runs and that nobody wrote a call for.** Getters that a case overrides, `init` in an object, default values, what the compiler adds or leaves out because of an annotation, an option or a `contract { }`. The model has only what it sees in the core.
- **What a loop forgets**: a variable, a part of an object, or a remembered `null` check that changes only in one branch, after a `break`, or in an inner loop.
- **The checker.** Every way to lose a "no": a Silicon that is stopped, dies or writes half a line, two builds in one directory, a kept result for another program, a claim that fails in only one of the two attempts. Compare the last line of `attempts.txt` with what the build says.

## Known and accepted

Don't report these as finds. Do report it if one of them is worse than described:
- Contradictory conditions prove everything: `requires { x > 3 && x < 3 }` with `ensures { false }`. Nobody can call the function, but there is no warning either.
- `@Trusted` functions, `@Portable` on a class, Java code, libraries, tests, and modules without the plugin are not checked.
- Two locks can block each other, and `look` followed by `change` is not one step.
- Java code in another module can call what is `internal` in the core, past its `requires` or an `init` check.
- Stack and memory: a recursion that is proved to end can still overflow the stack.
- `.lean` files run with your permissions and could forge stored results.

## When you find something

1. **Make it small**, and write down the false claim that is proved. "Lean and the JVM differ" is a hint, the accepted false claim is the evidence.
2. **Since when?** `git log -S` on the line that causes it. If it is old, ask why nothing noticed, and fix that as well: usually a generator lacks a feature.
3. **Look for its siblings**: the same mistake with `is` instead of `null`, `when` instead of `if`, in lambdas, in loops.
4. Fix it, then see that the new tests fail without the fix. Tests: the false claims with their true twins (`rejected(…)` in `PluginTest.kt`), and the feature in a generator and its stored programs (`src/test/data/diff…`). `ViperPluginTest` runs the tests of `PluginTest` with Viper too. A program that only matters for Viper goes to `src/test/programs`, with its recorded answer.
5. **Prove all samples again from scratch**, because earlier results may have relied on it: `cd korrekt-gradle && ./gradlew --rerun-tasks --no-build-cache -Pkorrekt.reuse=false korrektVerify test jvmTest`, and with `-Pkorrekt.translator=viper` if that backend was wrong.
6. Add it to "What you have to trust" in the tooling README, with how it was found and whether a sample was affected.

**Tell the user** first what is false and could be proved, then since when and which of their results are affected. Do not hide it in a list of improvements. If you found nothing, say what you tried and how much of it, not that korrekt is correct.
