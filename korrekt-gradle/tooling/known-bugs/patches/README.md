# The patches that were tried

Six patches for commit `9aac3f1`, to apply with `patch -p1` from the root of the repository, each on top of the one before:
`trial.patch`, `further-trials.patch`, `more-trials.patch`, `last-trials.patch`, `fifth-trials.patch`, `sixth-trials.patch`.
They are trials, not finished changes: they have no tests of their own, and some of their refusals are the small form of a
fix that needs a decision. **Apply the first four together, or none**: the tests of the tooling pass with those four and fail
with the first, the first two or the first three alone, and two changes of the second patch reject or break programs that
are proved today (see "The tests" and "Four things that the patches do" under "The fourth patch"). The fifth needs the four;
what it adds, and what the tests say with all five, is under "The fifth patch". The sixth needs the five: it puts a wider
change in the place of two trials of the fifth (C37 and R09), see "The sixth patch". Apply them to a copy, not to the sources
that are built for users.

```sh
# from the root of a copy of the repository at commit 9aac3f1
for p in trial further-trials more-trials last-trials fifth-trials sixth-trials; do patch -p1 < korrekt-gradle/tooling/known-bugs/patches/$p.patch; done
```

`patches/trial.patch` has the changes for the false claims. It contains

- `korrekt-frontend/…/frontend/Library.kt`: the guard, copied from the Viper translator, and its call in
  `LeanTranslation.declarations` (`LeanTranslator.kt`): F08, F09, F16 to F27;
- `Functions.kt`: `forLoop` (F01, F15), `range` (F02, F07), `comparison` (F06), `literal` (F05), `call` (F14);
- `korrekt-frontend/…/frontend/Core.kt`, `checkClass`: refusals for F03, F04, F10 to F13.

What the Lean backend prints for the programs of this folder, today and with the patch (`N proved` stands for
`N functions proved`; `L:C unproved: CHECK` for `cannot prove in f: CHECK` at that place; `L:C refused` for a refusal there):

| Program (below `programs/`) | Today | With the patch |
|---|---|---|
| `F01-for-lower-bound/wrong.kt` | 1 proved | 11:21 unproved: invariant |
| `F01-for-lower-bound/right.kt` | 10:21 unproved: invariant | 1 proved |
| `F01-for-lower-bound/wrong-object.kt` | 2 proved | 19:21 unproved: invariant |
| `F01-for-lower-bound/wrong-blocks.kt` | 1 proved | 11:21 unproved: invariant |
| `F02-range-test-order/wrong.kt` | 1 proved | 8:16 refused |
| `F02-range-test-order/right.kt` | 6:25 unproved: ensures of inOrder | 8:16 refused |
| `F03-enum-as-sealed-case/wrong.kt` | 1 proved | 5:1 refused |
| `F04-sealed-parent-argument/wrong.kt` | 1 proved | 4:1 refused |
| `F04-sealed-parent-argument/right-constant.kt` | 1 proved | 6:1 refused |
| `F05-companion-value-name/wrong` | 2 proved | 8:19 refused; 14:24 refused |
| `F06-compareTo-name/wrong.kt` | 2 proved | 8:29 unproved: ensures of less |
| `F06-compareTo-name/right.kt` | 8:29 unproved: ensures of never | 4 proved |
| `F07-contains-name/wrong` | 1 proved | 8:12 refused |
| `F08-invoke-name/wrong` | 1 proved | 9:12 refused |
| `F09-object-named-kotlin/wrong` | 1 proved | 8:14 refused |
| `F09-object-named-kotlin/wrong-literal` | 1 proved | 8:28 refused |
| `F10-init-in-object/wrong.kt` | 4 proved | 6:26 refused |
| `F10-init-in-object/right-harmless.kt` | 2 proved | 8:27 refused |
| `F11-init-in-enum/wrong.kt` | 4 proved | 4:22 refused |
| `F11-init-in-enum/right-harmless.kt` | 2 proved | 6:22 refused |
| `F12-enum-body-property/wrong.kt` | 4 proved | 5:22 refused |
| `F12-enum-body-property/right-harmless.kt` | 2 proved | 6:22 refused |
| `F13-delegation-by/wrong.kt` | 5 proved | 8:1 refused; 9:1 refused; 10:1 refused |
| `F13-delegation-by/right-harmless.kt` | 1 proved | 6:1 refused |
| `F14-null-bang/wrong.kt` | 3 proved | 5:64 unproved: CHECK_NOT_NULL; 6:69 unproved: CHECK_NOT_NULL; 7:48 unproved: CHECK_NOT_NULL |
| `F14-null-bang/wrong-if.kt` | 1 proved | 7:70 unproved: CHECK_NOT_NULL |
| `F15-for-bound-reads/wrong.kt` | 1 proved | 7:25 unproved: ensures of rounds |
| `F15-for-bound-reads/right.kt` | 7:25 unproved: ensures of rounds | 1 proved |
| `F16-java-kotlin-repeat/wrong` | 1 proved | 10:7 refused |
| `F17-java-ranges-until/wrong` | 1 proved | 12:17 refused |
| `F18-java-ranges-contains/wrong` | 1 proved | 9:18 refused; 9:29 refused |
| `F19-java-ir-less/wrong` | 1 proved | 9:18 refused |
| `C04-property-of-sealed-parent/program.kt` | internal error | 4:1 refused |
| `C04-property-of-sealed-parent/wrong-unread.kt` | 1 proved | 4:1 refused |
| `F20-java-int-plus/wrong` | 1 proved | 9:18 refused |
| `F20-java-int-plus/wrong-long` | 1 proved | 10:14 refused |
| `F21-java-boolean-not/wrong` | 1 proved | 8:22 refused |
| `F22-java-ir-eqeq/wrong` | 1 proved | 8:14 refused |
| `F23-java-int-tolong/wrong` | 1 proved | 8:18 refused |
| `F24-java-ir-check-not-null/wrong` | 1 proved | 9:14 refused |
| `F25-java-kotlin-check/wrong` | 1 proved | 9:7 refused |
| `F26-java-kotlin-require-in-init/wrong` | 2 proved | 7:39 refused |
| `F27-java-korrekt-parallel/wrong` | 1 proved | 9:14 refused |
| `F02-range-test-order/wrong-skipped.kt` | 1 proved | 8:18 refused |

The other programs of the entries F01 to F27, C01 to C29, R01 to R07 and I01 to I03 were run with it too, and gave what they
give today (`F02-range-test-order/jvm-order.kt` is no program for korrekt and was not run), with these exceptions:
`F06-compareTo-name/right-on-class.kt` is refused today (10:90) and gives `2 functions proved`;
`F02-range-test-order/true-but-rejected.kt` is rejected as today. Three show what the patch does not do, or does too much: `F03-enum-as-sealed-case/right-harmless.kt` (proved today, refused at 7:1 with the patch),
`F06-compareTo-name/refused-strings.kt` (refused today with `only Int and Long can be compared with <`, and with the patch
with `call to kotlin.String.compareTo, which is not a core function`), and the programs of C28, which end with an internal
error today and with the patch.

