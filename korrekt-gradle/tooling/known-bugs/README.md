# Known errors of the Lean backend and of the stages that every backend shares

korrekt proves contracts of Kotlin code by translating it for a prover. Its first rule is that a wrong translation is much worse
than a missing feature: a program that cannot be translated has to be refused with a message, and a claim that is false on the JVM
must never be proved.

This folder lists the places where the existing parts break that rule or fall short of it: the Lean translator
(`korrekt-lean/korrekt-lean-translator`), the Lean checker (`korrekt-lean/korrekt-lean-checker`), and the stages in front of every
translator (`korrekt-frontend`, `korrekt-subset`, `korrekt-ownership`, `korrekt-threads`, `korrekt-pipeline`). Nothing here is fixed. Every entry has a
program that shows the error, what the JVM does with it, what is printed today, what should be printed, where the cause is in the
code, and a proposed fix. The folder is no module and no Gradle project: nothing builds it, and `lab.py` does not take it for a
part of the plugin.

| Where | What is there |
|---|---|
| this file | the list of all entries, the order in which to fix them, and what several entries share |
| `entries/` | one file for each entry. Start from the [list](#the-entries) |
| `programs/` | the programs, one folder for each entry |
| [`patches/`](patches/README.md) | six patches with fixes that were tried |
| `tools/` | scripts that run a program with the JVM, with options of the compiler, or next to a library |

Paths in the entries begin in this folder.

There are 105 entries: 49 false claims that are proved (F01 to F49), 39 crashes and internal errors (C01 to C39), 12 true
programs that are rejected (R01 to R12), 3 clauses that are accepted and never checked (I01 to I03), and 2 data races that are
accepted (D01, D02).

Every entry also says what the Viper backend (`korrekt-viper`) does with the same program. That backend must not have these
errors. Where it has one, the entry says so in bold, and the list is here:

| Entry | What the Viper backend has too |
|---|---|
| [F45](entries/F45.md) | **a false claim is proved**: Java code calls what is `internal` in the core. With `boundary=total` the translator refuses every Java file of the module. It cannot see Java code of another module, nor a Java file that only the Java compiler gets. Without `boundary=total` the Java files of the module are accepted as well; then korrekt promises nothing about them |
| [D02](entries/D02.md) | **a data race is accepted**, in two forms: a module without a core that is checked with `check=users` (no translator runs there, and so no guard of one), and a Java file that only the Java compiler gets. The programs of the entry, whose Java files belong to the module of the core, are refused with `boundary=total` |
| [C38](entries/C38.md) | a `timeout` that is no number ends with an exception, and one that is not above 0 is taken (a shared stage) |
| [F02](entries/F02.md) | a range test whose upper bound the JVM never evaluates is checked as if it were evaluated: a true program is rejected (`true-but-rejected.kt`) |
| [R05](entries/R05.md) | a measure with an `if` inside of a calculation is the one of the last branch: a true program is rejected (`in-a-calculation.kt`). An `if` that is the whole measure is right |
| [R06](entries/R06.md) | a loop condition that changes a variable is refused, and the program is true. The message is its own and says what to change |
| [R09](entries/R09.md) | `error(…)` as one part of a loop condition is refused with a message about contract clauses (`refused-error-in-a-part.kt`). A condition that is `error(…)` is right |

F45 has the only programs of this folder with a false claim that the Viper backend proves: the Java code that makes the claim
false is not among the files that it is given. D02 is no false claim of the core, and it breaks what every proof of the core
relies on. No program of this folder ends with an internal error in that backend, and only C38 with an exception.

It also refuses true programs that the Lean backend proves today, each with a message and on purpose: a function with a
`contract { }` of Kotlin, whatever the contract says (`right-clause.kt` of F37, `right.kt` of F48); a function value that
uses a property of a local `var` (F43, `right-assigned-before.kt`); a call that lends an object in code that no run reaches
(F29, `right-unreached.kt`); code and shapes of a class that it does not translate (`right-harmless` of F03, F10 to F13, F31,
F32 and F33, and `right-constant.kt` of F04); and every Java file of the module with `boundary=total` (the `right` folders of
F45, F46 and F47). One true program is rejected by both backends for a reason that was not examined
(`C35-check-first-in-a-loop-condition/rejected-call-in-condition.kt`; see "Suspicious, not shown to be wrong").

The Viper backend is not part of commit `9aac3f1`. Places in its sources are named by file and function, without line numbers;
the files are those of `korrekt-viper/korrekt-viper-translator` and `korrekt-viper/korrekt-viper-checker`. Every program of this
folder was run with it, and the entries say what was printed.

**Line numbers** in this document are those of commit `9aac3f1` ("Fetch Lean when the machine has none"). Every line number
comes with the name of its function, so that it can be found in a later state. Paths of sources are below
`korrekt-gradle/tooling/`; the sources of a module are in `src/main/kotlin/` of it. `Functions.kt`, `LeanModel.kt`, `Names.kt` and
`LeanTranslator.kt` without a module are those of `korrekt-lean/korrekt-lean-translator`.

**How sure** each cause is, is written in the entry ("How I know"). "Read" means the code was read; "`Gen.lean`" means the
generated Lean text of the program was read; "tried in a copy" means the proposed change was applied to a copy of the sources
and the programs were run again. The changes that were tried are in `patches/trial.patch`, `patches/further-trials.patch`,
`patches/more-trials.patch`, `patches/last-trials.patch`, `patches/fifth-trials.patch` and `patches/sixth-trials.patch`; see
[the patches that were tried](patches/README.md). Four changes were tried and are in no patch; their lines are in the entries: the one of F45,
with which the samples of the repository are refused and tests fail, and those of C39, R11 and R12. An entry without such a
sentence has a proposal that nobody ran.

## How to run a program

From the root of the repository, with a JDK and Lean as the skill `korrekt-develop` describes
(`.claude/skills/korrekt-develop/SKILL.md`; `lab.py` finds them through `JAVA_HOME` and `LEAN_HOME`, or through mise):

```sh
# one file
python3 -B .claude/skills/korrekt-develop/scripts/lab.py prove korrekt-gradle/tooling/known-bugs/programs/F01-for-lower-bound/wrong.kt -n kb_F01_wrong

# a folder is one program of several files (Kotlin and Java); -p names the package that is the core
python3 -B .claude/skills/korrekt-develop/scripts/lab.py prove korrekt-gradle/tooling/known-bugs/programs/F05-companion-value-name/wrong -p kb.f05 -n kb_F05_wrong

# the same with the Viper backend, in a checkout that has korrekt-gradle/tooling/korrekt-viper
python3 -B .claude/skills/korrekt-develop/scripts/lab.py prove korrekt-gradle/tooling/known-bugs/programs/F01-for-lower-bound/wrong.kt translator=viper -n kb_F01_wrong_viper
```

`-n NAME` is the folder of the results, `korrekt-gradle/build/lab/out/NAME/`; give every run its own. The generated Lean text is
`korrekt-gradle/build/lab/out/NAME/lean/Gen.lean`. The first run builds the plugin.

A run prints either `N functions proved (N automatically, 0 by hand)` and the functions, or errors of the form
`FILE:LINE:COLUMN: error: [korrekt] …`:

| Printed | Meaning |
|---|---|
| `cannot prove in f: CHECK` | the function `f` is unproved for that check (`ensures of f`, `invariant`, `overflow`, `null check`, `obligation` for the measure, …) |
| `outside the strict core: MESSAGE` | the program is refused |
| `internal error: the generated Lean does not check: …` at `Gen.lean:LINE` | the translator wrote Lean text that Lean refuses |
| `exception: …` with a stack | the compiler plugin crashed |

A run that prints errors does not list what it proved. Where this document says "`f` is proved" next to an error for another
function of the same file, the run printed no error for `f`.

The packages of the programs are `kb.` and the id in small letters (`kb.f05`). The first comment of every file says what the JVM
does. A file named `wrong…` has a false claim, a file named `right…` is its true twin and has to be proved (or stay proved)
after a fix; `program.kt` is the program of an entry that is no false claim. A function whose name ends in `Wrong` has a false
claim that must stay unproved. Files with other names are described in their entry.

Five things are needed for a few programs, and their entries say so:

- **A folder** is run with `-p PACKAGE`, as above.
- **`boundary=total`** (D01, D02, F45, F46, F47) is an option of korrekt and goes behind the program: `… prove FOLDER
  boundary=total -p kb.d01 -n NAME`. `lab.py` sets it for a sample of the repository only (`lab.py prove order-book`), and
  not for a file or a folder; the Gradle plugin does, unless a build says otherwise (`korrekt-gradle-plugin`,
  `KorrektPlugin.kt`, line 73). Every other option of korrekt goes there too (C38: `timeout=abc`). With `boundary=total` the
  Viper backend refuses every folder that has a Java file, at `FILE.java:1:1`, and the `right` folders of F45, F46 and F47 have
  one: their entries say what it does without the option too.
- **A library next to the core** (F44). `tools/library.py prove FOLDER -p PACKAGE` compiles `FOLDER/lib/*.kt` first, without
  korrekt and with the options for the compiler that `FOLDER/lib.args` has, and then `FOLDER/core/*.kt` as the core, with the
  classes of the library behind korrekt's and Kotlin's on the class path. `tools/library.py jvm FOLDER -p PACKAGE 'EXPR'` prints
  what the JVM says. The entry has the commands.
- **Two compilations at the same time** (F49). `tools/race.py FIRST.kt SECOND.kt N` compiles two files N times at the same
  time, both with one work directory, and says how often the first was reported as proved. Its options are environment
  variables, described at the top of the file.
- **An option of the Kotlin compiler** (F41: `-jvm-target 11`; F42: `-Xno-param-assertions`). `lab.py` always compiles for the
  JVM target 17 and hands the compiler no option. `tools/prove.py` is `lab.py prove` with options for the compiler in front;
  everything behind them is an argument of `lab.py prove`:

```sh
python3 -B korrekt-gradle/tooling/known-bugs/tools/prove.py --kotlinc '-jvm-target 11' korrekt-gradle/tooling/known-bugs/programs/F41-sealed-below-jvm-17/wrong -p kb.f41 -n kb_F41_wrong
```

A file named `crash….kt`, or a folder with that name, belongs to an entry about a false claim and ends with an internal error or
an exception today. A name that begins with `rejected`, `reported`, `refused` or `proved` says what is printed for the program
today (`proved.kt`, `refused/`, `refused-in-code.kt`, `rejected-call-in-condition.kt`).

## How to see what the JVM does

`tools/jvm.py` compiles a file or a folder without the korrekt plugin and prints the value of Kotlin expressions, or the
exception that they throw:

```sh
python3 -B korrekt-gradle/tooling/known-bugs/tools/jvm.py korrekt-gradle/tooling/known-bugs/programs/F01-for-lower-bound/wrong.kt 'rounds()'
# JVM  rounds()  =  10

python3 -B korrekt-gradle/tooling/known-bugs/tools/jvm.py korrekt-gradle/tooling/known-bugs/programs/F05-companion-value-name/wrong -p kb.f05 'limit()' 'below(200)'
```

It uses `lab.py` of the repository it is in, and writes below `korrekt-gradle/build/lab` only. Every expression runs in a JVM
of its own.

The classes of the program stand in front of korrekt's and Kotlin's on the class path, as they do in a build, so a class of
the program with the name of a class of a library is the one that runs (F35, D01). Java files of a folder are compiled with
`javac` against the Kotlin classes. `--kotlinc 'OPTIONS'` in front of the program hands options to the Kotlin compiler (F41,
F42):

```sh
python3 -B korrekt-gradle/tooling/known-bugs/tools/jvm.py --kotlinc '-Xno-param-assertions' korrekt-gradle/tooling/known-bugs/programs/F42-no-param-assertions/wrong -p kb.f42 'other.Caller.isNull()'
# JVM  other.Caller.isNull()  =  true
```

`--korrekt 'KEY=VALUE …'` in front of the program compiles it with the korrekt plugin and these options of it. The classes are
then those that a build with korrekt makes, with the `try` that the plugin writes around every call of a function value; the
program has to be accepted by korrekt for that, and what korrekt prints is not shown (F45 to F47):

```sh
python3 -B korrekt-gradle/tooling/known-bugs/tools/jvm.py --korrekt 'boundary=total' korrekt-gradle/tooling/known-bugs/programs/F47-trusted-function-returns-null/right -p kb.f47 'app.Main.boxed()' 'app.Main.maybe()'
# JVM  app.Main.boxed()  =  throws korrekt.BrokenPromise: a @Trusted function, called by verified code, threw java.lang.NullPointerException …
# JVM  app.Main.maybe()  =  2
```

## The entries

Kinds: **false** = a false claim is proved; **crash** = an exception, or an internal error, on a valid program; **rejected** = a
true program is rejected; **ignored** = a clause that is accepted and never checked; **race** = a data race that is accepted.

"Viper" says what the Viper backend does with the program of the entry: *refuses* (with a message), *right* (it proves the true
claims and rejects the false ones), or **has it**.

### False claims that are proved

| Id | What is wrong | Where the cause is | How sure | Viper |
|---|---|---|---|---|
| [F01](entries/F01.md) | the lower bound of a `for` loop is read after the upper bound was computed | `Functions.kt`, `forLoop`, lines 811 to 813 | sure, fix tried | right |
| [F02](entries/F02.md) | a range test evaluates its parts in another order than Kotlin, and always evaluates the upper bound | `Functions.kt`, `cond`, line 500 | sure, fix tried | refuses; **rejects a true program** as the Lean backend does |
| [F03](entries/F03.md) | all constants of an enum class that is a case of a sealed hierarchy are one value | `LeanModel.kt`, `emitTypes`, from line 143; `korrekt-frontend`, `Core.kt`, `checkClass` | sure, fix tried | refuses |
| [F04](entries/F04.md) | the argument that a case passes to the constructor of its sealed parent is never looked at | no stage reads an `IrDelegatingConstructorCall`; `Core.kt`, `checkClass`, line 156 accepts the class | sure, fix tried | refuses |
| [F05](entries/F05.md) | any property with `Companion` and `_VALUE` in its name is a limit of `Int` or `Long` | `Functions.kt`, `literal`, lines 571 to 574 | sure, fix tried | refuses |
| [F06](entries/F06.md) | any function named `compareTo` is the comparison of two numbers | `Functions.kt`, `comparison`, lines 528 and 530 | sure, fix tried | right |
| [F07](entries/F07.md) | any function named `contains` on a range is the range test | `Functions.kt`, `range`, lines 540 to 542 | sure, fix tried | refuses |
| [F08](entries/F08.md) | any function named `invoke` whose first argument is a function is the call of that function | `korrekt-frontend`, `Expander.kt`, `IrCall.isInvoke`, line 47 | sure, fix tried | refuses |
| [F09](entries/F09.md) | an object named `kotlin` gives its members the names of Kotlin's library | `korrekt-frontend`, `Core.kt`, `IrCall.fq`, line 28, and every comparison with it | sure, fix tried | refuses |
| [F10](entries/F10.md) | the `init` block of an object is never checked | `Functions.kt`, `construct`, line 161, is the only check; `raw`, line 604 | sure, fix tried | refuses |
| [F11](entries/F11.md) | the `init` block of an enum class is never checked | the same; `Core.kt`, `checkClass`, line 155 | sure, fix tried | refuses |
| [F12](entries/F12.md) | the value of a property in the body of an enum class is never looked at | `Core.kt`, `checkClass`, line 136 | sure, fix tried | refuses |
| [F13](entries/F13.md) | the code behind `by` is never looked at | `Core.kt`, `checkClass`, line 133 | sure, fix tried | refuses |
| [F14](entries/F14.md) | `null!!` as a value passes without a null check | `Functions.kt`, `call`, line 680, and `coerce`, line 583 | sure, fix tried | right |
| [F15](entries/F15.md) | a bound of a `for` loop that reads a variable and changes it reads the new value | `Functions.kt`, `forLoop`, lines 811 and 812 | sure, fix tried | right |
| [F16](entries/F16.md) | `repeat` of a Java class named `kotlin` is Kotlin's `repeat` | `Expander.kt`, `scopeFunctions`, line 31, and `Work.visitCall`, line 281 | sure, fix tried | refuses |
| [F17](entries/F17.md) | `until` of a Java class `kotlin.ranges` is Kotlin's `until` in a `for` loop | `Functions.kt`, `forLoop`, line 807 | sure, fix tried | refuses |
| [F18](entries/F18.md) | `contains` of a Java class `kotlin.ranges` is the range test | `Functions.kt`, `range`, lines 540 to 542 | sure, fix tried | refuses |
| [F19](entries/F19.md) | `less` of a Java class `kotlin.internal.ir` is the comparison `<` | `Functions.kt`, `comparison`, line 528 | sure, fix tried | refuses |
| [F20](entries/F20-F27.md) | a static method of a class that is only named `kotlin.Int` or `kotlin.Long` is arithmetic | `Functions.kt`, `call`, lines 662 to 666 | sure, fix tried | refuses |
| [F21](entries/F20-F27.md) | `not` of a class that is only named `kotlin.Boolean` is `!` | `Functions.kt`, `cond`, line 498 | sure, fix tried | refuses |
| [F22](entries/F20-F27.md) | `EQEQ` of a Java class `kotlin.internal.ir` is `==` | `Functions.kt`, `cond`, line 501 | sure, fix tried | refuses |
| [F23](entries/F20-F27.md) | `toLong` of a class that is only named `kotlin.Int` makes a literal | `Functions.kt`, `literal`, line 570 | sure, fix tried | refuses |
| [F24](entries/F20-F27.md) | `CHECK_NOT_NULL` of a Java class `kotlin.internal.ir` is `!!` | `Functions.kt`, `call`, line 680 | sure, fix tried | refuses |
| [F25](entries/F20-F27.md) | `check` of a Java class `kotlin` is Kotlin's `check` | `Functions.kt`, `stmt`, line 356 | sure, fix tried | refuses |
| [F26](entries/F20-F27.md) | `require` of a Java class `kotlin` in an `init` block is Kotlin's `require` | `korrekt-frontend`, `Core.kt`, `requirements`, line 172 | sure, fix tried | refuses |
| [F27](entries/F20-F27.md) | `parallel` of a Java class `korrekt` is korrekt's `parallel` | `korrekt-frontend`, `Expander.kt`, `Work.visitCall`, line 277 | sure, fix tried | refuses |
| [F28](entries/F28.md) | a whole object that can change is read after the statement has changed it | `Functions.kt`, `raw`, line 603 | sure, fix tried | right |
| [F29](entries/F29.md) | a call in an initial value of a property loses what it changes in an object that it is lent | `Functions.kt`, `initialise`, lines 641 to 648; `call`, lines 707 and 713 | sure, refusal tried | refuses (and refuses a valid program that the Lean backend proves: see the entry) |
| [F30](entries/F30.md) | an initial value of a property that reads a variable and changes it behind the read | `Functions.kt`, `initialise`, line 645 | sure, fix tried | right |
| [F31](entries/F31.md) | a class with a `var` as a case of a sealed hierarchy is compared by what is in it | `korrekt-frontend`, `Core.kt`, `checkClass`, lines 146 and 159 | sure, refusal tried | refuses |
| [F32](entries/F32.md) | a computed property that a case overrides is the body of the parent | `korrekt-frontend`, `Core.kt`, `isComputed`, line 69, and `checkClass` | sure, refusal tried | refuses |
| [F33](entries/F33.md) | an enum class that implements an interface from outside the core | `korrekt-frontend`, `Core.kt`, `checkClass`, line 164 | sure, refusal tried | refuses |
| [F34](entries/F34.md) | a Java class `kotlin.Unit` of the program is Kotlin's `Unit` | `Functions.kt`, `raw`, line 604; no stage asks whose class a type names | sure, fix tried | refuses |
| [F35](entries/F35.md) | a Java class of the program in a package of Kotlin's library that no source names | no stage reads the Java files of the module (`korrekt-frontend`, `Module.kt`, line 19) | sure of the cause; no fix tried | refuses |
| [F36](entries/F36.md) | a Java class with the name of the class that the compiler makes for a file of the core | the same | sure of the cause; no fix tried | refuses |
| [F37](entries/F37.md) | a cast that the compiler writes because of a `contract { }` has no check | `Functions.kt`, `raw`, line 617; in a clause `term`, line 945 | sure; the claim in a clause tried, the check in code not | refuses the contract |
| [F38](entries/F38.md) | `@Suppress` with the name of an error of the compiler | no stage reads the annotation | sure of the cause; no fix tried | refuses |
| [F39](entries/F39.md) | the name of an object from outside the core, as a statement, is nothing | `Functions.kt`, `stmt`, line 360 | sure, fix tried | refuses |
| [F40](entries/F40.md) | `@JvmName` on a function that takes a value class lets Java hand over any value | no stage reads the annotation | sure, refusal tried | refuses |
| [F41](entries/F41.md) | below JVM target 17, a Java class can be one more case of a sealed interface | no stage asks for the JVM target | sure of the cause; no fix tried | refuses |
| [F42](entries/F42.md) | with `-Xno-param-assertions`, Java can hand over `null` where the type has none | no stage asks for the options of the compiler | sure of the cause; no fix tried | refuses |
| [F43](entries/F43.md) | a function value that uses a property of a local `var` reads the object of the moment it is written | `korrekt-frontend`, `Expander.kt`, `path` in `lift`, line 330 | sure, refusal tried | refuses |
| [F44](entries/F44.md) | a library of the build that declares a function in the package `korrekt` or `kotlin` | `korrekt-frontend`, `Expander.kt`, `Work.visitCall`, lines 277 and 281 | sure, fix tried | refuses |
| [F45](entries/F45.md) | Java calls what is `internal`: a function, a setter, a constructor, the members of a class | `korrekt-subset`, `Checks.kt`, `Boundary.exposed`, line 79 | sure; refusal tried (it refuses the samples, and 25 tests fail); needs a decision | **has it** for Java code that is not in the module; refuses the Java files of the module with `boundary=total` |
| [F46](entries/F46.md) | a `var` with `@JvmField` is a public field | no stage reads the annotation (`korrekt-subset`, `Checks.kt`, `Boundary.check`, line 124, asks for the setter) | sure, refusal tried | refuses |
| [F47](entries/F47.md) | a `@Trusted` function from Java returns `null` where the type has none | `korrekt-subset`, `Checks.kt`, `Boundary.check`, line 96 (lines 109 to 111 for a constructor); `korrekt-compiler-plugin`, `Finish.kt`, `CatchBrokenPromises`, line 46 | sure, refusal tried | refuses |
| [F48](entries/F48.md) | `x!!` and `x ?: …` behind a `contract { }` that is not true have the type `Nothing`, and a value | `Functions.kt`: `call`, line 680; `valueOf`, line 485; `returning`, line 382; `term`, line 969 | sure, fix tried | refuses the contract |
| [F49](entries/F49.md) | two compilations with one work directory: one program is reported as proved with the text of the other, and the verdict is stored | `korrekt-lean-checker`, `LeanChecker.kt`, `Verifier.run`, line 48, and `prove`, line 59 | sure, fix tried | right |

### Crashes and internal errors

Every program of these entries is valid Kotlin of the core subset, or outside of it in a way that has to be answered with a message.
The Lean backend ends with `internal error: the generated Lean does not check: …` (the translator wrote Lean that Lean refuses)
or with an exception. None of them proves anything false. Each entry says how far its cause was verified.

A fix of one of these must not turn it into a false claim. Where an entry has a file with a false claim next to the true one
(`…Wrong` in a function name, or a file `wrong….kt`), that claim has to stay unproved after the fix.

| Id | What is wrong | Where the cause is | How sure | Viper |
|---|---|---|---|---|
| [C01](entries/C01.md) | a program without a `package` line | `LeanModel.kt`, `name`, line 23 | sure, fix tried | right |
| [C02](entries/C02.md) | an enum class without entries | `LeanModel.kt`, `emitTypes`, lines 140 and 141 | sure, fix tried | refuses |
| [C03](entries/C03.md) | an `init` block in a sealed class | `Functions.kt`, `contract`, line 1065; `LeanModel.kt`, `emitInvariant`, line 80 | sure, fix tried | refuses |
| [C04](entries/C04.md) | a property of a sealed parent that is read | `Functions.kt`, `call`, lines 693 and 694, and `fieldsOf`, line 727 | sure, fix tried | refuses |
| [C05](entries/C05-C08.md) | a property named `mk` | `Names.kt`, `lid`, and `reserved`, line 16 | sure | right |
| [C06](entries/C05-C08.md) | two names that become one Lean name | `Names.kt`, `lid`, line 11 | sure | right |
| [C07](entries/C05-C08.md) | names that begin with a digit | `Names.kt`, `lid`, line 11 | sure | right |
| [C08](entries/C05-C08.md) | a function of a class named like one of its properties | `LeanModel.kt`, `name`, line 23 | sure | right |
| [C09](entries/C09.md) | a measure that is a literal, or whose last branch is one | `Functions.kt`, `measure`, line 1023 | sure, fix tried | right |
| [C10](entries/C10.md) | a recursive function without parameters | `Functions.kt`, `finish`, lines 1097, 1112 to 1116 and 1121 | sure, fix tried; one shape stays open | right |
| [C11](entries/C11.md) | `null == null` | `Functions.kt`, `equality`, lines 550 to 553 | sure, fix tried | right |
| [C12](entries/C12.md) | a needless `!!` in a clause; a nullable number as a measure | `Functions.kt`, `term`, line 969; `measure`, line 1022 | sure, fix tried | right, refuses |
| [C13](entries/C13.md) | `null` as one of the values of an `if` that `!!` stands behind | `Functions.kt`, `call`, line 680 | sure, fix tried | right |
| [C14](entries/C14.md) | a safe call compared with `null`, or with `?:` behind it, in a clause | `Functions.kt`, `term`, lines 940 and 942; `prop`, line 894 | sure, fix tried | right |
| [C15](entries/C15.md) | the same case twice in a `when` | `Functions.kt`, `branches`, lines 445 to 450 | sure, fix tried | right |
| [C16](entries/C16.md) | a recursive call behind a narrowed local, or in a loop | `Functions.kt`, `stmt`, line 287, for the local; Lean's loop for the other | sure and fix tried for the local; not found for the loop | right |
| [C17](entries/C17.md) | a `for` loop with a `Long` bound | `Functions.kt`, `forLoop`, line 807 | sure, fix tried | refuses |
| [C18](entries/C18.md) | a function that ends with a `while (true)` that only `return` leaves | `Functions.kt`, `withReturns`, line 783 | sure, fix tried in two forms (the first breaks `repeat` with a `return`) | right |
| [C19](entries/C19-C20.md) | a loop condition that changes an object | `Functions.kt`, `loopHeader`, line 792 | sure, fix tried | refuses |
| [C20](entries/C19-C20.md) | the value of a call that changes its argument | `Functions.kt`, `transparent`, line 1075 | sure, fix tried | right |
| [C21](entries/C21.md) | `for (…) ;` | `Functions.kt`, `forLoop`, line 810 | sure, fix tried | right |
| [C22](entries/C22.md) | `entries` of an enum class | `korrekt-ownership`, `FlowChecker.kt`, `call`, line 453 | sure, fix tried | refuses |
| [C23](entries/C23.md) | a core without any function | `korrekt-lean/korrekt-lean-checker`, `LeanChecker.kt`, `Verifier.prove`, lines 98 and 100 | sure, fix tried | right |
| [C24](entries/C24.md) | the variable of a `for` loop declared as `Int?` | `Functions.kt`, `forLoop`, lines 809 to 818 | fairly sure, refusal tried | right |
| [C25](entries/C25.md) | an `init` condition that cannot be said in a clause, in a class whose invariant is written late | `LeanTranslator.kt`, `problem`, line 61 | sure, fix tried | right |
| [C26](entries/C26.md) | the invariant of a type that contains itself | `LeanModel.kt`, `emitInvariant`, lines 98 to 106, and lines 115 and 116 | sure; fix tried for one of two shapes | right |
| [C27](entries/C27.md) | a case with a property whose type is an object | `LeanModel.kt`, `emitTypes`, line 170 | sure, fix tried | right |
| [C28](entries/C28.md) | `!!` on a value that is always null, where a value without null is wanted or the value is used | `Functions.kt`, `call`, line 680, and `coerce`, lines 583 and 585 | sure, fix tried in two forms (the first breaks `x!!.v`) | right |
| [C29](entries/C29.md) | a class whose only property is the next object of its own class | `LeanModel.kt`, `emitTypes`, line 191 | sure, fix tried | right |
| [C30](entries/C30.md) | `f::invoke` | `Functions.kt`, `call`, line 703, and `invoke`, line 144 | sure, fix tried (`f::invoke::invoke` needs the fix of C34 too) | right |
| [C31](entries/C31.md) | a function value of another type as an argument in a clause | `Functions.kt`, `terms`, line 933: the rule of `coerce`, line 582, is not asked there | sure; one line, tried | refuses |
| [C32](entries/C32.md) | a class, an object made in place, or a property with `by` inside of a function | `korrekt-frontend`, `Expander.kt`, `work`, lines 76 and 77, and `bind`, line 197: `named` runs before the parents are set | sure, refusal tried | refuses |
| [C33](entries/C33.md) | a variable of a class with an `init` check that is declared in a nested block, and a loop behind the block | `Functions.kt`: the list `mutable` (line 48) is cut only by `body`, line 267, and at loops; nine places open a block, or translate on trial, without cutting it | sure for nine places; fix tried; that there is no tenth was not shown | right |
| [C34](entries/C34.md) | a quote in the text of a message: a function type that names its parameter, a function or a variable with `"` in its name | `Functions.kt`, `loc`, line 60 | sure, fix tried | right |
| [C35](entries/C35.md) | a `while` loop whose condition creates an object of a class with an `init` check | `Functions.kt`, `loop`, line 753 | sure, fix tried | right |
| [C36](entries/C36.md) | a lambda in the initial value of a property that uses a property which has no value yet | `Functions.kt`, `ownField`, line 724 | sure, message tried | refuses |
| [C37](entries/C37.md) | a `val` whose value never returns (`error(…)`, `throw …`) and that is never read | `Functions.kt`, `call`, line 681, and `raw`, line 631; `stmt`, lines 280 and 287 | sure, fix tried | right; refuses a `val` of the type `Nothing` |
| [C38](entries/C38.md) | a `timeout` that is no number, or not above 0 | `korrekt-pipeline`, `Settings.kt`, line 25 | sure, fix tried | **has it** |
| [C39](entries/C39.md) | a property from outside the core that belongs to no class: an extension property, a property of a file | `Functions.kt`, `call`, line 686 | sure, fix tried | refuses |

### True programs that are rejected

The programs of these entries do on the JVM what their contracts say, and the Lean backend does not prove them, for a reason that is
an error of the translation or of the proof search, and not a contract that says too little. Nothing false is proved. The Viper
backend refuses the program of R06 as well, with another message, and it has one form of R05 (an `if` inside of a calculation)
and one of R09 (`error(…)` as one part of a loop condition). It proves the true programs of all the others.

| Id | What is wrong | Where the cause is | How sure | Viper |
|---|---|---|---|---|
| [R01](entries/R01.md) | an `if` whose first branch throws is `False` as a claim | `Functions.kt`, `cases`, line 908 | sure, fix tried | right |
| [R02](entries/R02.md) | `return` in the condition of a loop | `Functions.kt`, `contains`, line 774; `loopHeader`, line 792 | sure, fix tried | right |
| [R03](entries/R03.md) | "no case to start from", decided by a part of a name | `LeanModel.kt`, `emitTypes`, lines 149 and 175 | sure, fix tried | right |
| [R04](entries/R04.md) | a sealed hierarchy with one case | `LeanModel.kt`, `emitTypes`, lines 146 and 153 | found by trying; fix tried | right |
| [R05](entries/R05.md) | a measure with `if` or `when` is its last branch | `Functions.kt`, `measure`, line 1023 | sure, refusal tried | right for an `if` that is the whole measure; **has the form with an `if` in a calculation** |
| [R06](entries/R06.md) | a loop condition that changes a variable is refused with a message about clauses | `Functions.kt`, `loopHeader`, line 792, and `block`, line 918 | sure | **refuses it too**, with a message that says what to change |
| [R07](entries/R07.md) | a block with a value where `Unit` is wanted is refused with a message about `as` casts | `Functions.kt`, `raw`, line 618 | sure | right |
| [R08](entries/R08.md) | a function with one expression that makes two objects of a class whose initial value has two ways | `Functions.kt`, `cases`, line 910, with `term`, line 953, and `block`, line 919 | sure, fix tried | right |
| [R09](entries/R09.md) | a `while` loop whose condition is, or contains, an expression of the type `Nothing` is refused with a message about clauses | `Functions.kt`, `loopHeader`, line 792, and `term`, line 1017 | sure, fix tried | right for a condition of that type; **has the form with `error(…)` as a part of the condition** |
| [R10](entries/R10.md) | a bound of a `for` loop that has the type `Nothing` is refused with a message about the form of the loop | `Functions.kt`, `forLoop`, line 807 | sure, fix tried | right |
| [R11](entries/R11.md) | a proof step that may fail ends the proof when the simplifier of Lean goes round in circles | `korrekt-lean`, `Korrekt/Rt.lean`, `kt_maybe`, line 390 | sure, fix tried | right |
| [R12](entries/R12.md) | a function that is lent an object for changing and changes nothing, where the class contains itself | `Functions.kt`, `unchanged`, lines 768 to 770; `LeanModel.kt`, `emitTypes`, from line 189 | sure, fix tried | right |

### Clauses that are accepted and never checked

A clause that the program contains and that nothing reads is not a false claim that is proved: the result says
`N functions proved`, and the functions do what the clauses that were read say. But whoever wrote the clause believes that it
was checked. All three are closed by a refusal with a message.

| Id | What is wrong | Where the cause is | How sure | Viper |
|---|---|---|---|---|
| [I01](entries/I01.md) | `requires` and `ensures` in a loop | `Functions.kt`, `loopHeader`, lines 787 and 789 | sure, fix tried | refuses |
| [I02](entries/I02.md) | `invariant` at the start of a function | `Functions.kt`, `contract`, lines 1066 to 1068 | sure, fix tried | refuses |
| [I03](entries/I03.md) | a second `decreases` | `Functions.kt`, `loopHeader`, line 789; `contract`, line 1068 | sure, fix tried | refuses |

### Data races that are accepted

With `boundary=total` korrekt promises more than proofs: code of the module outside of the core keeps every object of the core
that can change to one thread, or in a `Guarded` (`korrekt-threads`, `Outside.kt` and `Portable.kt`). The two entries here
have programs that this check accepts and in which two threads change one object at the same time. No claim of the core is false in
them when one thread runs it; what fails is what the proofs rely on. They are in the document because the promise is korrekt's,
and because the check is a stage that every backend shares.

The programs count one counter up from two threads, one million times each, so a run without a race returns 2000000. The
numbers of the runs with a race differ from run to run.

| Id | What is wrong | Where the cause is | How sure | Viper |
|---|---|---|---|---|
| [D01](entries/D01.md) | a Java class `korrekt.Guarded` of the program is korrekt's `Guarded` | `korrekt-frontend`, `Facts.kt`, `trouble`, line 104; `korrekt-threads`, `Outside.kt`, `inside`, line 42 | sure; no fix tried | refuses |
| [D02](entries/D02.md) | Java code of the program can reach an object of the core, and the check of threads reads no Java file | `korrekt-threads`, `Outside.kt`, `OutsideCheck.run`, line 37; no stage reads the Java files of the module (`korrekt-frontend`, `Module.kt`, line 19) | sure; no fix tried; needs a decision | refuses the Java files of the module with `boundary=total`; **has two other forms** |

## The order in which to fix them

1. **The guard for names (F09; closes F08, F16 to F27 with it, and F34 with its second half).** One function that refuses,
   before anything is expanded or translated, every call whose full name begins with `kotlin.` or `korrekt.` and whose
   declaration is not one of that library. It is the largest group (fourteen entries), it is in a shared stage, and after it a
   full name can be believed. The second half of the same function does this for names that are not called (types,
   supertypes, constructors, objects, annotations, references), and closes F34. The Viper backend has this function
   (`libraryNamesAreReal`, in `Library.kt` of its translator); it belongs in `korrekt-frontend`, called once for every backend.
   Both halves were tried. **F44** is a third question of the same function: is the declaration in the place of the class
   path where the library of its package is? Without it a library of the build that declares `korrekt.parallel` passes the
   guard. Tried in the fifth patch.
2. **What the module is made of (D02, D01, F35, F36, F41, F42).** These six need one thing first that no stage has today:
   the Java files that the compiler was given and the options of the compiler, in `korrekt.frontend.Module`. The Viper
   translator gets them with a registrar of its own (`Compilation.kt`); moving that into the plugin is the first step. F35,
   F36, D01, F41 and F42 are then a few lines each, and the Viper translator has each of them. **D02** needs a decision first (the
   entry gives the options), because a rule over the Kotlin code cannot close it, and every proof relies on what it breaks.
   The Viper translator has the first option, a refusal of every Java file of the module with `boundary=total`; two forms of
   D02 stay open with it. Nothing of this step was tried with the Lean backend.
3. **Names compared in part (F05, F06, F07).** Three lines in `literal`, `comparison` and `range` that look at a part of a name.
   The guard does not close them: the declarations are the program's own, with names of their own. Small. The line of F06 also
   rejects a true program today (`F06-compareTo-name/right.kt`) and refuses another (`right-on-class.kt`).
4. **Parts that are evaluated in the wrong order, and reads that are taken late (F01, F15, F28, F30; F29).** One change of
   `forLoop` for F01 and F15: lower bound first, both inside `snapshots(range)`. Today the true twins are rejected, so this
   one also makes true programs provable. C17, C21 and C24 are three more lines of the same function, and F17 a fourth. F28
   and F30 are one line each (`raw`, `initialise`). All were tried. F29 is in the same code (`initialise`); its small fix is a
   refusal at two lines, which was tried, and its full fix is larger.
5. **`null!!` (F14), with C28 and C13.** F14 alone is one line in `call`, and was tried. That line leaves C28 (the same `!!`
   where a value without null is wanted), which needs a second change in `raw`; C13 is a third change at the line of F14. All
   three were tried together. The change for C28 has two forms, and the first breaks a program that is proved today (see
   the entry).
6. **The range test (F02).** A refusal in `range`.
7. **Code and shapes of a class that nobody translates (F03, F04, F10 to F13, F31, F32, F33).** Refusals in
   `Core.checkClass`. This needs a decision first, because the small fix rejects harmless programs (the `right-harmless`
   programs of F03, F10 to F13, F31, F32 and F33, and `F04-sealed-parent-argument/right-constant.kt`): refuse, or translate
   the code. The entries describe both. The fix of F04 closes C04; C02 and C03 are refusals in the same function. **R04 only
   together with F31:** the change for R04 in `patches/further-trials.patch` makes
   `F31-var-class-as-sealed-case/crash-single.kt`, which ends with an internal error today, a false claim that is proved.
8. **What the compiler believes, and what a statement runs (F37, F38, F39, F40, F48).** F39 is one line and F40 a refusal
   that needs nothing but the tree; both were tried. F38 is a copy of a function that the Viper translator has, into a shared
   stage. F37 (a check at every cast that the compiler writes) is in the Lean translator; its cost is time of the proofs,
   which has to be measured with the samples. F38 and the check of F37 in code were not tried; the claim of F37 for a cast in
   a clause was. F48 is the `contract { }` of F37 for `null`: the change for C28 (step 5) closes its `x!!` in code, and three
   small changes in the Lean translator the rest; all were tried. One refusal of a Kotlin `contract { }` in a core, in a
   shared stage, would close F37 and F48 for every backend; it needs the compiler's first tree. The Viper translator has this
   refusal (`onlyProofsAreBelieved` in its `Library.kt`).
9. **A function value and what it reads when (F43, C36).** One condition in `path` of the expander refuses a function value
   that uses a property of a local `var`; it was tried, and the Viper translator has the same refusal on its own side. It
   costs a true program that is proved today (`F43-function-value-over-a-var/right-assigned-before.kt`), so it needs a
   decision: the refusal, or function values that read their variables when they run. C36 is the same reading for a property
   of the object that is being made, and ends with an exception; its message was tried.
10. **What Java can do to a core (F46, F47, F45).** F46 and F47 are one rule each in the check of the boundary, and were
   tried. **F45 is the one false claim of this document that the Viper backend proves too**, for Java code that is not in the
   module of the core. Its fix refuses what the check recommends today (`internal`) and what every sample does, so it needs a
   decision first; the entry has three options. The first, the refusal, was tried: a few lines, the four samples are refused
   at 19 places, and 25 of the 182 tests fail.
11. **Two compilations with one work directory (F49).** Three lines in the Lean checker, which the checker of the Viper
   backend has; tried, and no decision is needed. It stands this late because one Gradle build never has two compilations
   with one directory; it can be done at any time.
12. **Clauses that nothing reads (I01, I02, I03).** Three refusals; a shared stage is the right place.
13. **True programs that are rejected (R01 to R12).** R01 is one line, R03 two. R08 is one change in `cases`. R05 needs a
   decision: refuse, or build the measure from the branches, as the Viper translator does for an `if` that is the whole
   measure. R06 and R07 are messages that say the wrong thing, and need a decision about what to support; the Viper
   translator refuses R06 with a message of its own and translates R07. R09 is a flag and one line in the Lean translator,
   and R10 one line; both were tried. A narrower change for R09, one line, leaves a loop condition with `error(…)` as one of
   its parts refused; the Viper backend has that narrow line and nothing more, and so has this form of R09. R09 needs no
   other entry (its programs have a measure that is no literal; with `decreases { 0 }` they would need C09). The change for
   R10 also takes back a refusal that the second patch adds (`R10-nothing-as-lower-bound/proved-upper-bound.kt`). R11 is one
   line of the Lean runtime, and R12 one line in `unchanged` and a lemma for each class that contains itself; both were
   tried, and neither needs a decision. The runtime is part of the key of every stored verdict, so a build proves everything
   once more after R11.
14. **The internal errors (C01 to C39).** In any order, with these conditions. **C01 only after F06:** a program without a
   `package` line cannot be translated today, and that is what keeps a function named `less` in the root package from being read
   as the comparison `<` (`comparison`, line 528). `programs/C01-no-package-line/wrong-less.kt` is the program for it. **C09 and
   C10 together with R05:** the measure of `C09-measure-literal/program.kt` has branches. **C30 after the guard for `invoke`
   (F08),** and C34 with it for `f::invoke::invoke`. **C35 before, or together with, the change for R06:** that change takes
   a refusal away behind which the internal error of C35 stands (`C35-check-first-in-a-loop-condition/refused-var-in-condition.kt`).
   C31, C34 and C35 are one line each; C32 is a refusal in a shared stage; C33 is one small change at nine places, or a
   rebuild of one list (the entry says which). **C18 in `loop`, not in `withReturns`:** asked there, the question takes a
   `repeat` for a loop that never ends, and a function that is proved today is rejected. **C36 with F43** (step 9). C37 is a
   few lines in `raw`, `call` and `stmt`; C38 is two lines in a shared stage, and the Viper backend has it too; C39 is one
   line in `call`. The three were tried.
15. What is left without a fix: the loop of C16, the bare call of itself in C10, the hierarchy shape of C26, and C05 to C08
   (described, not tried).

False claims come first, in the order of how many programs they reach and how small the fix is; step 2 stands where it does
because one change (the Java files and the options in `Module`) serves six entries, and because of D02. Within the false
claims, 1, 3, 4, 5, 6 and 11 need no decision and were tried (all but the full fix of F29); 2, 7, 8, 9 and 10 need a decision
or a measurement: for 9 whether the refusal is enough, for 10 what `internal` may mean at the boundary (F46 and F47 of that
step need none).

## Errors with one root cause

| Root cause | Entries | What closes them together |
|---|---|---|
| A full name is believed without asking where the declaration is | F08, F09, F16 to F27, F44 | the guard of F09, in a shared stage; for F44 its question about the place of the library on the class path |
| A part of a name, or the text of a type, is compared | F05, F06, F07, R03 | whole names (`literal`, `comparison`, `range`); types instead of their text (`emitTypes`) |
| A message that was written for another case | R06, R07, I03, `F06-compareTo-name/right-on-class.kt` | a message of its own at each place: `loop`, `raw` line 618, `loopHeader` and `contract`, `comparison` |
| Code of a class that no stage reads | F04, F10, F11, F12, F13; the class shapes F03, C02, C03, C04 | refusals in `Core.checkClass`, or a translation of that code (a decision) |
| Parts are evaluated in the order of the translator, and reads are taken late | F01, F15, F02 | `snapshots` and the order of Kotlin in `forLoop`; a refusal in `range` |
| `forLoop` takes the loop for the one shape it knows | F17, C17, C21, C24 | its tests: the type of the range, both bounds, the type of the variable, `body.getOrNull(1)` |
| `!!` hands on a value where there is none, or hands the type without null down to its argument | F14, C28, C13 | `raw`, line 630: one function for a `!!` that never has a value (F14, C28); `call`, line 680: the check behind an `if` (C13) |
| Clauses are collected, some kinds are read, the rest is dropped | I01, I02, I03 | one check "every clause was read" for a loop and for a function |
| A measure is the last value that `term` hands over, as text | R05, C09, C10 | `measure`, line 1023; `finish` |
| A branch of type `Nothing` makes a claim `False` | R01, and the exit fact of R02 | `cases`, line 908 |
| Kotlin names as Lean names | C01, C05, C06, C07, C08 | `lid` and `gid` in `Names.kt`, `name` in `LeanModel.kt` |
| `none` without a type in a clause or a comparison | C11, C14 | decide the comparison instead of writing it: `equality`; `prop`, line 894, and `cases` |
| A clause is made from code that changes something | C19, C20, R06 | no such clause when the code changes an object (the test has to look at the expression itself too); a refusal with its own message for a variable |
| Generated lemmas and proofs for types of a special shape | C26, C27, C29, R04, R12 | `emitInvariant`, `emitTypes` |
| A claim says "every part is equal" where the proof of a caller needs "the same object" | R12 | `unchanged`, line 768 |
| A step of a generated proof that may fail ends the proof | R11 | `kt_maybe`, `Rt.lean`, line 390 |
| A recursive definition in a shape that Lean cannot take | C16, and the bare call of itself in C10 | `stmt`, line 287, for the narrowed local; open for the loop and for the bare call |
| A stage outside a guard, or without a test of its input | C22, C23, C25, C39 | each its own line; C22 and C39 both take a getter for that of a property with an object in front of it |
| What the JVM loads or runs is decided outside of the Kotlin files: Java files of the module, the JVM target, options of the compiler | F35, F36, F41, F42, D01, D02 | the Java files and the options of the compiler in `korrekt.frontend.Module`, and rules over them in a shared stage; for D02 a rule about the Java files as such, after a decision |
| A full name is believed where nothing is called | F34, D01 | the second half of the guard of F09 (names in types, supertypes, constructors, objects, annotations, references) |
| What the compiler believes, or was told not to check | F37, F38, F40, F48 | a check at every cast that the compiler writes, in code and in clauses; for F48 the type `Nothing` at `!!` and `?:`; or one refusal of a Kotlin `contract { }` in a core (F37 and F48); refusals for `@Suppress` with the name of an error and for `@JvmName` with a value class |
| A whole object, or a read in an initial value, is taken late | F28, F30 (with F01, F15) | `snapshot` in `raw`, line 603; `snapshots` in `initialise` |
| The code of a class is translated inside of the function that creates the object, without what a function has | F29, F30, R08 | places for the parameters of the constructor (or the refusal of F29); `snapshots`; bindings of a clause that end with their part |
| Shapes of classes that `Core.checkClass` lets pass | F31, F32, F33 | refusals in `checkClass` (a decision, as for F03 and F10 to F13) |
| A statement that is taken for nothing | F39 | `stmt`, line 360 |
| The call of a function value is known by the name `invoke` | C30, and the further programs of F08 | the guard of F09 for the program's own functions; `core.lambdas` for the functions that the frontend lifts |
| A list of the translator that lives longer than the code it belongs to | C33, R08 | `scope` at the nine places of C33, or claims that know their block; `bound` and `beginning` put back in `cases`, line 910 |
| The expander asks a copy for names before the copy has its parents | C32 | a refusal before the expander |
| A rule that code has and clauses do not | C31 (two function types that Kotlin takes for one) | `sameFunction` asked in `terms`, line 933, too |
| Text of the program inside of a Lean string | C34, and `C30-reference-to-invoke/twice.kt` | `loc`, line 60: what `string` does |
| Two lines of a loop that Lean reads as one | C35 | a line `do` in `loop`, line 753 |
| A function value takes what it uses of an object where it is written, and the JVM reads it when the function runs | F43, C36 | the refusal in `path` of the expander (`Expander.kt`, line 330) and the message in `ownField` (line 724); or function values that read when they run |
| What Java can do and Kotlin cannot: call what is `internal`, assign a field, return `null` for a type without it | F45, F46, F47 (with F40 and F42) | rules in the check of the boundary (`Boundary.check`); for F45 both halves of `Boundary.exposed`, after a decision about `internal` |
| The type `Nothing` of an expression is not looked at | F48, C37, R09, R10 (with F14 and C28) | each its line: `never` for `!!`, `valueOf` and `returning` for `?:`, `term` (F48: `x!!` in a clause; R09: a part of a loop condition), `raw`, `call` and `stmt` (C37), `loopHeader`, `forLoop` |
| An option is read without a test of its value | C38 | `Settings.timeout`; the same question for a key that nobody reads (see "Suspicious") |
| A directory that two runs write, with a lock on something else | F49 | a lock that belongs to the work directory, as the checker of the Viper backend has |

## What was looked at and is no error

- **An object that a loop lends to a function which changes nothing.** `programs/no-error/lent-in-loop/program.kt` is true on the
  JVM and rejected (`unchanged parts of c`, `ensures of sum`, `invariant`, `overflow`). That is right: the loop hands the object
  to a function for changing, so after a round only the invariant is known about it, and the invariant says nothing about
  `c.n`. With `c.n == old(c.n)` in the invariant (`with-invariant.kt`) the Lean backend gives `2 functions proved`. Ran both.
- **A measure with branches (R05) proves nothing false.** The measure that is used is still a number that cannot go below 0 and
  that every call has to make smaller. By reading; no program found that says otherwise.
- **The `init` check of F26 inside the core.** A `Pos(-1)` that the core creates is still rejected; the claim is false only for
  objects from outside the core.
- **A range test whose parts change nothing**, and a plain variable in front of bounds that change something: the order of the
  Lean translator is that of the JVM (`F02-range-test-order/right-plain.kt`, and `f()`, `g()` of `jvm-order.kt`).
- **A needless `!!` in code** (`C12-needless-not-null/in-code.kt`), **a nullable object as a measure**
  (`C12-needless-not-null/object-measure.kt`) and **`?:` on a property in a clause**
  (`C14-safe-call-in-clause/elvis-plain.kt`): proved by both backends. Ran all three.
- **One `f!!(1)` in a clause, for a function value `f` that may be null** (`C12-needless-not-null/function-once.kt`): proved by
  both backends. Ran it. A second `f!!` in the same clause is not this case: it is the internal error of C12
  (`function-twice.kt`).
- **Harmless code of a class** (`right-harmless.kt` of F03 and F10 to F13) and **harmless shapes of classes** (`right-harmless`
  of F31, F32 and F33): proved today, and true. They are listed because the small fix refuses them.
- **An `ensures` that cannot be translated, in a function that returns from inside a loop.** The clause is used in two places
  for such a function, and the refusal could have been printed twice. It is printed once, by both backends
  (`programs/no-error/untranslatable-ensures-and-return-in-loop/program.kt`: `8:27 … this expression is not supported in a
  contract clause`). Ran it.
- **A hierarchy whose only case is an object** (`R04-hierarchy-with-one-case/object-case.kt`): proved by both backends, unlike
  a single case with a property. Ran it.
- **A check that is stricter than the JVM** proves nothing false. One such check rejects a true program and is written down
  for that reason: the upper bound of a range test that the JVM never evaluates (`F02-range-test-order/true-but-rejected.kt`).
- **Differences between two provers** that are no error of either: the Lean backend reports a failed claim once for every path
  through a function and prints a counterexample that it ran; a prover can find a proof that the other one does not find (a
  claim of a function about itself, a recursive function at a literal). Not run for this document.
- **`x?.v ?: -1` read as a number in a clause** is refused (`not a number`), and a label with a line separator in a name is
  handled the same way by both backends, on purpose. Not run for this document. (A local variable of the type `Nothing` is not
  in this list: the two backends differ there, and the Lean backend ends with an internal error or proves a false claim. See
  C37 and, for a `val n = x!!` of that type, F48.)
- **Checks that the translation adds, or that are stricter than the JVM**: sound by design. Not looked at for this document.
- **The programs of F41 and F42 without their option.** With the JVM target 17 the Java compiler refuses the Java class that
  wants to be a case, and without `-Xno-param-assertions` the function throws before its code runs: `1 functions proved` is right
  for both, with either backend. Ran both.
- **Kotlin code outside of the core that does what the Java code of D02 does**
  (`D02-java-class-that-holds-a-core-object/refused/` and `refused-guarded-in-kotlin/`): refused by the check of threads, as it
  has to be. And **code outside of the core that hands an object of the core to `println` and `listOf`, in one thread**
  (`refused-library/`): refused by that check too; it has no race, and the check is stricter than it would have to be. Ran the
  three.
- **A block with a `var` of a checked class that is a statement** (`C33-checked-variable-of-a-block-that-ended/proved.kt`),
  **two objects in a function with a body** (`R08-two-objects-in-one-expression/proved.kt`), **a function type that does not
  name its parameter** (`C34-quote-in-a-message/proved.kt`) and **an object with an `init` check that is made in the body of a
  loop** (`C35-check-first-in-a-loop-condition/proved.kt`): proved by both backends. Ran the four.
- **What is refused with a message where a neighbour crashes**: a function value of another type as an argument in code
  (`C31-function-of-another-type-in-clause/refused-in-code.kt`), a class inside of a function of which only the constructor
  is called, and a function inside of a function (`C32-declaration-inside-a-function/refused-no-member-called.kt`,
  `refused-local-function.kt`). The messages of the Lean backend for the last two name a class of the compiler (`IrClassImpl is
  outside the core subset`, `IrFunctionImpl …`). Ran the three.
- **`decreases` at the start of a lambda that does not run in a loop** (`programs/no-error/decreases-in-lambda/program.kt`):
  refused by both backends, `8:18 … an invariant belongs to a loop, but this lambda does not run in one`. The message speaks of
  an invariant where the clause is a `decreases`. Ran it.
- **A lambda in an invariant that uses an object through a `var`, and a lambda in a lambda**
  (`programs/no-error/lambda-in-an-invariant-over-a-var/program.kt`, `programs/no-error/lambda-in-a-lambda/program.kt`): true
  on the JVM (`rounds()` is 3, `nested(7)` is 7) and not proved by the Lean backend: `14:34 cannot prove in rounds: invariant`
  and `10:25 … ensures of rounds`; `8:25 cannot prove in nested: ensures of nested`; each with `no counterexample found by
  testing: the claim may be true and need a proof in program.lean`. The generated Lean text says what the program says (the
  lambda of the invariant gets `a.id` where the clause stands, and that is when it runs); the automatic proof does not get
  there, and the message says so. The false twins (`wrong.kt`) are rejected with a counterexample, and one function value
  alone is proved (`proved-one-level.kt`). The Viper backend proves both programs. Ran them; where the proof search stops
  was not examined.
- **`decreases { 0 }` in a `for` loop** ends with an internal error: that is C09 (`C09-measure-literal/for-loop.kt`), no
  entry of its own.
- **A call that lends an object, in code that no run reaches** (`F29-lend-in-initial-value/right-unreached.kt`): the Lean
  backend writes the call without writing the object back, and proves the function, which is right, because the line never
  runs. The Viper backend refuses the program (`this code cannot be reached`). Ran it; see F29.

## Suspicious, not shown to be wrong

Places that were read and look fragile, and true programs that are rejected for a reason that was not examined. No program is
known that makes one of them prove something false; none of them was attacked for this document.

| Place | What it does | Why it is suspicious |
|---|---|---|
| `Functions.kt`, `transparent`, line 1086: `.takeIf { claim.length < 4000 }` | the claim `value of f` is dropped when its Lean text has 4000 characters or more | what callers know about a function depends on the length of a text; sound (they know less), and a surprise |
| `Functions.kt`, `finish`, line 1096: `prime` | puts a `'` behind the names of the parameters in the Lean text of a clause, with a regular expression | it works on text: a name bound inside the clause (`fun v => …`) or a word in a string with the name of a parameter is changed too |
| `Functions.kt`, `finish`, line 1125: `(req + ens).none { fname in it }` | drops the induction hypothesis when no clause contains the name of the function | `in` is that of `String`: also true for a name that begins with it; only help for the prover |
| `Functions.kt`, the list `partial`, line 866, and `measure`, line 1025: `"Returns" in claim` | decisions by searching the generated text for `Kt.Returns`, `≠ 0`, `Own'`, `False` | a string of the user with such a word, or a property with such a name, takes the same way |
| `Functions.kt`, `branches`, line 468, and the variable `enumSubject`, line 473 | remembers the variable of the last enum test and is never reset | a fact about the constants of an enum can name the subject of an earlier `if`; a true fact, but perhaps not the one that is needed |
| `Functions.kt`, `call`, line 665: `val w = if (e.type.isLong()) "64" else if (e.type.isInt()) "32" else ""` | an operator whose result is neither `Int` nor `Long` gets the check `Kt.chk` without a width | F20 reaches these lines with a method of Java; with a result type of its own it has not been tried |
| `Functions.kt`, `stmt`, lines 280 and 287 | the type of a local variable is demanded only when its line is written with a type | whether an unsupported type is reported at the variable or elsewhere depends on the form of the initializer. One case of it is an error and has an entry: a value that never returns has no type of its own, and the line without a type does not check (C37). Other cases were not looked for |
| `Functions.kt`, `finish`, line 1142: `renamed` | the list of renamed variables for messages lacks the variables of mutable objects | messages show `a_1` for a parameter `a`; cosmetic |
| `Functions.kt`, `finish`, lines 1133 and 1138 | the search for a counterexample writes the names of the parameters into Lean strings of the form `s!"…"`, as they are | the place is of the kind of C34. One program was tried, a false claim in a function with a parameter named `` `a"{b` ``: it was reported as it should be, by both backends. Why the text does not break was not examined |
| `korrekt-frontend`, `Steps.kt`, `PlanProofs` (from line 51) | whether the contract of a function that a clause mentions can be used is decided while the functions are gone through | of two functions that mention each other in clauses, the first gets the contract of the other and the second does not |
| `LeanTranslator.kt`, `problem`, line 47 | one guard for all types | of several errors in types, one is shown per build |
| `korrekt-lean/korrekt-lean-checker`, `LeanToolchain.kt`, `jsonString` (line 135) | reads a string out of a line of Lean's output | ended a compilation once with `StringIndexOutOfBoundsException` after `Stream closed`, on a loaded machine; the second run was normal; not reproduced |
| `korrekt-ownership`, `FlowChecker.kt`: `function` (lines 96 and 99), `isFixed` (304), `refer` (401), `eval` (431), `call` (443, 457); `korrekt-threads`, `Outside.kt`: `isScopeFunction` (43), the list `generic` (46), `isNew` (92), `fq` (99), `isReadOnly` (171), `visitFunctionAccess` (201 to 231); `Portable.kt`: the constant `EQUALS_SAME` (13), `visitFunctionAccess` (39), `flows` (93), `root` (120), `path` (135), `visitCall` (162); `korrekt-subset`, `Checks.kt`, `check` (93) | compare full names as text, as the translator does | the guard of F09 covers calls in the core; whether one of these lists can be reached with a declaration that only has such a name (a type, or code outside the core) was not examined |
| `korrekt-frontend`, `Facts.kt`, `trouble`, line 107, with `threadSafe`, line 24 | every class of five packages (`java.util.concurrent`, `kotlin.concurrent.atomics`, `kotlinx.coroutines`, `kotlinx.atomicfu`, `org.slf4j`) is safe to share, by the name of the package | a class of a library in such a package that holds what it is given (a queue, a channel) is believed as long as its type arguments are safe; and a class of the program in such a package is believed too (`D02-java-class-that-holds-a-core-object/wrong-trusted-package`) |
| `Functions.kt`, `term`: a value that `!!` has unpacked, used in a clause. `C12-needless-not-null/rejected-function-once.kt` (today), `function-twice.kt` and `object-in-clause.kt` (once the internal error of C12 is gone) | `ensures { r == 1 \|\| f!!(1) == f(1) }` with `requires { f != null }`, and `ensures { i!!.n == old(i!!.n) }` for an `@Exclusive i: Item?` and an empty body, are rejected (`ensures of onceTwice`; `unchanged parts of i`) | the functions are true and the Viper backend proves them; the goal of the first is `… Returns (nn "" f) fun v => Returns (app1 v …) …` with `¬f = none` given. Whether the proof search stops there or the translation says too little was not examined |
| `C35-check-first-in-a-loop-condition/rejected-call-in-condition.kt` | `while (same(j) < n)` with `fun same(x: Int): Int = x` and the invariant `j >= 0 && j <= n`: the claim `r == n` behind the loop is rejected by both backends | the function is true. What is known when the loop ends speaks of the call (`Returns (same j) fun v => n ≤ v`), and neither prover gets `j >= n` from it; whether the contract of a function with one expression should be enough for that was not examined |
| An enum class with one constant | a true claim about it was not proved by the Lean backend in one run | it may be R04 again, or a limit of the proof search; not run again for this document |
| `cannot prove up: (kernel) deep recursion detected, use 'set_option maxRecDepth <num>' to increase the limit`: `programs/suspicious/deep-recursion/program.kt` | `ensures { value(c) == old(value(c)) + 1 }` for an `@Exclusive c: Cell` with `fun value(@Borrow c: Cell): Int = c.n` and the body `c.n = c.n + 1` is rejected at 9:1, and so is `value(c) == old(value(c))` with the body `c.n = c.n` | the function is true, short and of a common form, and the Viper backend proves it. The proof is found, and the kernel of Lean refuses it. Seen for the second of the two: `grind` alone proves the goal, the proof of `kt_compute` is the one that is refused, and a `maxRecDepth` of 100000 changes nothing. Why was not examined; the changes of R11 and R12 do not help. Lean has printed the same once for a function that applies a function value twice, which was not reproduced. The claim about the result (`proved.kt`, `r == old(value(c)) + 1`) is proved, and the false twin (`wrong.kt`) is rejected with a counterexample |
| Annotations that change what the JVM runs or what Java sees, other than `@JvmName` and `@JvmField` (`@JvmStatic`, `@JvmOverloads`, `@JvmSynthetic`, `@Throws`, `@Strictfp`, `@Synchronized`) | no stage reads them | F40 and F46 show that two of them open a way around a constructor and around a setter; the others were not examined |
| `korrekt-pipeline`, `Settings.kt`: `get`, line 7, and `totalBoundary`, line 21 (`values["boundary"] == "total"`) | an option that no part asks for is accepted without a word, and so is a value that no part knows | nothing is proved wrongly. Whoever hands the options to the compiler plugin directly and writes `boundry=total`, or `boundary=totl`, gets a build without the check of the boundary and is not told. The Gradle plugin writes the option itself. Read; not run for this document |
| the report of a build with two translators | one line `N functions proved …` for each translator, of one form, and nothing in a line says which checker wrote it | a reader, or a tool that reads the report, takes one for the other. Not run for this document |

## Still open in every backend

- **A library that has the class by which the real one is found.** A library of the build that declares functions in a
  package named `kotlin` or `korrekt` is F44 now. Its fix asks where the class `kotlin.Metadata` (or `korrekt.BrokenPromise`)
  is on the class path. A jar that has that class itself and stands in front of the library passes it, and for a target that
  is no JVM the question is not asked. Not tried.
- **F45, in every backend.** Java code calls what is `internal` in a core: a setter past an `init` check, a function past its
  `requires`, a constructor with one object twice, the public setter of an `internal` class. The check of the boundary, which
  both backends share, takes `internal` for the inside of the core and recommends it. The Viper translator refuses the Java
  files of the module with `boundary=total`, and Java code of another module stays. The entry has three options, and the choice
  is a decision: the samples use `internal` without `@JvmSynthetic` throughout, and the refusal, which was tried, refuses the
  four samples at 19 places and lets 25 of the 182 tests fail. Of the thirteen rules of the check, three were shown with a
  program that is false on the JVM (lines 94, 118 and 124 of `Checks.kt`); the other ten ask the same question, and for them no
  such program was written.
- **The guard is in one translator.** It belongs in `korrekt-frontend`. A backend that does not call it has F08, F09 and F16 to
  F27 again, and `IrCall.isInvoke` (`Expander.kt`, line 47) is unchanged for all of them.
- **The name lists of the ownership check and of the thread checks** (last row of the table above) were not examined.
- **A verdict that F49 stored.** The lock of F49 keeps two runs apart from then on. A false verdict that an earlier build
  stored under `.gradle/korrekt/proved/` is reused until that directory is deleted or the key of the verdicts changes.
  Nothing was tried for that.
- **In the Viper backend too:** F45 (a false claim that is proved, for Java code outside of the module), D02 in two forms, C38
  (the option `timeout`), the form of R05 with an `if` inside of a calculation, the program of R06 (refused, with a message of
  its own), the form of R09 with `error(…)` as a part of a loop condition, and the true program that it rejects in F02. Each
  entry says where; no change for them was tried in that backend.
- **D02, in every backend.** Java code of the module reaches an object of the core: it keeps one in a field (`wrong/`), makes
  one and shares it (`wrong-java-only/`), or takes one out of a `Guarded` (`wrong-guarded-in-java/`,
  `wrong-java-names-nothing/`). Two threads change it, and the check of threads, which both backends share, says nothing,
  because it reads no Java file. No rule about the Kotlin code closes it; the entry has the three options, and the choice is a
  decision about what a module with a core may contain. The Viper translator has the first, and two forms stay open with it: a
  module that is checked with `check=users`, and a Java file that only the Java compiler gets.
- **No fix was tried for** F35, F36, F37 (the cast in code), F38, F41, F42, D01 and D02, and for F45 only the refusal, outside
  of the patches. The rules for F35, F36, F38, F41, F42 and D01, the refusal of a Kotlin `contract { }` for F37, and the first
  option of D02 exist in the Viper translator and are named in the entries. With all six patches the `wrong` programs of these
  entries and of F45 are accepted as they are today.
- **No fix was tried, or the trial did not close it:** C05 to C08 (names); the loop of C16; a function whose body is the bare
  call of itself (C10); the hierarchy shape of C26; a hierarchy that can only start with `null` (R03, `behind-nullable.kt`);
  a measure built from its branches (R05, where only the refusal was tried); R06 and R07 (described only); the range test of
  F02 for an upper bound that the JVM skips; the full fix of F29 (places for the code of a class; only the refusal was tried,
  and the true `right.kt` of F29 stays refused); the second way to fix C33 (claims that know their block).
- **C33 is a list of places that were found.** Nine places leave a claim in the list `mutable`, and the patches cut it at all
  nine. Nothing shows that there is no tenth: a loop behind a nested block with a variable of a checked class, in a form that
  the fifteen programs do not have, may still end with `Unknown identifier`.
- **True programs that are rejected once an internal error is gone.** `C12-needless-not-null/function-twice.kt` and
  `object-in-clause.kt` are true, end with an internal error today, and are rejected with the patches;
  `rejected-function-once.kt` is rejected today. The Viper backend proves the three. Not examined.
- **C39, R11 and R12 are in no patch.** Their changes were tried in a copy of the sources of the commit, all three together and
  without the patches; whether they go together with the patches was not tried. The programs of these entries,
  `R05-measure-with-branches/in-a-calculation.kt` and those in `programs/suspicious/` were not run with the patches.
- **The patches are trials.** The tests of the tooling pass with the first four together, with five and with all six, and
  not with fewer than four (see "The tests" under "The fourth patch", "The fifth patch" and "The sixth patch" of `patches/README.md`); the patches
  add no test of their own.
  Every refusal in them that costs a program which is proved today needs a decision: F03, F04, F10 to F13
  (`right-harmless.kt`, `right-constant.kt`), `C24-for-variable-with-type/right.kt`, `right-harmless` of F31, F32 and F33,
  and `F43-function-value-over-a-var/right-assigned-before.kt`. `right.kt` of F29 is true, rejected today, and refused with
  the patches. The refusal of R05 costs no program that is proved today, and keeps two true ones refused
  (`R05-measure-with-branches/program.kt`, `C09-measure-literal/program.kt`).
- **Not examined for this document:** true claims that the Lean backend does not prove without a hand-written proof and the
  Viper backend proves, such as a claim of a function about itself, a value read through a property of a case, and a nullable
  value behind a guard. They may be limits of the automation, or errors like R04.
- **A class on the class path when the program runs.** The rules of F34, F35, F36 and D01 look at the sources of the module that
  is compiled. A library of the build with a class `kotlin.jvm.internal.Intrinsics`, `korrekt.Guarded` or `kb.f36.CoreKt`, Java
  files that only the Java compiler gets (another source set, generated code), and the class path that the program is started
  with are seen by no stage of a compiler plugin. Which class the JVM loads for a name is decided there. A check of the run-time
  class path in the Gradle plugin (no class of these packages twice) would close the part that a build knows; nothing closes
  the part that is decided when the program is started.
- **A caller that is no source code.** `boundary=total` and the rules of F40 and F42 speak about the Kotlin and Java sources of
  the module. Reflection, a class file that was not made by a compiler for Kotlin or Java, and a module that is compiled apart
  and without korrekt can call a function of the core by any name with any value, hand an object of the core to a second
  thread, and (below JVM target 17, or through reflection) make one more case of a sealed class. What a proof says holds for
  the callers that the check has read.
- **A function value from outside of the core that never returns.** A function of the core that calls it is proved with its
  `ensures`, which says what holds when the function returns. That the call returns is taken for given by every backend. Not run
  for this document.
- **Other options and other plugins of the compiler.** The Viper backend asks for two things (the JVM target and
  `-Xno-param-assertions`), the Lean backend for none. Not examined: `-Xno-call-assertions` and `-Xno-receiver-assertions`,
  options that switch a language feature on or off, and options that change how classes are compiled. A second compiler plugin
  can change the tree before or after korrekt has read it (`all-open` makes a final class open, `no-arg` adds a constructor that
  runs no initial value and no `init` block); a proof is about the tree as korrekt saw it. No stage knows which plugins run.
- **A platform that is not the JVM.** Every program of this folder was compared with the JVM. The rules of F41 and F42 say
  nothing for another platform.
