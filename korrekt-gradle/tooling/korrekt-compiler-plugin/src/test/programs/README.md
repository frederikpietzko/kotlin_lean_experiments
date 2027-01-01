# Programs with a recorded answer

`ViperProgramsTest` compiles every program in this directory with the Viper backend, through the whole compiler, and compares what
the compiler says with the answer that is recorded next to the program: the same lines in the same order. Most programs claim
something false on purpose, and many were proved at some time. A test fails when an answer changes, so a change of the translator
that proves one of them again, refuses what was accepted, or reports in another order does not get through unseen.

## The sets

Each directory is a set, named after what its programs are about. A new directory is a new set, and needs no code. Next to the
sets there is this file and `.gitattributes`, and nothing else: a program there would be compiled by nobody. The test fails for it,
and for a set without a program.

| Set | What its programs are about |
|---|---|
| `numbers` | functions over numbers and Booleans: arithmetic and its checks, calls, contracts, recursion and measures, what a function knows about another one |
| `numbers-edges` | the same, at its edges: the borders of the number types, the order of evaluation, contracts that mention each other, code outside the subset, names of functions that a translator has to keep apart (`n_*`), and declarations that only have the name of something in Kotlin's library (`h_*`, `hx_*`, `x_*`) |
| `values` | immutable values: classes with invariants, enums, sealed hierarchies, nullable values, strings, narrowing, and names that the translator has to keep apart (`a_names*`, `x_names`, `e_*`) |
| `loops` | `while` and `for`: invariants, measures, `break`, `continue` and `return`, what a loop forgets, clauses in the wrong place, library names that a loop trusts (`h_*`) |

## A program

- `NAME.kt` is a program of one file. All of it is the core: no package is named.
- A folder `NAME/` is a program of several files, some of them Java if it needs that. Its core is the package of its `Core.kt`.
  A folder without a `Core.kt` is all core. A file `options.txt` in a folder has more options of the plugin, one in each line
  (`package=bank.core`).
- A name has letters, digits, `_` and `-`. The comments of a program say what it shows, what the JVM returns where that matters,
  and where the Lean backend answers differently and why.

Every program is compiled on its own, with `translator=viper` and `reuse=false`, and writes to a folder of its own:
`build/proofs/programs/SET/NAME`, with all that the compiler said in `compiler.txt`, and the generated Viper and what Silicon said
in `viper/`. The one thing that differs from a build: the JVM that runs Silicon gets `-XX:TieredStopAtLevel=1` (the setting
`viper.jvm`). Silicon runs for seconds, most of them its start, and without the compiler that optimises such a run needs less than
half of the processor time. The limits of Z3 are steps and no times, so no answer depends on it.

## An answer

`NAME.txt` next to the program. It is what the compiler prints on the command line, cut down to the lines that decide:

- every error, in the order in which the compiler prints them, as `File.kt:line:column: error: ` and the first line of the message.
  The file is named without its folders;
- if every function was proved, the report of the plugin: the line with the count, without its time, and one line for each function;
- every other line with `Exception` or `internal` in it, so that a crash is part of the answer. The line of the code that the
  compiler shows below an error is kept for the same reason, if it has one of these words.

A line ends wherever Unicode ends one, so an error whose function has a line separator in its name is cut there, and after 500
characters. It is the same text as

```sh
python3 .claude/skills/korrekt-develop/scripts/lab.py prove PROGRAM translator=viper [-p PACKAGE] \
  | grep -E 'error:|functions proved|  .* automatically$|Exception|internal' | sed -E 's/^.*\/([^\/]+\.kt)/\1/; s/ in [0-9.]+ s$//'
```

from the root of the repository, and without `translator=viper` this command gives the answer of the Lean backend in the same form.

Both backends have to give the same output for the same program. So the order of the errors is part of an answer, and one line
more or less is a difference, also when the same functions are rejected.

## When a test fails

The failure has the lines that differ, then all that the compiler said: an answer has only the first line of a message, and of
that line 500 characters. And it names a folder, `build/proofs/programs-failed/SET/NAME`. The folder of a program that fails is
moved there with everything in it: `compiler.txt`, and in `viper/` the generated program, the command for Silicon, what Silicon
wrote in each attempt, and `attempts.txt`. It stays there until the same program fails again, whatever runs in between.

So a failure that shows once and not in the next run can still be looked into, and it has to be. The same program has to get the
same answer every time: an answer that comes and goes is a defect, of the translator if `viper/Gen.vpr` is not the same text in
both runs, and otherwise of the checker or of the way Silicon is run. The test does not run a program a second time, because that
would hide it. Do not do so by hand either before you have read the folder.

## Recording

**An answer is written down only after it was compared with what the JVM does and with the Lean backend, and where the two backends
differ, the reason is known.** A recorded answer is what the test trusts from then on: if a false claim is proved in it, the test
keeps it proved.

- The JVM: for a function that is proved, run it, and see that the claim holds for the values that you tried, the borders among
  them. For a claim that is rejected, know why: a call for which it is false, or the stronger contract that it would need.
- The Lean backend: the command above without `translator=viper`. The same errors in the same order, or a reason for each
  difference, written into the comment of the program. A reason is, for example, that the Lean backend proves a false claim there,
  or that it ends with an internal error.

To add a program, put it into its set, check it as above, and record its answer:

```sh
cd korrekt-gradle
./gradlew -p tooling :korrekt-compiler-plugin:recordAnswers -Pkorrekt.record=loops/l_new
```

`recordAnswers` compiles the programs whose `SET/NAME` has the pattern (a regular expression; all programs without it), writes each
answer that is new or has changed, and prints one line for each. It works in folders of its own, `build/proofs/programs-record`,
and in a build with both tasks `test` runs behind it, so the two never write the same files at the same time. Afterwards `git diff` shows what the answers say now: read it
before you commit, line by line. After an intended change of the translator, the same task without a pattern records every answer
that changed; the rule above holds for each of them.

Only this task records. `test` and `check` compare, whatever is on their command line, and fail for a program without an answer,
for an answer without a program, and for a program that gets no answer at all (no error and no report).

A program whose answer says `the Viper translator does not translate this yet` is no test of the translation: it fails as soon as
the feature is there. Add it when its answer says something about the code.