The four samples of the repository (`lab.py prove order-book`, `metrics`, `circuit-breaker`, `log-merge`) give the same with the
patch as without it: 28, 25, 11 and 13 functions proved, the same functions. Each was run alone for this. On a loaded machine
`order-book` and `log-merge` reached the time limit of 300 s with the patch; alone they took 132 s and 115 s with it, 120 s and
108 s without. Whether the difference is the patch or the load was not measured.

`patches/further-trials.patch` has the changes that were tried for the other entries, one small change for each. It needs
`trial.patch` below it. It contains

- `korrekt-frontend/…/frontend/Core.kt`, `checkClass`: refusals for C02 and C03; `Ownership.kt`, `Core.property`: C22;
- `korrekt-lean/korrekt-lean-checker/…/LeanChecker.kt`, `Verifier.prove`: C23;
- `LeanTranslator.kt`, `problem`: C25;
- `LeanModel.kt`: `name` (C01), `emitInvariant` (C26, one shape), `emitTypes` (C27, C29, R03, R04);
- `Functions.kt`: `changesInside` and a new `changes` (C19, C20), `stmt` (C16, one shape), `branches` (C15), `comparison`
  (F06, the message and the true program), `equality` (C11), `raw` and a new function `never` (C28, and F14 again), `call`
  (C13), `loop` (C19), `contains` (R02), `withReturns` (C18), `loopHeader` (I01, I03), `forLoop` (C17, C21, C24, and the type
  of the range for F17), `prop` and `cases` (C14, R01), `term` (C12), `measure` (C09, C12, and the refusal for R05), `contract`
  (I02, I03), `transparent` (C20), `finish` (C10).

What the Lean backend prints with both patches, for the programs whose answer changes:

| Program (below `programs/`) | Today | With both patches |
|---|---|---|
| `C01-no-package-line/program.kt` | internal error | 1 proved |
| `C01-no-package-line/wrong-less.kt` | internal error | 9:29 unproved: ensures of viaLess |
| `C02-enum-without-entries/program.kt` | internal error | 4:1 refused |
| `C03-init-in-sealed-class/program.kt` | internal error | 4:1 refused |
| `C03-init-in-sealed-class/wrong.kt` | internal error | 5:1 refused |
| `C09-measure-literal/wrong.kt` | internal error | 5:1 unproved: obligation |
| `C09-measure-literal/for-loop.kt` | internal error | 5:1 unproved: obligation |
| `C09-measure-literal/program.kt` | internal error | 7:17 refused (the refusal of R05) |
| `C10-recursion-without-parameters/program.kt` | internal error | 5:1 `cannot prove again: Tactic unfold failed to unfold again` |
| `C10-recursion-without-parameters/plus-one.kt` | internal error | 6:1 unproved: obligation |
| `C10-recursion-without-parameters/right.kt` | internal error | 1 proved |
| `C11-null-equals-null/program.kt` | internal error | 2 proved |
| `C12-needless-not-null/in-clause.kt` | internal error | 1 proved |
| `C12-needless-not-null/nullable-measure.kt` | internal error | 8:17 refused |
| `C13-null-branch-behind-not-null/program.kt` | internal error | 9:69 unproved: null check (`boxedWrong`; `boxed` is proved) |
| `C14-safe-call-in-clause/program.kt` | internal error | 9:55 unproved: ensures of hasNextWrong (`hasNext` is proved) |
| `C14-safe-call-in-clause/elvis.kt` | internal error | 13:25 unproved: ensures of orElseWrong (`orElse` is proved) |
| `C15-case-twice-in-when/program.kt` | internal error | 11:52 unproved: ensures of kindWrong (`kind` is proved) |
| `C16-recursion-behind-narrowed-local/program.kt` | internal error | 2 proved |
| `C17-for-with-long-bound/program.kt` | internal error | 8:5 refused |
| `C18-while-true-with-return/program.kt` | internal error | 1 proved |
| `C18-while-true-with-return/wrong.kt` | internal error | 7:25 unproved: ensures of upTo |
| `C19-condition-that-changes-an-object/program.kt` | internal error | 2 proved |
| `C19-condition-that-changes-an-object/bare-call.kt` | internal error | 2 proved |
| `C19-condition-that-changes-an-object/wrong.kt` | internal error | 17:25 unproved: ensures of spin |
| `C20-value-of-call-that-changes/program.kt` | internal error | 2 proved |
| `C21-for-with-empty-statement/program.kt` | exception | 1 proved |
| `C22-enum-entries/program.kt` | exception | 7:71 refused |
| `C23-core-without-functions/program.kt` | error of the kernel check | 0 proved |
| `C24-for-variable-with-type/program.kt` | internal error | 9:10 refused |
| `C24-for-variable-with-type/right.kt` | 1 proved | 9:10 refused |
| `C25-init-check-outside-a-guard/program.kt` | exception | 6:68 refused |
| `C26-invariant-of-nested-types/self-and-case.kt` | internal error | 13:65 unproved: ensures of programWrong (`program` is proved) |
| `C27-object-as-property-of-a-case/program.kt` | internal error | 13:64 unproved: ensures of leafStumpWrong (`leafStump` is proved) |
| `C28-not-null-on-a-value-that-is-null/program.kt` | internal error | 2 proved |
| `C28-not-null-on-a-value-that-is-null/wrong.kt` | internal error | 5:63, 6:60 and 7:73 unproved: CHECK_NOT_NULL |
| `C28-not-null-on-a-value-that-is-null/smart-cast-used.kt` | internal error | 1 proved |
| `C29-class-that-is-only-a-link/program.kt`, `no-recursion.kt` | internal error | 1 proved |
| `C29-class-that-is-only-a-link/wrong.kt` | internal error | 8:25 unproved: ensures of links |
| `I01-clause-of-a-function-in-a-loop/program.kt`, `for-loop.kt` | 1 proved | 8:9 refused |
| `I02-invariant-in-a-function/program.kt` | 1 proved | 6:5 refused |
| `I03-second-measure/program.kt` | 2 proved | 11:9 refused; 20:5 refused |
| `I03-second-measure/while-loop.kt` | 8:5 refused, with a message about a missing measure | 11:9 refused |
| `I03-second-measure/recursive.kt` | 5:1 refused, with a message about a missing measure | 9:5 refused |
| `R01-throwing-first-branch/program.kt` | 5:53 unproved: value of same | 2 proved |
| `R01-throwing-first-branch/wrong.kt` | 6:43 unproved: error; 6:32 unproved: value of same; 9:72 unproved: ensures of twice | 6:43 unproved: error; 9:72 unproved: ensures of twice |
| `R02-return-in-loop-condition/program.kt` | 6:25 unproved: ensures of f | 1 proved |
| `R02-return-in-loop-condition/always-returns.kt`, `elvis.kt` | 5:1 unproved: obligation | 1 proved |
| `R02-return-in-loop-condition/wrong.kt` | 5:1 unproved: obligation | 6:25 unproved: ensures of f |
| `R03-name-inside-a-name/program.kt` | 6:1 refused | 1 proved |
| `R04-hierarchy-with-one-case/program.kt` | 8:1 and 9:53 unproved | 2 proved |
| `R04-hierarchy-with-one-case/wrong.kt` | 8:1 `cannot prove valueWrong: unexpected kernel projection term`; 9:59 unproved: ensures of notOnlyWrong | 8:49 unproved: ensures of valueWrong; 9:59 unproved: ensures of notOnlyWrong |
| `R05-measure-with-branches/program.kt` | 5:1 unproved: obligation | 8:17 refused |
| `R06-loop-condition-that-changes-a-variable/program.kt` | 8:12 refused | 8:45 unproved: invariant (no fix: see R06) |
| `R06-loop-condition-that-changes-a-variable/wrong.kt` | 8:12 refused | 6:25 unproved: ensures of count; 8:45 unproved: invariant |

Every program of this folder that is not in the tables under "The third patch" and "The fourth patch" was run with both
patches (157 runs; `jvm-order.kt` is no program for korrekt). What is not in this table or in the first one gives what it
gives today. That includes the programs for which nothing was tried or the trial
changed nothing (C05 to C08, `C10-recursion-without-parameters/bare-call-with-parameter.kt`,
`C16-recursion-behind-narrowed-local/in-loop.kt`, `C26-invariant-of-nested-types/program.kt`, R07). The programs of the first
table give what that table says, with two differences: `F14-null-bang/wrong-if.kt` prints its message twice (once for each
branch of the `if`), and `F06-compareTo-name/refused-strings.kt` has the message of today again. No file with a false claim,
and no function whose name ends in `Wrong`, is proved with both patches.

The four samples of the repository are proved with both patches, with the numbers of functions of today: `order-book` 28,
`metrics` 25, `circuit-breaker` 11, `log-merge` 13, all automatically. They were run one after the other on a loaded machine;
the proofs took 163 s, 76 s, 18 s and 103 s. A run of `log-merge` at the same time as other runs had reached the time limit of
300 s at `merge`. Only the numbers were compared with today, not the lists of the functions. Four tests of the compiler
plugin fail with both patches; see "The tests" under "The fourth patch".

## The third patch

`patches/more-trials.patch` applies on top of the other two and has the changes that were tried for the entries F28 to F42, C30
to C33 and R08. It contains

- `Functions.kt`: `raw` (F28), `initialise` (F30), a function `placeless` with its calls in `call` and `assign` (F29), `stmt`
  (F39), `valueOf` (C33, the first of its nine places), `call` and `term` for `invoke` (C30), `term` for the parameters of a
  constructor (R08, one of its two forms);
- `korrekt-frontend/…/frontend/Core.kt`, `checkClass`: refusals for F31, F32 and F33;
- `korrekt-frontend/…/frontend/Library.kt`: the second half of the guard, for names that are not called (F34), and two more
  functions that are copied from the Viper translator, `valuesComeFromConstructors` (F40) and `insideOfFunctionsIsCode` (C32),
  with their calls in `LeanTranslation.declarations` (`LeanTranslator.kt`).

It has nothing for F35, F36, F37, F38, F41, F42, D01, D02 and C31: no change was tried for them.

What is printed for programs of these entries, and for further programs of F08, F09, I02, C12, C19 and C28: today, with the
three patches, and by the Viper backend. The notation is that of the tables above; `FILE.java:L:C refused` is
a refusal at a Java file; for D01 and D02, `1 proved` says that the program was accepted.

| Program (below `programs/`) | Today | With the three patches | The Viper backend |
|---|---|---|---|
| `F28-whole-object-read-late/wrong.kt` | 1 proved | 9:25 unproved: ensures of was | 9:25 unproved: ensures of was |
| `F28-whole-object-read-late/wrong-equals.kt` | 2 proved | 15:25 unproved: ensures of equalFirst | 15:25 unproved: ensures of equalFirst |
| `F28-whole-object-read-late/wrong-argument.kt` | 2 proved | 14:25 unproved: ensures of handedOver | 14:25 unproved: ensures of handedOver |
| `F28-whole-object-read-late/right.kt` | 20:25 unproved: ensures of was; 27:25 unproved: ensures of equalFirst; 35:25 unproved: ensures of handedOver | 5 proved | 5 proved |
| `F28-whole-object-read-late/right-plain.kt` | 5 proved | 5 proved | 5 proved |
| `F29-lend-in-initial-value/wrong.kt` | 4 proved | 14:57 refused; 15:60 refused | 14:57 refused; 15:60 refused |
| `F29-lend-in-initial-value/right.kt` | 18:25 unproved: ensures of kept; 25:13 unproved: init check of Checked | 13:57 refused; 14:60 refused | 13:57 refused; 14:60 refused |
| `F29-lend-in-initial-value/right-plain.kt` | 4 proved | 4 proved | 4 proved |
| `F29-lend-in-initial-value/one-expression.kt` | internal error | 13:57 refused | 13:57 refused |
| `F30-read-in-initial-value/wrong.kt` | 1 proved | 9:25 unproved: ensures of difference | 9:25 unproved: ensures of difference |
| `F30-read-in-initial-value/right.kt` | 8:25 unproved: ensures of difference | 2 proved | 2 proved |
| `F30-read-in-initial-value/right-plain.kt` | 1 proved | 1 proved | 1 proved |
| `F31-var-class-as-sealed-case/wrong.kt` | 1 proved | 5:12 refused | 5:12 refused |
| `F31-var-class-as-sealed-case/wrong-forms.kt` | 5 proved | 5:12 refused; 9:12 refused | 5:12 refused; 9:12 refused |
| `F31-var-class-as-sealed-case/right.kt` | 3 proved | 3 proved | 3 proved |
| `F31-var-class-as-sealed-case/right-harmless.kt` | 2 proved | 5:12 refused | 5:12 refused |
| `F31-var-class-as-sealed-case/crash-write.kt` | internal error | 5:12 refused | 5:12 refused |
| `F31-var-class-as-sealed-case/crash-single.kt` | internal error | 6:12 refused | 6:12 refused |
| `F32-overridden-computed-property/wrong.kt` | 4 proved | 4:27 refused; 6:52 refused | 4:27 refused; 6:52 refused |
| `F32-overridden-computed-property/wrong-interface.kt` | 3 proved | 4:26 refused; 6:50 refused | 4:26 refused; 6:50 refused |
| `F32-overridden-computed-property/wrong-indirect.kt` | 4 proved | 4:37 refused; 5:52 refused | 4:37 refused; 5:52 refused |
| `F32-overridden-computed-property/right.kt` | 5 proved | 5 proved | 5 proved |
| `F32-overridden-computed-property/right-harmless.kt` | 2 proved | 4:26 refused | 4:26 refused |
| `F33-enum-with-outside-interface/wrong` | 1 proved | 5:1 refused | 5:1 refused |
| `F33-enum-with-outside-interface/right.kt` | 1 proved | 1 proved | 1 proved |
| `F33-enum-with-outside-interface/right-harmless` | 1 proved | 5:1 refused | 5:1 refused |
| `F33-enum-with-outside-interface/crash-function-type.kt` | internal error | 6:1 refused | 12:17 refused |
| `F34-java-class-kotlin-unit/wrong` | 2 proved | 4:1 refused | 4:1 refused |
| `F34-java-class-kotlin-unit/right.kt` | 2 proved | 2 proved | 2 proved |
| `F35-java-class-in-kotlin-package/wrong` | 1 proved | 1 proved | Intrinsics.java:1:1 refused |
| `F35-java-class-in-kotlin-package/right.kt` | 1 proved | 1 proved | 1 proved |
| `F36-java-class-named-like-file-class/wrong` | 1 proved | 1 proved | CoreKt.java:1:1 refused |
| `F36-java-class-named-like-file-class/right` | 1 proved | 1 proved | 1 proved |
| `F37-kotlin-contract-believed/wrong.kt` | 2 proved | 2 proved | 13:5 refused |
| `F37-kotlin-contract-believed/wrong-forms.kt` | 4 proved | 4 proved | 12:5 refused; 17:5 refused |
| `F37-kotlin-contract-believed/right.kt` | 3 proved | 3 proved | 3 proved |
| `F37-kotlin-contract-believed/reported.kt` | 19:31 unproved: smart cast | 19:31 unproved: smart cast | 11:5 refused |
| `F38-suppressed-compiler-error/wrong.kt` | 1 proved | 1 proved | 11:11 refused |
| `F38-suppressed-compiler-error/wrong-final.kt` | 3 proved | 3 proved | 1:16 refused; 1:43 refused; 1:66 refused |
| `F38-suppressed-compiler-error/wrong-jvm.kt` | 2 proved | 2 proved | 1:16 refused |
| `F38-suppressed-compiler-error/crash-val.kt` | internal error | internal error | 12:15 refused |
| `F38-suppressed-compiler-error/right.kt` | 1 proved | 1 proved | 1 proved |
| `F39-object-name-as-statement/wrong` | 5 proved | 8:48 refused; 9:63 refused; 10:65 refused; 11:54 refused; 12:73 refused | 8:48 refused; 9:63 refused; 10:65 refused; 11:54 refused; 12:73 refused |
| `F39-object-name-as-statement/right` | 2 proved | 2 proved | 2 proved |
| `F40-jvm-name-with-value-class/wrong` | 4 proved | 10:19 refused; 13:22 refused; 14:19 refused | 10:19 refused; 13:22 refused; 14:19 refused |
| `F40-jvm-name-with-value-class/right` | 3 proved | 3 proved | 3 proved |
| `F41-sealed-below-jvm-17/wrong`, with `-jvm-target 11` | 1 proved | 1 proved | 4:1 refused |
| `F41-sealed-below-jvm-17/right.kt` | 1 proved | 1 proved | 1 proved |
| `F42-no-param-assertions/wrong`, with `-Xno-param-assertions` | 1 proved | 1 proved | 1:1 refused |
| `F42-no-param-assertions/wrong`, without the option (true then) | 1 proved | 1 proved | 1 proved |
| `D01-java-class-korrekt-guarded/wrong`, `boundary=total` | 1 proved | 1 proved | Guarded.java:1:1 refused |
| `D01-java-class-korrekt-guarded/right`, `boundary=total` | 1 proved | 1 proved | 1 proved |
| `D02-java-class-that-holds-a-core-object/wrong`, `boundary=total` | 1 proved | 1 proved | Holder.java:1:1 refused |
| `D02-java-class-that-holds-a-core-object/wrong-trusted-package`, `boundary=total` | 1 proved | 1 proved | Holder.java:1:1 refused |
| `D02-java-class-that-holds-a-core-object/refused`, `boundary=total` | 6:14 refused by the check of threads | 6:14 refused by the check of threads | 6:14 refused by the check of threads |
| `D02-java-class-that-holds-a-core-object/right`, `boundary=total` | 1 proved | 1 proved | 1 proved |
| `F08-invoke-name/wrong-nullable.kt` | 4 proved | 15:12 refused | 15:12 refused |
| `F08-invoke-name/rejected.kt` | 14:25 unproved: ensures of called | 15:12 refused | 15:12 refused |
| `F08-invoke-name/crash.kt` | internal error | 12:12 refused | 12:12 refused |
| `F08-invoke-name/crash-reference.kt` | internal error | 12:19 refused | 12:19 refused |
| `F09-object-named-kotlin/crash-reference` | exception | 10:36 refused; 19:18 refused | 10:36 refused; 19:18 refused |
| `I02-invariant-in-a-function/lambda.kt` | 2 proved | 6:35 refused | 6:35 refused |
| `C19-condition-that-changes-an-object/with-measure.kt` | internal error | 16:25 unproved: ensures of upTo; 7:16 unproved: requires of bump; 19:65 unproved: overflow | 19:12 refused |
| `C12-needless-not-null/object-in-clause.kt` | internal error | 8:10 unproved: unchanged parts of i; 10:15 unproved: ensures of same | 1 proved |
| `C28-not-null-on-a-value-that-is-null/initial-value.kt` | internal error | 6:34 unproved: CHECK_NOT_NULL | 6:34 unproved: CHECK_NOT_NULL |
| `C30-reference-to-invoke/program.kt` | exception | 3 proved | 3 proved |
| `C30-reference-to-invoke/no-parameters.kt` | internal error | 3 proved | 3 proved |
| `C31-function-of-another-type-in-clause/program.kt` | internal error | internal error | 10:36 refused |
| `C32-declaration-inside-a-function/local-class.kt` | exception | 8:5 refused | 8:5 refused |
| `C32-declaration-inside-a-function/object-in-place.kt` | exception | 8:13 refused | 8:13 refused |
| `C32-declaration-inside-a-function/local-delegate.kt` | exception | 8:5 refused | 8:5 refused |
| `C33-checked-variable-of-a-block-that-ended/program.kt` | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/proved.kt` | 2 proved | 2 proved | 2 proved |
| `R08-two-objects-in-one-expression/program.kt` | 8:86 unproved: value of two | 1 proved | 1 proved |
| `R08-two-objects-in-one-expression/proved.kt` | 2 proved | 2 proved | 2 proved |
| `R08-two-objects-in-one-expression/with-let.kt` | 7:89 unproved: value of letTwo | 7:89 unproved: value of letTwo | 1 proved |

The 76 programs of this table and the 157 of the two tables above and of what they leave out were run with the three patches.
The 157 give what the two tables above say for both patches, with no difference. No function whose name ends in `Wrong` is
proved, and no file named `wrong…` of an entry for which a change was tried.

The four samples of the repository are proved with the three patches, with the functions of today: `order-book` 28, `metrics`
25, `circuit-breaker` 11, `log-merge` 13, all automatically. The lists of the functions were compared with a run of the
sources of today, and they are the same. The runs were made one after the other on a loaded
machine; the proofs took 94 s, 36 s, 14 s and 128 s.

## The fourth patch

`patches/last-trials.patch` applies on top of the other three. All of it is in `Functions.kt` of the Lean translator, but two
lines, one in `LeanChecker.kt` and one in `Core.kt`:

- `loc`: a quote or a backslash in the text of a label (C34); and `readable` in `LeanChecker.kt`, which takes labels out of
  the text of a message (C34, the text only);
- `scope { … }` at eight places in `stmt`, `branches`, `cond` and `raw` (C33, the places that the third patch does not have);
- `terms`: the rule about function types for the arguments of a call in a clause (C31);
- `loop`: a line `do` in front of a condition whose first line is a check (C35);
- `call`: the refusal of F29 only while an initial value is translated, so that a call in code that no run reaches stays as
  it is today;
- `cases`: what one way of an `if` in a clause binds is taken back before the next way is translated (R08, both forms). This
  takes the place of the change in `term` that the third patch has for R08;
- three corrections of changes that the first two patches have: `loop` and `withReturns` (C18: only a `while` of the program
  can be a loop that only `return` leaves, not a `repeat`), `never` (C28: the value that is handed on for `x!!.v`), and one
  line in `checkClass` of `korrekt-frontend/…/frontend/Core.kt` (F12: the refusal leaves a property of the primary
  constructor to the rule that refuses it already).

What is printed for the programs of the entries C34 and C35, for further programs of C12, C18, C28, C30 to C33, D02, F29 and
F31, and for the other program whose answer this patch changes (`R08-two-objects-in-one-expression/with-let.kt`): today, with
three patches, with all four, and by the Viper backend. The notation is that of the tables above.

| Program (below `programs/`) | Today | With three patches | With the four patches | The Viper backend |
|---|---|---|---|---|
| `C12-needless-not-null/function-once.kt` | 1 proved | 1 proved | 1 proved | 1 proved |
| `C12-needless-not-null/function-twice.kt` | internal error | 7:85 unproved: ensures of twoTimes | 7:85 unproved: ensures of twoTimes | 1 proved |
| `C12-needless-not-null/rejected-function-once.kt` | 8:86 unproved: ensures of onceTwice | 8:86 unproved: ensures of onceTwice | 8:86 unproved: ensures of onceTwice | 1 proved |
| `C12-needless-not-null/wrong-function-twice.kt` | internal error | 6:63 unproved: ensures of clauseNull | 6:63 unproved: ensures of clauseNull | 6:63 unproved: ensures of clauseNull |
| `C18-while-true-with-return/proved-repeat-with-return.kt` | 1 proved | 10:5 unproved: the end of a loop that only 'return' leaves | 1 proved | 1 proved |
| `C28-not-null-on-a-value-that-is-null/proved-part-of-null.kt` | 1 proved | internal error | 1 proved | 1 proved |
| `C30-reference-to-invoke/twice.kt` | exception | internal error (that of C34) | 4 proved | 4 proved |
| `C31-function-of-another-type-in-clause/program.kt` | internal error | internal error | 10:36 refused | 10:36 refused |
| `C31-function-of-another-type-in-clause/result-type.kt` | internal error | internal error | 10:37 refused | 10:37 refused |
| `C31-function-of-another-type-in-clause/refused-in-code.kt` | 9:18 refused | 9:18 refused | 9:18 refused | 9:18 refused |
| `C32-declaration-inside-a-function/class-in-lambda.kt` | exception | 8:18 refused | 8:18 refused | 8:18 refused |
| `C32-declaration-inside-a-function/refused-no-member-called.kt` | 8:5 refused (`IrClassImpl is outside the core subset`) | 8:5 refused (the message of `local-class.kt`) | 8:5 refused | 8:5 refused |
| `C32-declaration-inside-a-function/refused-local-function.kt` | 8:5 refused | 8:5 refused | 8:5 refused | 8:5 refused |
| `C33-checked-variable-of-a-block-that-ended/argument.kt` | internal error | 3 proved | 3 proved | 3 proved |
| `C33-checked-variable-of-a-block-that-ended/elvis.kt` | internal error | 2 proved | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/inner-loop.kt` | internal error | 2 proved | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/return-if.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/return-when.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/return-when-is.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/object-with-var.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/null-test-with-return.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/null-test-of-a-part.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/null-test-of-a-block.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/condition-of-else-if.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/condition-of-else-if-value.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/right-of-and.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/right-of-or.kt` | internal error | internal error | 2 proved | 2 proved |
| `C33-checked-variable-of-a-block-that-ended/wrong.kt` | internal error | 10:25 unproved: ensures of zero | 10:25 unproved: ensures of zero | 10:25 unproved: ensures of zero |
| `C34-quote-in-a-message/program.kt` | internal error | internal error | 1 proved | 1 proved |
| `C34-quote-in-a-message/with-clause.kt` | internal error | internal error | 1 proved | 1 proved |
| `C34-quote-in-a-message/quoted-function.kt` | internal error | internal error | 1 proved | 1 proved |
| `C34-quote-in-a-message/quoted-variable.kt` | internal error | internal error | 2 proved | 2 proved |
| `C34-quote-in-a-message/wrong.kt` | internal error | internal error | 8:25 unproved: ensures of applyNamed | 8:25 unproved: ensures of applyNamed |
| `C34-quote-in-a-message/proved.kt` | 1 proved | 1 proved | 1 proved | 1 proved |
| `C35-check-first-in-a-loop-condition/program.kt` | internal error | internal error | 2 proved | 2 proved |
| `C35-check-first-in-a-loop-condition/wrong.kt` | internal error | internal error | 10:25 unproved: ensures of count | 10:25 unproved: ensures of count |
| `C35-check-first-in-a-loop-condition/proved.kt` | 2 proved | 2 proved | 2 proved | 2 proved |
| `C35-check-first-in-a-loop-condition/refused-var-in-condition.kt` | 13:18 refused | internal error | 2 proved | 13:12 refused |
| `C35-check-first-in-a-loop-condition/rejected-call-in-condition.kt` | 11:25 unproved: ensures of viaCall | 11:25 unproved: ensures of viaCall | 11:25 unproved: ensures of viaCall | 11:25 unproved: ensures of viaCall |
| `D02-java-class-that-holds-a-core-object/wrong-java-only`, `boundary=total` | 1 proved | 1 proved | 1 proved | Racy.java:1:1 refused |
| `D02-java-class-that-holds-a-core-object/wrong-guarded-in-java`, `boundary=total` | 1 proved | 1 proved | 1 proved | Leak.java:1:1 refused |
| `D02-java-class-that-holds-a-core-object/wrong-java-names-nothing`, `boundary=total` | 1 proved | 1 proved | 1 proved | Quiet.java:1:1 refused |
| `D02-java-class-that-holds-a-core-object/refused-guarded-in-kotlin`, `boundary=total` | 10:15, 12:54 and 13:54 refused by the check of threads | the same | the same | the same |
| `D02-java-class-that-holds-a-core-object/refused-library`, `boundary=total` | 10:13, 11:5 and 11:13 refused by the check of threads | the same | the same | the same |
| `F29-lend-in-initial-value/wrong-local.kt` | 2 proved | 14:76 refused | 14:76 refused | 14:76 refused |
| `F29-lend-in-initial-value/right-unreached.kt` | 2 proved | 18:35 refused | 2 proved | 18:35 refused |
| `F31-var-class-as-sealed-case/wrong-var-in-body.kt` | 1 proved | 5:26 refused | 5:26 refused | 5:26 refused |
| `R08-two-objects-in-one-expression/with-let.kt` | 7:89 unproved: value of letTwo | 7:89 unproved: value of letTwo | 1 proved | 1 proved |
| `no-error/decreases-in-lambda/program.kt` | 8:18 refused | 8:18 refused | 8:18 refused | 8:18 refused |

Every program of this folder was run with the four patches: 280 runs (`jvm-order.kt` is no program for korrekt;
`F42-no-param-assertions/wrong` was run with and without its option). The 26 programs of this table whose last two columns
of the Lean backend differ are all that the fourth patch changes; every other program gives what it gives with three
patches. No function whose name ends in `Wrong` is proved, and no file named `wrong…` of an entry for which a change was
tried. No run reached a time limit. Each program was run once; three runs that did not start, because another build held
the lock of Gradle while `lab.py` built the plugin, were made again.

**Still proved, or accepted, with all four patches**, because nothing was tried for their entries: `wrong` of F35 and F36;
`wrong.kt` and `wrong-forms.kt` of F37; `wrong.kt`, `wrong-final.kt` and `wrong-jvm.kt` of F38; `wrong` of F41 and of F42 with
their options; `wrong` of D01; `wrong`, `wrong-java-only`, `wrong-guarded-in-java`, `wrong-java-names-nothing` and
`wrong-trusted-package` of D02. Whoever applies the patches has these false claims and data races as before.

Four things that the patches do, to each other and to programs that are proved today:

- **Two changes of the second patch break programs that are proved today.** With the first three patches
  `C18-while-true-with-return/proved-repeat-with-return.kt` is rejected (the change for C18 in `further-trials.patch` takes every
  `repeat` with a `return` in it for a loop that only `return` leaves), and
  `C28-not-null-on-a-value-that-is-null/proved-part-of-null.kt` ends with an internal error (its change for C28 writes `().v`
  for `a!!.v` where `a` is known to be null). Both are proved today and with all four patches. With the first two patches
  alone the two programs were not run; the tests of the plugin that have the same code fail with two as with three (see "The
  tests"). The entries C18 and C28 have the two forms of each change.
- **R04 without F31 makes a false claim.** `F31-var-class-as-sealed-case/crash-single.kt` ends with an internal error today.
  With the first two patches it gives `1 functions proved`, and its claim is false on the JVM (`single()` is false): the change
  for R04 in `further-trials.patch` repairs the proof that failed, and what is proved then is the comparison of F31. The third
  patch refuses the program (6:12).
- **R06 without C35 makes an internal error out of a refusal.** `C35-check-first-in-a-loop-condition/refused-var-in-condition.kt`
  is refused with a message today. With the first two or three patches it ends with `Gen.lean:28:1 … internal error …
  Function expected at …`: the change for R06 in `further-trials.patch` takes the refusal away, and the loop that is written
  then is the one of C35. The fourth patch has the change for C35, and the program is proved.
- **True programs that had an internal error are rejected with the patches**, not proved:
  `C19-condition-that-changes-an-object/with-measure.kt` (an answer about the program: its loop has no invariant for the
  object), `C12-needless-not-null/object-in-clause.kt` and `C12-needless-not-null/function-twice.kt` (not examined; see
  "Suspicious, not shown to be wrong").

The four samples of the repository are proved with the four patches, with the functions of today: `order-book` 28, `metrics`
25, `circuit-breaker` 11, `log-merge` 13, all automatically. The lists of the functions were compared with those of a run of
the sources of today, and they are the same. The runs were made one after the other on a loaded machine; the proofs took
58 s, 29 s, 11 s and 91 s.

**The tests.** `./gradlew -p tooling check`, run in `korrekt-gradle`, passes at commit `9aac3f1`: 182 tests (108 in
`korrekt-compiler-plugin`, 34 in `korrekt-pipeline`, 12 in `korrekt-gradle-plugin`, 28 in `korrekt-api`). With the patches, in
copies of the repository:

| Patches | Tests that fail |
|---|---|
| none | none of the 182 |
| `trial` | one of the 108 of `korrekt-compiler-plugin`: `PluginTest`, `rejects a second reference to a mutable object`, the case `classes` |
| `trial`, `further-trials` | four of the 108: that one, `proves code with lambdas` (the case `lambdas`), `returns out of lambdas behave in Lean as on the JVM`, and `null checks behave in Lean as on the JVM` |
| `trial`, `further-trials`, `more-trials` | the same four |
| all four | none of the 182 |

With one, two and three patches only the tests of `korrekt-compiler-plugin` were run (`./gradlew -p tooling
:korrekt-compiler-plugin:test`); without a patch and with all four, the whole `check`. Why each of the four fails:

- `classes`: line 6 of `korrekt-compiler-plugin/src/test/data/classes/Classes.kt`, `enum class Color(val code: Int) { RED(1),
  BLUE(2) }`, expects the refusal `enum Color may only have plain entries`. The refusal for F12 in `trial.patch` comes first,
  with its own message. The class is refused in both cases; see F12.
- `proves code with lambdas`: the function `find` of `src/test/data/lambdas/InPlace.kt`, a `repeat` with a `return` in its
  lambda, is rejected with `the end of a loop that only 'return' leaves`.
  `C18-while-true-with-return/proved-repeat-with-return.kt` is that function as a program of this folder; see C18.
- `returns out of lambdas behave in Lean as on the JVM`: the same change. The generated Lean code ends with an error where the
  JVM returns a number (1356 of 9792 lines of the comparison differ).
- `null checks behave in Lean as on the JVM`: the generated Lean code does not check (`Invalid field v: The environment does
  not contain PUnit.v`, at five places). `C28-not-null-on-a-value-that-is-null/proved-part-of-null.kt` has the code that
  fails, as a program of this folder; see C28.

The fourth patch has a correction for each of the three changes, and with it every test passes. The patches add no test:
what the tests of the repository say about them is that nothing which was tested before is broken, not that an entry is closed.

## The fifth patch

`patches/fifth-trials.patch` applies on top of the other four. It contains

- `korrekt-frontend/…/frontend/Expander.kt`, `path` and `Work.visitCall`: the refusal of a function value that uses a property
  of a local `var` (F43);
- `korrekt-frontend/…/frontend/Library.kt` (the file that the first patch adds): `place` and `Places`, and their use in
  `libraryNamesAreReal` and `pretends` (F44);
- `korrekt-subset/…/subset/Checks.kt`, `Boundary.check`: the refusals of a `var` with `@JvmField` (F46) and of a `@Trusted`
  function whose result nothing checks (F47);
- `Functions.kt` of the Lean translator: `valueOf`, `raw`, `cond` and `returning` (F48, `?:`); `term` (F48, `x!!` in a clause;
  F37, the cast in a clause, with the new function `narrowed`); `ownField` (C36); `stmt` (C37); `loopHeader` (R09); `forLoop`
  (R10);
- `korrekt-pipeline/…/pipeline/Settings.kt` and `korrekt-compiler-plugin/…/plugin/Plugin.kt`: the test of `timeout` (C38);
- `LeanChecker.kt` of the Lean checker, `run`: the lock of the work directory (F49).

It has nothing for F45. The changes have comments that begin with `Trial (` and the id of their entry; the one line in
`Plugin.kt` (`settings.timeout`, for C38) has none.

What is printed for the programs of the entries F43 to F49, C36 to C38, R09 and R10, and for the programs that were added to
F37, C05, C30 and `no-error`: today, with all five patches, and by the Viper backend. The notation is
that of the tables above. The folders of F45, F46 and F47 were run with `boundary=total` and their package, those of F44 with
`tools/library.py`. Each folder of F45, F46 and F47 has a Java file, which the Viper backend refuses with that option; what it
gives without the option stands behind it.

| Program (below `programs/`) | Today | With the five patches | The Viper backend |
|---|---|---|---|
| `F43-function-value-over-a-var/wrong.kt` | 3 proved | 13:25 refused | 13:27 refused |
| `F43-function-value-over-a-var/rejected.kt` | 10:25 unproved: ensures of stale | 12:25 refused | 12:27 refused |
| `F43-function-value-over-a-var/right.kt` | 7 proved | 7 proved | 7 proved |
| `F43-function-value-over-a-var/right-assigned-before.kt` | 3 proved | 14:25 refused | 14:27 refused |
| `F43-function-value-over-a-var/wrong-self-call.kt` | 3 proved | 11:25 refused | 11:27 refused |
| `F43-function-value-over-a-var/wrong-forms.kt` | 20 proved | refused at nine places | refused at nine places |
| `F44-library-with-a-name-of-korrekt-or-kotlin/wrong-parallel` | 1 proved | 8:12 refused | 8:12 refused |
| `F44-library-with-a-name-of-korrekt-or-kotlin/rejected-parallel` | 6:25 unproved: ensures of twice | 8:12 refused | 8:12 refused |
| `F44-library-with-a-name-of-korrekt-or-kotlin/wrong-let` | 1 proved | 8:14 refused | 8:14 refused |
| `F44-library-with-a-name-of-korrekt-or-kotlin/right` | 2 proved | 2 proved | 2 proved |
| `F45-internal-called-from-java/wrong` | 3 proved | 3 proved | Main.java:1:1 refused; without the option **3 proved** |
| `F45-internal-called-from-java/wrong-class-and-constructor` | 3 proved | 3 proved | Main.java:1:1 refused; without the option **3 proved** |
| `F45-internal-called-from-java/right` | 4 proved | 4 proved | Main.java:1:1 refused; without the option 4 proved |
| `F45-internal-called-from-java/right-internal-class` | 2 proved | 2 proved | Main.java:1:1 refused; without the option 2 proved |
| `F46-jvmfield-var/wrong` | 3 proved | 8:21 and 16:30 refused | 8:21, 16:30 and Main.java:1:1 refused; without the option 8:21 and 16:30 |
| `F46-jvmfield-var/right` | 3 proved | 3 proved | Main.java:1:1 refused; without the option 3 proved |
| `F47-trusted-function-returns-null/wrong` | 6 proved | refused at six places | refused at six places and at Main.java:1:1; without the option at the six |
| `F47-trusted-function-returns-null/wrong-constructor` | 1 proved | 6:22 refused | 6:22 and Main.java:1:1 refused; without the option 6:22 |
| `F47-trusted-function-returns-null/right` | 7 proved | 7 proved | Main.java:1:1 refused; without the option 7 proved |
| `F48-nothing-behind-a-contract/wrong.kt` | 6 proved | 24:29, 32:33 and 40:27 unproved: CHECK_NOT_NULL | 11:5 and 15:5 refused |
| `F48-nothing-behind-a-contract/wrong-number.kt` | 7 proved | five functions unproved: CHECK_NOT_NULL | 7:5 refused |
| `F48-nothing-behind-a-contract/wrong-elvis.kt` | 10 proved | seven functions unproved: a value that cannot exist | 9:5 and 13:5 refused |
| `F48-nothing-behind-a-contract/wrong-clause.kt` | 13 proved | nine functions unproved: ensures, invariant, requires of need | 10:5 and 16:5 refused |
| `F48-nothing-behind-a-contract/right.kt` | 5 proved | 5 proved | 10:5 refused |
| `F49-two-compilations-one-work-directory/wrong.kt`, alone | 8:25 unproved: ensures of next | 8:25 unproved: ensures of next | 8:25 unproved: ensures of next |
| `F49-two-compilations-one-work-directory/right.kt`, alone | 1 proved | 1 proved | 1 proved |
| `F49-two-compilations-one-work-directory/wrong.kt` at the same time as `right.kt`, with one work directory (`tools/race.py`, `RACE_SLOW=1.5`, eight rounds) | **proved in 3 to 7 rounds** (four series) | proved in no round; every round with the two right answers | proved in no round (twelve rounds; `RACE_SLOW` delays Lean only) |
| `F37-kotlin-contract-believed/wrong-clause.kt` | 16 proved | ten functions unproved: ensures, invariant, requires of need | 17:5, 21:5 and 25:5 refused |
| `F37-kotlin-contract-believed/right-clause.kt` | 5 proved | 5 proved | 12:5 refused |
| `F37-kotlin-contract-believed/reported-clause.kt` | four functions unproved: ensures | the same | 14:5 refused |
| `C05-property-named-mk/member-function.kt` | internal error | internal error | 19:25 unproved: ensures of madeWrong |
| `C30-reference-to-invoke/of-a-property.kt` | exception | 17:25 unproved: ensures of keptWrong | 17:25 unproved: ensures of keptWrong |
| `C36-lambda-in-initial-value-reads-a-later-property/program.kt` | exception | 6:34 refused | 6:34 refused |
| `C36-lambda-in-initial-value-reads-a-later-property/wrong.kt` | exception | 6:34 refused | 6:34 refused |
| `C36-lambda-in-initial-value-reads-a-later-property/two-values.kt` | exception | 7:34 refused | 7:34 refused |
| `C37-val-of-type-nothing/program.kt` | internal error | 1 proved | 8:18 refused |
| `C37-val-of-type-nothing/wrong.kt` | internal error | 7:35 unproved: error | 7:18 refused |
| `C37-val-of-type-nothing/with-type-int.kt` | internal error | 2 proved | 2 proved |
| `C37-val-of-type-nothing/thrown.kt` | internal error | internal error | 15:31 unproved: throw |
| `C37-val-of-type-nothing/with-type-of-a-class.kt` | internal error | internal error | 17:31 unproved: error |
| `C38-timeout-that-is-no-number/program.kt`, `timeout=abc` | exception | an error about the option | exception |
| `C38-timeout-that-is-no-number/program.kt`, `timeout=-1` | 5:1 unproved: the proof was not finished after -1 s (in some runs the stack of a thread in front of it) | an error about the option | 5:1 unproved: the proof was not finished after -1 s |
| `R09-condition-of-type-nothing/program.kt` | 10:36 refused | 1 proved | 1 proved |
| `R09-condition-of-type-nothing/wrong.kt` | 7:36 refused | 7:36 unproved: error | 7:36 unproved: error |
| `R09-condition-of-type-nothing/proved-if.kt` | 1 proved | 1 proved | 1 proved |
| `R09-condition-of-type-nothing/refused-error-in-a-part.kt` | 10:32 refused | 10:32 refused | **10:32 refused** |
| `R09-condition-of-type-nothing/wrong-error-in-a-part.kt` | 10:31 refused | 10:31 refused | 10:31 refused |
| `R10-nothing-as-lower-bound/program.kt` | 9:33 refused | 1 proved | 1 proved |
| `R10-nothing-as-lower-bound/wrong.kt` | 7:33 refused | 7:43 unproved: null check | 7:43 unproved: null check |
| `R10-nothing-as-lower-bound/proved-upper-bound.kt` | 1 proved | 1 proved | 1 proved |
| `no-error/lambda-in-an-invariant-over-a-var/program.kt` | 14:34 unproved: invariant; 10:25 unproved: ensures of rounds | the same | 3 proved |
| `no-error/lambda-in-an-invariant-over-a-var/wrong.kt` | 13:34 unproved: invariant; 9:25 unproved: ensures of rounds | the same | 9:25 unproved: ensures of rounds |
| `no-error/lambda-in-a-lambda/program.kt` | 8:25 unproved: ensures of nested | the same | 4 proved |
| `no-error/lambda-in-a-lambda/wrong.kt` | 8:25 unproved: ensures of nested | the same | 8:25 unproved: ensures of nested |
| `no-error/lambda-in-a-lambda/proved-one-level.kt` | 3 proved | 3 proved | 3 proved |

Three of these answers are given by the first four patches already, before any change of the fifth: `wrong.kt` and
`wrong-number.kt` of F48 (the change for C28) and `C30-reference-to-invoke/of-a-property.kt` (the change for C30). And one is
made worse by them: `R10-nothing-as-lower-bound/proved-upper-bound.kt` is refused at 8:33 with the first four patches, and
proved again with the fifth.

Every program of the folder was run with all five patches. The 280 runs of the programs that the folder had before (see "The
fourth patch") give what they give with four patches, each of them; the programs of this table give what the table says. No
function whose name ends in `Wrong` is proved, and no file named `wrong…` of an entry for which a change was tried. No run
reached a time limit. Each program was run once with the patches as they are, but the rounds of F49. Four files of the table
keep their error with the five patches, because the trials for C37 and R09 in this patch are the narrow ones: `thrown.kt` and
`with-type-of-a-class.kt` of C37, and the two files of R09 with `error(…)` as a part of the condition. The sixth patch is for
them.

**Still proved, or accepted, with all five patches**, because nothing in them is for their entries: `wrong` and
`wrong-class-and-constructor` of F45, and what the list under "The fourth patch" names (`wrong` of F35 and F36; `wrong.kt` and
`wrong-forms.kt` of F37; the three of F38; `wrong` of F41 and F42 with their options; `wrong` of D01; the five of D02).

Three things that the fifth patch does to programs:

- **It refuses a true program that is proved today.** `F43-function-value-over-a-var/right-assigned-before.kt`: the `var` gets
  its last object before the lambda is written. The refusal is the small form of the fix, and needs a decision (see F43).
- **It takes back a refusal of the second patch.** `R10-nothing-as-lower-bound/proved-upper-bound.kt`, see above.
- **True programs that ended with an exception are refused with a message**, not proved:
  `C36-lambda-in-initial-value-reads-a-later-property/program.kt`.

The four samples of the repository are proved with the five patches, with the functions of today: `order-book` 28, `metrics`
25, `circuit-breaker` 11, `log-merge` 13, all automatically. The lists of the functions were compared with those of a run of
the sources of today, and they are the same. The runs were made one after the other on a loaded machine; the proofs took
86 s, 39 s, 17 s and 144 s.

**The tests.** `./gradlew -p tooling check`, run in `korrekt-gradle` of a copy with all five patches, passes: the 182 tests of
the commit, and none fails. The fifth patch adds no test either.

## The sixth patch

`patches/sixth-trials.patch` applies on top of the other five. It changes `Functions.kt` of the Lean translator and nothing
else, and puts a wider change in the place of two trials of the fifth patch:

- C37: the new function `noValue`, its use in `raw` (for `throw`) and in `call` (for `error(…)`; `call` gets the wanted type
  as a parameter for it), and one line in `stmt` in the place of the block of the fifth patch;
- R09: the flag `leaving`, which `loopHeader` sets while it reads the condition of a loop, and the first line of `term`, in
  the place of the one test in `loopHeader`.

It has nothing for F45 either: the lines that were tried for it are in the entry, and in no patch.

What is printed for the programs of C37 and R09: today, with the first five patches, with all six, and by the Viper backend.

| Program (below `programs/`) | Today | With five patches | With six patches | The Viper backend |
|---|---|---|---|---|
| `C37-val-of-type-nothing/program.kt` | internal error | 1 proved | 1 proved | 8:18 refused |
| `C37-val-of-type-nothing/wrong.kt` | internal error | 7:35 unproved: error | 7:35 unproved: error | 7:18 refused |
| `C37-val-of-type-nothing/with-type-int.kt` | internal error | 2 proved | 2 proved | 2 proved |
| `C37-val-of-type-nothing/thrown.kt` | internal error | internal error | 15:31 unproved: throw | 15:31 unproved: throw |
| `C37-val-of-type-nothing/with-type-of-a-class.kt` | internal error | internal error | 17:31 unproved: error | 17:31 unproved: error |
| `R09-condition-of-type-nothing/program.kt` | 10:36 refused | 1 proved | 1 proved | 1 proved |
| `R09-condition-of-type-nothing/wrong.kt` | 7:36 refused | 7:36 unproved: error | 7:36 unproved: error | 7:36 unproved: error |
| `R09-condition-of-type-nothing/proved-if.kt` | 1 proved | 1 proved | 1 proved | 1 proved |
| `R09-condition-of-type-nothing/refused-error-in-a-part.kt` | 10:32 refused | 10:32 refused | 1 proved | **10:32 refused** |
| `R09-condition-of-type-nothing/wrong-error-in-a-part.kt` | 10:31 refused | 10:31 refused | 10:31 unproved: error | 10:31 refused |

In `thrown.kt` and `with-type-of-a-class.kt` the function with the false claim is the one that is reported (`thrownWrong`,
`unusedObjectWrong`), and the true function of the same file has no error.

Every program of the folder was run with all six patches: 329 runs with `lab.py` (two of them through `tools/prove.py`, for
F41 and F42 with their options for the compiler), the four folders of F44 with `tools/library.py`, and
`C38-timeout-that-is-no-number/program.kt` with `timeout=abc`, `timeout=-1` and `timeout=0`. Each
gives what it gives with five patches, but the four files of the table whose columns differ. No function whose name ends in
`Wrong` is proved, and no run reached a time limit. Each program was run once. The files named `wrong…` that are proved or
accepted with all six patches are those of the list under "The fifth patch": nothing in the patches is for their entries.
Four rounds of `tools/race.py` with `RACE_SLOW=1.5` (F49): `wrong.kt` is reported as proved in none, and every round has
the two right answers.

The four samples of the repository are proved with the six patches, with the functions of today: `order-book` 28, `metrics`
25, `circuit-breaker` 11, `log-merge` 13, all automatically; the lists of the functions are the same as those of a run of the
sources of today. The proofs took 48 s, 23 s, 10 s and 78 s, one after the other.

**The tests.** `./gradlew -p tooling check`, run in `korrekt-gradle` of a copy with all six patches, passes: the 182 tests of
the commit, and none fails. The 108 tests of the compiler plugin, the 12 of the Gradle plugin and the 18 of `korrekt-api` for
macOS and iOS ran; the 34 of `korrekt-pipeline` and the 10 of `korrekt-api` for the JVM came from the build cache of Gradle,
because nothing that they use is changed by this patch. The sixth patch adds no test either.
