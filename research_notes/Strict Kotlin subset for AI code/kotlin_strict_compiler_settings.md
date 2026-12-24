# Strictest Kotlin 2.5.0 compiler configuration as a baseline for AI-generated code

Scope: Kotlin 2.5.0 only (released 2026-12-02), JVM target. Research date: 2026-12-20.

How to read the labels on each finding:

- **[FH]** first-hand: I ran the real Kotlin 2.5.0 compiler. The evidence block (E01, E02, ...) holds the
  source, the command and the trimmed output. Evidence blocks sit under key question 2 unless noted.
- **[PS]** read from a primary source (link given). Web pages were read through a summarising fetch tool,
  so quoted wording should be re-checked against the page before it is quoted verbatim elsewhere.
- **[SS]** secondary source (search-result summary of a page that could not be fetched).
- **[UNVERIFIED]** not confirmed by either route.

## Key question 1: Which Kotlin 2.5.0 compiler options and language-feature switches increase strictness? (inventory from the real compiler)

### Takeaway

The Kotlin 2.5.0 JVM compiler accepts 174 options (69 JVM-specific, 98 common, 7 tool-level; 5 of them hidden
`-XX` options) and knows 461 language-feature switches. About 30 options bear on strictness: warnings as
errors, API explicitness, progressive mode, unused return values, Java nullness, opt-in, data-class, equality
and destructuring checks, compiler self-verification, run-time assertions, and `-XXLanguage` switches. There
is no option that forbids or restricts `@Suppress`, and several flags that older guides recommend are removed
or redundant in 2.5.0 and now break a `-Werror` build.

### Cited Findings

#### Method and environment

- **[FH]** Compiler under test: `kotlinc-jvm 2.5.0 (JRE 25.0.5.1+2-LTS)`, run as
  `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` straight from `kotlin-compiler-embeddable-2.5.0.jar`, the jar the
  Kotlin Toolchain 0.15.0 had already downloaded. Launcher script (paths point into the Toolchain cache):

  ```sh
  #!/bin/sh
  C="$HOME/Library/Caches/JetBrains/Kotlin/.m2.cache"
  JDK="$HOME/Library/Caches/JetBrains/Kotlin/extract.cache/<...>/jdk-25.0.5.1+2/Contents/Home"
  STDLIB="$C/org/jetbrains/kotlin/kotlin-stdlib/2.5.0/kotlin-stdlib-2.5.0.jar"
  CP="$C/org/jetbrains/kotlin/kotlin-compiler-embeddable/2.5.0/kotlin-compiler-embeddable-2.5.0.jar:$STDLIB:$C/org/jetbrains/kotlin/kotlin-reflect/1.6.10/kotlin-reflect-1.6.10.jar:$C/org/jetbrains/kotlin/kotlin-daemon-embeddable/2.5.0/kotlin-daemon-embeddable-2.5.0.jar:$C/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.0/kotlinx-coroutines-core-jvm-1.8.0.jar:$C/org/jetbrains/annotations/13.0/annotations-13.0.jar"
  exec "$JDK/bin/java" -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jdk-home "$JDK" "$@"
  ```

  Every test compile below adds `-cp kotlin-stdlib-2.5.0.jar -Xrender-internal-diagnostic-names -d <dir>`; the
  second flag is what prints the `[DIAGNOSTIC_NAME]` in each message. Lines of the form
  `=> compiler exit code N, class files: M` are added by my wrapper script.
- **[FH]** Outputs are trimmed: local paths and the compiler's echo of the offending source line are removed,
  lines are cut at 235 characters, repeated message text is shortened in a few blocks (E04, E05, E16d, E17),
  and where the same file is compiled again with another flag only the lines that change are shown (E08, E12,
  E14). Nothing else was edited.
- **[FH]** Three sources of the inventory, all taken from the 2.5.0 jar:
  1. `kotlinc -help` (standard options) and `kotlinc -X` (advanced options). The `-X` listing ends with:
     "Advanced options are non-standard and may be changed or removed without any notice."
  2. A reflection dump of every `@Argument` annotation on `K2JVMCompilerArguments`, `CommonCompilerArguments`,
     `CommonToolArguments` and `RemovedCompilerArguments` (name, default value, `deprecatedVersion`,
     `removedVersion`). This is how the hidden options were found. Counts: 69 + 98 + 7 = 174 live options,
     40 entries in `RemovedCompilerArguments`.
  3. A reflection dump of `org.jetbrains.kotlin.config.LanguageFeature` (461 entries, with `sinceVersion`,
     "enabled in progressive mode", "test only", "forces pre-release binaries") and of every diagnostic
     factory in the FIR and backend diagnostic containers (name and severity).
  `LanguageVersion.LATEST_STABLE` is 2.5; the enum already contains 2.6 and 2.7.
- **[FH]** Hidden options (not printed by `-help` or `-X`), with the description text from the annotation:
  - `-XXLanguage:[+-]FeatureName`: "Enables/disables specified language feature. Warning: this flag is not
    intended for production use. If you want to configure the language behaviour use the -language-version or
    corresponding experimental feature flags."
  - `-XXexplicit-return-types={strict|warning|disable}`: "Force the compiler to report errors on all public API
    declarations and non-local functions without an explicit return type. Use the 'warning' level to issue
    warnings instead of errors. This flag partially enables functionality of `-Xexplicit-api` flag, so please
    don't use them altogether"
  - `-XXdebug-level-compiler-checks`: "Enable debug level compiler checks. ATTENTION: these checks can slow
    compiler down or even crash it."
  - `-XXlenient-mode` (multiplatform placeholder generation) and `-XXdump-model` (test tooling): not relevant.

#### Classified inventory (strictness-relevant options only)

"Kind": *standard* = printed by `-help`; *advanced* = printed by `-X`; *hidden* = found only by reflection.
"Default" is the value in the 2.5.0 argument class or the help text. Status and exact diagnostics per option
are in the table under key question 2.

| Group | Option | Kind | Default in 2.5.0 | Effect on strictness | Evidence |
|---|---|---|---|---|---|
| Warnings | `-Werror` | standard | off | Any warning fails the build (`error: warnings found and -Werror specified`). Also counts command-line warnings such as `REDUNDANT_CLI_ARG`. Wins over `-nowarn`. | E01, E03, E17 |
| Warnings | `-Wextra` | standard | off | Runs the "extra" checkers: 13 more diagnostics observed (unreachable code, unused variables, redundant modifiers, ...). | E01, E02 |
| Warnings | `-Xwarning-level=NAME:(error/warning/disabled)` | advanced | none | Per-diagnostic severity. `warning` exempts one diagnostic from `-Werror`. Unknown names and attempts to downgrade errors are rejected. | E03 |
| Warnings | `-Xreport-all-warnings` | advanced | off | "Report all warnings even if errors are found." Without it, warnings are hidden as soon as one error exists. | E08 |
| Warnings | `-Xrender-internal-diagnostic-names` | advanced | off | Prints `[NAME]`, needed to write `-Xwarning-level` rules. | all |
| API | `-Xexplicit-api={strict/warning/disable}` | advanced | disable | Explicit visibility and explicit return types on public API. | E04, E05 |
| API | `-XXexplicit-return-types={strict/warning/disable}` | hidden | disable | Explicit return type on every non-local function (public, internal, private) and on public properties. | E05 |
| Evolution | `-progressive` | standard | off | Deprecation-cycle warnings scheduled to become errors in 2.6 are errors now. | E06 |
| Evolution | `-language-version`, `-api-version` | standard | 2.5 | 2.6 and 2.7 are accepted as experimental; 2.0 and 2.1 are no longer supported. | E06, E12 |
| Evolution | `-XXLanguage:+Feature` | hidden | none | Force-enables a single feature, including unscheduled stricter ones. | E11, E16a, E18 |
| Return values | `-Xreturn-value-checker={check/full/disable/default}` | advanced | default (= check) | `check`: ignored results of marked functions (most of the standard library). `full`: every function of the module counts as marked. | E07 |
| Java nullness | `-Xjspecify-annotations={ignore/strict/warn}` | advanced | strict | JSpecify mismatches are errors by default. | E08 |
| Java nullness | `-Xjsr305={ignore/strict/warn}`, `under-migration:...`, `@fq.name:...` | advanced | warn | `strict` turns JSR-305 type-qualifier defaults and nicknames into real Kotlin types (errors). | E08 |
| Java nullness | `-Xnullability-annotations=@<package>:{ignore/strict/warn}` | advanced | none | Per-package level for other annotation families (for example `androidx.annotation`). | E08 |
| Java nullness | `-Xno-call-assertions`, `-Xno-param-assertions`, `-Xno-receiver-assertions` | advanced | off (assertions are generated) | Turning these on removes the run-time null checks on platform values. A strict profile must leave them off. | E09 |
| Java nullness | `-Xsupport-compatqual-checker-framework-annotations={enable/disable}` | advanced | enable | Reads Checker Framework `compatqual` annotations. Not tested. | none |
| Java nullness | `-Xjdk-release=<version>` | advanced | unset | Compiles against the API of one JDK release, like `javac --release`. Not tested. | none |
| Opt-in | `-opt-in=<fq.name>` | standard | none | Module-wide opt-in. It weakens the opt-in barrier; an unresolved marker yields `OPT_IN_REQUIREMENT_MARKER_IS_UNRESOLVED`. | E10 |
| Data classes | `-Xconsistent-data-class-copy-visibility` | advanced | off | `copy()` of a data class gets the visibility of the primary constructor. | E11 |
| Equality | `-Xstrict-equality-for-structural-classes` | advanced | off | Reports `==` between data/value/enum classes that can never be equal. | E14 |
| Destructuring | `-Xname-based-destructuring={only-syntax/name-mismatch/complete}` | advanced | only-syntax | `name-mismatch` warns when `val (a, b) = x` uses names that differ from the property names. `complete` makes the short form name-based. | E16d |
| Suppression | `-Xdont-warn-on-error-suppression` | advanced | off | Removes the `ERROR_SUPPRESSION` warning. A strict profile must leave it off. | E13 |
| Self-checks | `-Xverify-ir={none/warning/error}` | advanced | none | Compiler verifies its own IR. No source-level diagnostics. | E18, E23 |
| Self-checks | `-Xcheck-phase-conditions`, `-Xvalidate-bytecode`, `-Xphases-to-validate[-before/-after]`, `-Xenable-additional-ir-checkers`, `-Xdisable-ir-checkers` | advanced | off | Same purpose: the compiler checks its own lowering phases and bytecode. | E18, E23 |
| Self-checks | `-XXdebug-level-compiler-checks` | hidden | off | "can slow compiler down or even crash it". | E18, E23 |
| Run time | `-Xassertions={always-enable/always-disable/jvm/legacy}` | advanced | legacy | With the default, `assert()` only fires when the JVM runs with `-ea`. `always-enable` makes it unconditional. | E19 |
| Concurrency | `-Xescaping-functions=<+/-><fq.name>` | advanced | none | Tunes an analysis of mutable variables captured by escaping lambdas. No observable effect in 2.5.0, because the diagnostic is gated by a test-only feature. | E15 |

- **[FH]** Options that lower safety and that a strict profile should forbid in build files: `-nowarn`,
  `-Xdont-warn-on-error-suppression`, `-Xno-call-assertions`, `-Xno-param-assertions`,
  `-Xno-receiver-assertions`, `-Xjspecify-annotations=warn|ignore`, `-Xjsr305=ignore`,
  `-Xsuppress-version-warnings`, `-Xskip-prerelease-check`, `-Xskip-metadata-version-check`,
  `-Xallow-unstable-dependencies`, `-Xsuppress-missing-builtins-error`, `-Xallow-kotlin-package`,
  `-Xassertions=always-disable`, `-XXlenient-mode`, and every `-opt-in=` entry (each one is a module-wide
  waiver). All of these names are in the 2.5.0 option list.
- **[FH]** No option forbids, restricts or audits `@Suppress`. The only options with "suppress" in their name
  are `-Xsuppress-missing-builtins-error`, `-Xsuppress-version-warnings` and `-Xdont-warn-on-error-suppression`.
  Behaviour of `@Suppress` under the strict flags is in E13.
- **[FH]** Exhaustiveness has no strictness flag left: `-Xdata-flow-based-exhaustiveness` is reported as
  redundant for language version 2.5 (E17) and the behaviour is on by default (E12). `-Xwhen-guards` is
  deprecated and does nothing (E17). `-Xwhen-expressions={indy|inline}` only selects a code-generation scheme.
- **[FH]** Feature enablers that are not strictness flags but matter for a correctness-oriented subset:
  `-Xfull-value-classes` (E16c), `-Xvalhalla-value-classes` ("Requires JVM target 28 or later and the
  '-Xjvm-enable-preview' flag"), `-Xcompanion-blocks`, `-Xcompanion-blocks-and-extensions`,
  `-Xcollection-literals`, `-Xcontext-sensitive-resolution`, `-Xexplicit-context-arguments`,
  `-Xlocal-type-aliases`, `-Xeager-lambda-analysis`, `-Xcallable-references-to-contextual`.

#### Options that appear in older documentation but are gone, renamed or no-ops in 2.5.0

- **[FH]** Removed in 2.5.0 (registry `RemovedCompilerArguments`; passing one prints
  `warning: [REMOVED_CLI_ARG] The argument '...' was removed in Kotlin 2.5.0. It has no effect.`, E17):

  | Option | Removed in | Replacement or note |
  |---|---|---|
  | `-Xtype-enhancement-improvements-strict-mode` | 2.5.0 | None needed: "It enables the features that are already on by default in every supported language version." |
  | `-Xsuppress-warning=NAME` | 2.5.0 (deprecated since 2.2.0) | `-Xwarning-level=NAME:disabled` |
  | `-Xuse-fir-experimental-checkers` | 2.5.0 (deprecated since 2.2.20) | `-Wextra` |
  | `-Xenhance-type-parameter-types-to-def-not-null` | 2.5.0 | none |
  | `-Xcontext-receivers` | 2.5.0 | context parameters (stable) |
  | `-Xnew-inference`, `-Xunrestricted-builder-inference`, `-Xinline-classes` | 2.5.0 | none |
  | `-Xfake-override-validator` | 2.5.0 | none |
  | `-Xverify-ir-visibility`, `-Xverify-ir-nested-offsets`, `-Xvalue-classes` | 2.4.20 | `-Xenable-additional-ir-checkers`; `-Xfull-value-classes` |
  | `-Xuse-k2`, `-Xir-inliner`, `-Xuse-k2-kapt`, `-Xuse-javac`, `-Xcompile-java` | 2.2.0 to 2.4.0 | none |

- **[FH]** Deprecated in 2.5.0, still accepted (`DEPRECATED_CLI_ARG`): `-Xwhen-guards`,
  `-Xmulti-dollar-interpolation`, `-Xnon-local-break-continue`, `-Xuse-fir-ic`; `-Xuse-fir-lt` since 2.4.20;
  `-Xjvm-default` since 2.2.0 (use `-jvm-default`).
- **[FH]** Accepted but redundant at language version 2.5 (`REDUNDANT_CLI_ARG`, E17): `-Xcontext-parameters`,
  `-Xdata-flow-based-exhaustiveness`, `-Xexplicit-backing-fields`, `-Xnested-type-aliases`,
  `-Xallow-holdsin-contract`, `-Xallow-condition-implies-returns-contracts`,
  `-Xallow-contracts-on-more-functions`, `-Xallow-reified-type-in-catch`, `-Xannotation-target-all`,
  `-Xannotation-default-target=param-property`, `-Xallow-returns-result-of`, `-Xintrinsic-const-evaluation`,
  `-Xname-based-destructuring=only-syntax`.
- **[FH]** All three kinds of command-line warning count for `-Werror`, so each of the flags above turns a
  `-Werror` build red (E17). `-Xwarning-level=REDUNDANT_CLI_ARG:disabled` switches the warning off (E18).
- **[PS]** The official compiler reference still documents `-Xdata-flow-based-exhaustiveness`,
  `-Xallow-contracts-on-more-functions`, `-Xallow-condition-implies-returns-contracts`,
  `-Xallow-holdsin-contract` and `-Xallow-reified-type-in-catch` as options, and does not document
  `-Xexplicit-api`, `-Xjsr305`, `-Xjspecify-annotations`, `-Xverify-ir`, `-Xreport-all-warnings`,
  `-Xconsistent-data-class-copy-visibility` or `-XXLanguage`.
  [Kotlin compiler options](https://kotlinlang.org/docs/compiler-reference.html)
- **[PS]** Language versions: "Starting with Kotlin 2.5.0, the compiler [no longer supports
  -language-version=2.0 or -language-version=2.1]"; 2.2 is deprecated with a warning.
  [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html),
  [Compatibility guide for Kotlin 2.5](https://kotlinlang.org/docs/compatibility-guide-25.html)

#### `-XXLanguage` switches (from the 2.5.0 `LanguageFeature` enum)

- **[FH]** Distribution of the 461 features by `sinceVersion`: 42 are tied to 2.5, 11 to 2.6, 60 have no
  version (unscheduled or experimental), the rest are older.
- **[FH]** What `-progressive` turns on in 2.5.0: the ten 2.6 features flagged "enabled in progressive mode".
  `ReportReificationProblemsInDnnAndFlexible`, `ForbidSamConstructorCallsWithMissingDependencySupertype`,
  `ForbidJavaClassPropertyReferences`, `ForbidNonTopLevelEagerInitialization`,
  `ReportSubclassCantCallCompanionProtectedNonStaticWithGenerics`, `ConcurrentMapPurelyImplemented`,
  `ForbidUselessTypeArgumentsIn26`, `EnforceMissingNamedArgumentsOnJavaAnnotation`, plus two JS-only ones
  (`JsIntegerDivisionCheck`, `ProhibitVarInJsModuleFile`). The eleventh 2.6 feature,
  `ExplicitContextArguments`, is not progressive. Only `ForbidJavaClassPropertyReferences` was exercised (E06).
- **[FH]** Stricter features with no version that can be force-enabled with `-XXLanguage:+Name` (accepted by
  the compiler, E11 and E18): `ErrorAboutDataClassCopyVisibilityChange`,
  `DataClassCopyRespectsConstructorVisibility`, `ForbidInferringTypeVariablesIntoEmptyIntersection`,
  `ProhibitAllMultipleDefaultsInheritedFromSupertypes`, `ForbidParenthesizedLhsInAssignments`,
  `ProhibitCallableReferencesToStaticsWithTypeArgumentsOrNullMarkInLhs`,
  `ForbidUsingParameterWithDefaultValueTypesWithInaccessibleContent`, `ProhibitComparisonOfIncompatibleClasses`,
  `ReportErrorsForComparisonOperators`, `StrictEqualsForStructuralClasses` (same as the `-X` flag).
  Only the two data-class features were shown to change a result (E11); for the others I confirmed only that
  the switch is accepted.
- **[FH]** Features marked test-only, which the command line refuses
  (`error: language feature 'X' is test-only and cannot be enabled from command line`, E15 and E16a):
  `RichErrors`, `ReportEscapingCapturedVariable`, `StrictEquals`, `ReferencesToSyntheticJavaProperties`,
  `ImplicitSignedToUnsignedIntegerConversion`.
- **[FH]** Every use of `-XXLanguage` prints an unnamed warning: "ATTENTION! This build uses unsafe internal
  compiler arguments ... This mode is not recommended for production use, as no stability/compatibility
  guarantees are given on compiler or generated code." The command-line compiler and the Kotlin Toolchain do
  not treat it as a `-Werror` failure; the Kotlin Gradle plugin does (E18, E21, E22).

### Inferences

- The compiler's strictness surface is small and mostly about hygiene: it can make existing warnings fatal,
  demand explicit signatures, and read more Java annotations. Nothing in the option list restricts which
  language constructs may be used. A "Kotlin for AI" profile therefore cannot be expressed as compiler flags
  alone; the ban list has to live in a linter or a compiler plugin.
- Three tiers of stability follow from the option kinds: standard options (safe to depend on), `-X` options
  (may change without notice, and did: more than a dozen strictness-related flags were removed, deprecated or
  made redundant by 2.5.0), and `-XX` options (explicitly "not intended for production use"). A profile should name its tier.
- Because `-Werror` also fails on redundant or removed flags, a strict configuration needs maintenance at every
  Kotlin upgrade. That is a cost, and also a useful signal that the profile is out of date.

### Gaps

- I read the released compiler jar by reflection and did not read `CommonCompilerArguments.kt`,
  `K2JVMCompilerArguments.kt` or `LanguageFeature.kt` in the GitHub repository. Comments in those sources may
  explain intent that the jar does not carry.
- Not tested: `-Xsupport-compatqual-checker-framework-annotations`, `-Xjdk-release`, `-Xno-unified-null-checks`,
  `-Xphases-to-validate*`, `-Xenable-additional-ir-checkers` with a real checker name (an unknown name was
  accepted silently).
- Nine of the ten progressive-mode features and most force-enabled `-XXLanguage` features were not exercised
  with a triggering example.
- Kotlin/JS, Kotlin/Native and Kotlin/Wasm options were not examined.

## Key question 2: For each option: status, default, exact diagnostic names, and a minimal example compiled under Kotlin 2.5.0

### Takeaway

Every strictness option was compiled against a minimal example with the real 2.5.0 compiler; the table below
gives status, default and the diagnostic names that fired, and the evidence blocks E01 to E19 hold sources and
output. Three results matter most for the profile: `-Wextra` is required to get unreachable-code and
unused-variable warnings at all, the return value checker is on by default in 2.5.0 but only covers the
module's own functions in `full` mode, and `@Suppress` silently defeats both `-Werror` and
`-Xwarning-level=...:error`.

### Cited Findings

#### Summary table

"Status" combines two things: the kind of option (standard, `-X`, `-XX`; first-hand) and what the official
documentation says about the feature behind it (link in the last column where one exists).

| Option | Status in 2.5.0 | Default | Diagnostic names produced (first-hand) | Evidence / source |
|---|---|---|---|---|
| `-Werror` | Standard option | off | none of its own; unnamed `error: warnings found and -Werror specified` | E01; [compiler reference](https://kotlinlang.org/docs/compiler-reference.html) |
| `-Wextra` | Standard option; "extra compiler checks" introduced in 2.1.0 | off | `UNREACHABLE_CODE`, `UNUSED_VARIABLE`, `VARIABLE_NEVER_READ`, `ASSIGNED_VALUE_IS_NEVER_READ`, `VARIABLE_INITIALIZER_IS_REDUNDANT`, `CAN_BE_VAL`, `REDUNDANT_VISIBILITY_MODIFIER`, `REDUNDANT_MODALITY_MODIFIER`, `REDUNDANT_RETURN_UNIT_TYPE`, `REDUNDANT_SETTER_PARAMETER_TYPE`, `REDUNDANT_SINGLE_EXPRESSION_STRING_TEMPLATE`, `USELESS_CALL_ON_NOT_NULL`, `UNUSED_ANONYMOUS_PARAMETER` | E01, E02; [What's new in 2.1.0](https://kotlinlang.org/docs/whatsnew21.html) |
| `-Xwarning-level` | `-X` option, documented | none | changes severity of the named diagnostic; `MISSING_DIAGNOSTIC_NAME`, `ERROR_SEVERITY_CHANGED` on misuse | E03; [compiler reference](https://kotlinlang.org/docs/compiler-reference.html) |
| `-Xreport-all-warnings` | `-X` option, undocumented | off | none of its own | E08 |
| `-Xexplicit-api=strict` | `-X` option; feature "Stable in 1.4" | disable | `NO_EXPLICIT_VISIBILITY_IN_API_MODE`, `NO_EXPLICIT_RETURN_TYPE_IN_API_MODE` (errors) | E04; [KEEP-0045](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0045-explicit-api-mode.md) |
| `-Xexplicit-api=warning` | same | disable | `NO_EXPLICIT_VISIBILITY_IN_API_MODE_WARNING`, `NO_EXPLICIT_RETURN_TYPE_IN_API_MODE_WARNING` | E05 |
| `-XXexplicit-return-types=strict` | Hidden `-XX` option, no documentation found | disable | `NO_EXPLICIT_RETURN_TYPE_IN_API_MODE` (and `..._WARNING` in `warning` mode) | E05 |
| `-progressive` | Standard option | off | the `_ERROR` variant of a deprecation-cycle diagnostic, for example `JAVA_CLASS_PROPERTY_REFERENCE_ERROR` instead of `..._WARNING` | E06 |
| `-Xreturn-value-checker` | `-X` option; feature Stable since 2.5.0 | `default`, which behaves as `check` | `RETURN_VALUE_NOT_USED`, `RETURN_VALUE_NOT_USED_COERCION`, `OVERRIDING_IGNORABLE_WITH_MUST_USE` (warnings) | E07; [unused return value checker](https://kotlinlang.org/docs/unused-return-value-checker.html), [features and proposals](https://kotlinlang.org/docs/kotlin-language-features-and-proposals.html) |
| `-Xjspecify-annotations` | `-X` option | strict (since 2.1.0) | strict: ordinary type errors (`NULL_FOR_NONNULL_TYPE`, `INITIALIZER_TYPE_MISMATCH`, `UNSAFE_CALL`); warn: `TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS`, `RECEIVER_NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS` | E08; [Java interop](https://kotlinlang.org/docs/java-interop.html), [What's new in 2.1.0](https://kotlinlang.org/docs/whatsnew21.html) |
| `-Xjsr305=strict` | `-X` option; docs: "The `strict` value should be considered experimental" | warn | same pair as above: warnings by default, ordinary type errors in `strict` | E08; [Java interop](https://kotlinlang.org/docs/java-interop.html) |
| `-Xnullability-annotations=@pkg:strict` | `-X` option, documented | none | same pair | E08; [compiler reference](https://kotlinlang.org/docs/compiler-reference.html) |
| `-Xno-call-assertions`, `-Xno-param-assertions`, `-Xno-receiver-assertions` | `-X` options | off | none; they remove run-time checks | E09 |
| `-opt-in` | Standard option | none | `OPT_IN_USAGE` (warning), `OPT_IN_USAGE_ERROR`, `OPT_IN_TO_INHERITANCE_ERROR`, `OPT_IN_REQUIREMENT_MARKER_IS_UNRESOLVED` | E10; [opt-in requirements](https://kotlinlang.org/docs/opt-in-requirements.html) |
| `-Xconsistent-data-class-copy-visibility` | `-X` option; migration started in 2.0.20, end not scheduled | off | without it: `DATA_CLASS_COPY_VISIBILITY_WILL_BE_CHANGED_WARNING`, `DATA_CLASS_INVISIBLE_COPY_USAGE_WARNING`; with it: `INVISIBLE_REFERENCE` (error) | E11; [What's new in 2.0.20](https://kotlinlang.org/docs/whatsnew2020.html) |
| `-Xstrict-equality-for-structural-classes` | `-X` option; "In preview" since 2.5.0 (KEEP-0456: "Phase 1: experimental in 2.5.0") | off | `INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON` (warning) | E14; [KEEP-0456](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0456-equals.md) |
| `-Xname-based-destructuring=name-mismatch` | `-X` option; `only-syntax` is Stable and default, `name-mismatch` and `complete` are Experimental | only-syntax | `DESTRUCTURING_SHORT_FORM_NAME_MISMATCH`, `DESTRUCTURING_SHORT_FORM_UNDERSCORE`, `DESTRUCTURING_SHORT_FORM_OF_NON_DATA_CLASS` (warnings) | E16d; [compiler reference](https://kotlinlang.org/docs/compiler-reference.html) |
| `-Xname-based-destructuring=complete` | same | only-syntax | `UNRESOLVED_REFERENCE`, `NAME_BASED_DESTRUCTURING_UNDERSCORE_WITHOUT_RENAMING` (errors) | E16d |
| (no option) `@Suppress` on an error | n/a | warning is on | `ERROR_SUPPRESSION` (warning; cannot itself be suppressed) | E13 |
| `-Xdont-warn-on-error-suppression` | `-X` option | off | removes `ERROR_SUPPRESSION` | E13 |
| `-Xverify-ir=error`, `-Xcheck-phase-conditions`, `-Xvalidate-bytecode`, `-XXdebug-level-compiler-checks` | `-X` / `-XX` options, undocumented | off | none on valid programs | E18, E23 |
| `-Xassertions=always-enable` | `-X` option | legacy | none; changes run-time behaviour of `assert()` | E19 |
| `-XXLanguage:+ErrorAboutDataClassCopyVisibilityChange` | Hidden, "not intended for production use" | off | `DATA_CLASS_COPY_VISIBILITY_WILL_BE_CHANGED_ERROR`, `DATA_CLASS_INVISIBLE_COPY_USAGE_ERROR` | E11 |
| `-Xdata-flow-based-exhaustiveness` | Redundant at language version 2.5 (feature Stable since 2.3.0) | on | missing branches: `NO_ELSE_IN_WHEN` (error) | E12, E17 |
| `-Xtype-enhancement-improvements-strict-mode` | Removed in 2.5.0 | n/a | `REMOVED_CLI_ARG` (warning) | E08, E17 |

- **[PS]** `-Xwarning-level` semantics as documented: "`error`: raises only the specified warning to an error.
  `warning`: emits a warning for the specified diagnostic and is enabled by default. `disabled`: suppresses
  only the specified warning module-wide", with the documented combination
  "`-Werror -Xwarning-level=DIAGNOSTIC_NAME:warning`: Raise all warnings to errors except for the specified
  ones." [Kotlin compiler options](https://kotlinlang.org/docs/compiler-reference.html)
- **[PS]** Return value checker modes as documented: "`check`: enables the checker and reports warnings for
  ignored results from marked functions (default). `full`: enables the checker, treats all functions in your
  project as marked, and reports warnings for ignored results. `disable`: disables the unused return value
  checker." [Kotlin compiler options](https://kotlinlang.org/docs/compiler-reference.html)
- **[PS]** `@MustUseReturnValues` "can be applied to a file or a class"; `@IgnorableReturnValue` marks
  functions "where ignoring the result is common and expected, such as `MutableList.add`"; a single result is
  discarded with `val _ = computeValue()`. Java annotations treated as equivalent to must-use:
  `com.google.errorprone.annotations.CheckReturnValue`, `edu.umd.cs.findbugs.annotations.CheckReturnValue`,
  `org.jetbrains.annotations.CheckReturnValue`, `org.springframework.lang.CheckReturnValue`,
  `org.jooq.CheckReturnValue`; `com.google.errorprone.annotations.CanIgnoreReturnValue` counts as ignorable.
  [Unused return value checker](https://kotlinlang.org/docs/unused-return-value-checker.html)
- **[PS]** Explicit API mode exclusions from the visibility requirement, as designed: primary constructors,
  "Properties of data classes and annotations", "Methods marked with `override`", "Property getters and
  setters". A `@PublishedApi internal` declaration needs no visibility modifier but still needs an explicit
  return type. [KEEP-0045 Explicit API mode](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0045-explicit-api-mode.md)
- **[PS]** Java nullness defaults: "JSpecify is the only supported flavor that uses `strict` report level by
  default"; for JSR-305 "The default behavior is the same to `-Xjsr305=warn`"; the built-in `@Nonnull`,
  `@Nullable` and `@CheckForNull` "are always enabled and affect the types of the annotated declarations in
  Kotlin, regardless of compiler configuration." Supported packages: `org.jetbrains.annotations`,
  `org.jspecify.annotations`, `com.android.annotations`, `android.support.annotation`, `androidx.annotation`,
  `android.annotation`, `javax.annotation`, `edu.umd.cs.findbugs.annotations`, `org.eclipse.jdt.annotation`,
  `lombok.NonNull`, `io.reactivex.rxjava3.annotations`, `io.vertx.codegen.annotations`.
  [Calling Java from Kotlin](https://kotlinlang.org/docs/java-interop.html)
- **[PS]** Platform types: "When you call methods on variables of platform types, Kotlin does not issue
  nullability errors at compile time, but the call may fail at runtime", and "the compiler does its best to
  prevent nulls from propagating far through the program, although sometimes this is impossible to eliminate
  entirely, because of generics." [Calling Java from Kotlin](https://kotlinlang.org/docs/java-interop.html)

#### E01. `-Werror`, `-Wextra`: default warnings

- **[FH]** 14 warnings fire by default; `UNREACHABLE_CODE` (line 9) and `UNUSED_VARIABLE` (line 28) appear only
  with `-Wextra`; `-Werror` fails the build and writes no class files.

`W1.kt`:

```kotlin
package w1

@Deprecated("use g") fun f(): Int = 1

fun unchecked(x: Any): List<String> = x as List<String>          // UNCHECKED_CAST

fun unreachable(): Int {
    return 1
    println("never")                                              // UNREACHABLE_CODE
}

fun senseless(s: String): Boolean = s == null                     // SENSELESS_COMPARISON

fun uselessElvis(s: String): String = s ?: "x"                    // USELESS_ELVIS

fun uselessSafeCall(s: String): Int? = s?.length                  // UNNECESSARY_SAFE_CALL

fun uselessBang(s: String): Int = s!!.length                      // UNNECESSARY_NOT_NULL_ASSERTION

fun neverSucceeds(s: String): Int = s as Int                      // CAST_NEVER_SUCCEEDS

fun uselessCast(s: String): String = s as String                  // USELESS_CAST

fun uselessIs(s: String): Boolean = s is String                   // USELESS_IS_CHECK

fun deprecatedUse(): Int = f()                                    // DEPRECATION

fun unusedVar(): Int { val a = 1; return 2 }                      // UNUSED_VARIABLE

fun divZero(): Int = 1 / 0                                        // DIVISION_BY_ZERO

enum class Color { RED, GREEN }
enum class Shape { ROUND }
fun enumCmp(c: Color, s: Shape): Boolean = (c as Any) == s

fun dupBranch(x: Int): String = when (x) { 1 -> "a"; 1 -> "b"; else -> "c" }  // DUPLICATE_BRANCH_CONDITION_IN_WHEN

fun redundantElse(c: Color): Int = when (c) { Color.RED -> 1; Color.GREEN -> 2; else -> 3 } // REDUNDANT_ELSE_IN_WHEN

open class Base { open fun m(a: Int) {} }
class Derived : Base() { override fun m(b: Int) {} }             // PARAMETER_NAME_CHANGED_ON_OVERRIDE

fun String.length2(): Int = 0
class Ext { fun foo() {} }
fun Ext.foo() {}                                                  // EXTENSION_SHADOWED_BY_MEMBER
```

```text
$ kotlinc  W1.kt
W1.kt:5:41: warning: [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
W1.kt:12:37: warning: [SENSELESS_COMPARISON] Condition is always 'false'.
W1.kt:14:41: warning: [USELESS_ELVIS] Elvis operator (?:) always returns the left operand of non-nullable type 'String'.
W1.kt:16:41: warning: [UNNECESSARY_SAFE_CALL] Unnecessary safe call on a receiver of non-null type 'String'.
W1.kt:18:36: warning: [UNNECESSARY_NOT_NULL_ASSERTION] Unnecessary non-null assertion (!!) on a non-null receiver of type 'String'.
W1.kt:20:39: warning: [CAST_NEVER_SUCCEEDS] This cast can never succeed.
W1.kt:22:40: warning: [USELESS_CAST] Cast is redundant.
W1.kt:24:37: warning: [USELESS_IS_CHECK] Check for instance is always 'true'.
W1.kt:26:28: warning: [DEPRECATION] 'fun f(): Int' is deprecated. use g.
W1.kt:30:22: warning: [DIVISION_BY_ZERO] Division by zero.
W1.kt:36:54: warning: [DUPLICATE_BRANCH_CONDITION_IN_WHEN] Duplicate branch condition in 'when'.
W1.kt:38:81: warning: [REDUNDANT_ELSE_IN_WHEN] 'when' is exhaustive so 'else' is redundant here.
W1.kt:41:41: warning: [PARAMETER_NAME_CHANGED_ON_OVERRIDE] The corresponding parameter in the supertype 'Base' is named 'a'. This may cause problems when calling this function with named arguments.
W1.kt:45:9: warning: [EXTENSION_SHADOWED_BY_MEMBER] This extension is shadowed by a member: 'fun foo(): Unit' defined in 'w1.Ext'.
=> compiler exit code 0, class files: 7
$ kotlinc -Wextra W1.kt
W1.kt:9:5: warning: [UNREACHABLE_CODE] Unreachable code.
    println("never")                                              // UNREACHABLE_CODE
W1.kt:28:28: warning: [UNUSED_VARIABLE] Variable is unused.
fun unusedVar(): Int { val a = 1; return 2 }                      // UNUSED_VARIABLE
=> compiler exit code 0, class files: 7
$ kotlinc -Werror W1.kt
error: warnings found and -Werror specified
=> compiler exit code 1, class files: 0
```

#### E02. What `-Wextra` adds in 2.5.0

- **[FH]** Diff of the output with and without `-Wextra`: 13 extra diagnostic names. The jar contains these
  extra checkers in package `fir.analysis.checkers.extra`: `CanBeValChecker`, `FirAnonymousUnusedParamChecker`,
  `FirUnusedExpressionChecker`, `RedundantModalityModifierSyntaxChecker`, `RedundantReturnUnitType`,
  `RedundantSetterParameterTypeChecker`, `RedundantSingleExpressionStringTemplateChecker`,
  `RedundantVisibilityModifierSyntaxChecker`, `UnreachableCodeChecker`, `UnusedVariableAssignmentChecker`,
  `UselessCallOnNotNullChecker`.
- **[FH]** Documentation drift: `REDUNDANT_NULLABLE`, `PLATFORM_CLASS_MAPPED_TO_KOTLIN`,
  `REDUNDANT_CALL_OF_CONVERSION_METHOD` and the array-equality check are listed as *extra* checks in the 2.1.0
  notes, but fire by default in 2.5.0 (first block of the output below).
  Contradicts [What's new in Kotlin 2.1.0](https://kotlinlang.org/docs/whatsnew21.html) for 2.5.0.
- **[FH]** No diagnostic, with or without `-Wextra`, for: an unused function parameter (`unusedParam`), an
  unused private function (`unusedPrivate`), an empty range `10..1`, a redundant `return` in a `Unit` function,
  a redundant label.

`W2.kt`:

```kotlin
package w2

public class A {                                   // REDUNDANT_VISIBILITY_MODIFIER
    final fun f(): Unit { }                        // REDUNDANT_MODALITY_MODIFIER, REDUNDANT_RETURN_UNIT_TYPE
    var p: Int = 0
        set(value: Int) { field = value }          // REDUNDANT_SETTER_PARAMETER_TYPE
}

fun canBeVal(): Int { var a = 1; return a }        // CAN_BE_VAL

fun assignedNeverRead(): Int { var a = 1; a = 2; a = 3; return 0 }   // ASSIGNED_VALUE_IS_NEVER_READ / VARIABLE_NEVER_READ

fun redundantInit(): Int { var a = 1; a = 2; return a }  // VARIABLE_INITIALIZER_IS_REDUNDANT

fun unusedExpr(x: Int) { x + 1; "abc"; { 1 } }     // UNUSED_EXPRESSION, UNUSED_LAMBDA_EXPRESSION

fun template(s: String): String = "$s"             // REDUNDANT_SINGLE_EXPRESSION_STRING_TEMPLATE

fun conv(s: String, i: Int): String = s.toString() + i.toInt()   // REDUNDANT_CALL_OF_CONVERSION_METHOD

fun arrays(a: IntArray, b: IntArray): Boolean = a == b           // ARRAY_EQUALITY_OPERATOR_CAN_BE_REPLACED_WITH_CONTENT_EQUALS

fun emptyRange(): Int { var n = 0; for (i in 10..1) n += i; return n }   // EMPTY_RANGE

fun uselessCall(l: List<Int>): List<Int> = l.orEmpty()           // USELESS_CALL_ON_NOT_NULL

fun unusedLambdaParam(): (Int) -> Int = { x -> 1 }               // UNUSED_ANONYMOUS_PARAMETER?

fun platformClass(x: java.lang.Integer): java.lang.String? = null   // PLATFORM_CLASS_MAPPED_TO_KOTLIN

fun redundantNullable(x: Int??): Int = x ?: 0                    // REDUNDANT_NULLABLE

fun unusedParam(x: Int): Int = 1                                 // (UNUSED_PARAMETER existed in K1)

private fun unusedPrivate(): Int = 1                             // (no compiler diagnostic expected)

fun redundantReturn(): Unit { return }                           // REDUNDANT_RETURN?

fun labels() { listOf(1).forEach lbl@{ println(it) } }            // REDUNDANT_LABEL_WARNING?

class Lazy1 { lateinit var s: String; init { s = "a" } }         // UNNECESSARY_LATEINIT

fun unreachable2(): Int { throw IllegalStateException(); return 1 }   // UNREACHABLE_CODE

fun elvisNull(s: String?): String? = s ?: null                   // USELESS_ELVIS_RIGHT_IS_NULL
```

```text
$ kotlinc  W2.kt
W2.kt:15:28: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'plus'.
W2.kt:15:33: warning: [UNUSED_EXPRESSION] Expression is unused.
W2.kt:15:40: warning: [UNUSED_LAMBDA_EXPRESSION] Lambda expression is never invoked. To create a scoped block, use 'run { ... }'.
W2.kt:19:41: warning: [REDUNDANT_CALL_OF_CONVERSION_METHOD] Redundant call of conversion method.
W2.kt:19:56: warning: [REDUNDANT_CALL_OF_CONVERSION_METHOD] Redundant call of conversion method.
W2.kt:21:51: warning: [ARRAY_EQUALITY_OPERATOR_CAN_BE_REPLACED_WITH_CONTENT_EQUALS] '==' on arrays compares only references. Replace '==' with 'contentEquals' to compare the arrays' contents or use '===' to remove the warning.
W2.kt:29:22: warning: [PLATFORM_CLASS_MAPPED_TO_KOTLIN] This class is not recommended for use in Kotlin. Use 'kotlin.Int' instead.
W2.kt:29:42: warning: [PLATFORM_CLASS_MAPPED_TO_KOTLIN] This class is not recommended for use in Kotlin. Use 'kotlin.String' instead.
W2.kt:31:30: warning: [REDUNDANT_NULLABLE] Redundant '?'.
W2.kt:41:15: warning: [UNNECESSARY_LATEINIT] 'lateinit' is unnecessary: definitely initialized in constructors.
W2.kt:45:40: warning: [USELESS_ELVIS_RIGHT_IS_NULL] Elvis operator (?:) is redundant if the right operand is always null.
=> compiler exit code 0, class files: 3

--- additional lines with -Wextra (diff of the two outputs) ---
> W2.kt:3:1: warning: [REDUNDANT_VISIBILITY_MODIFIER] Redundant visibility modifier.
> W2.kt:4:5: warning: [REDUNDANT_MODALITY_MODIFIER] Redundant modality modifier.
> W2.kt:4:20: warning: [REDUNDANT_RETURN_UNIT_TYPE] Redundant return 'Unit' type.
> W2.kt:6:20: warning: [REDUNDANT_SETTER_PARAMETER_TYPE] Redundant setter parameter type.
> W2.kt:9:23: warning: [CAN_BE_VAL] This 'var' property is never written to, it can be declared as 'val'.
> W2.kt:11:36: warning: [VARIABLE_NEVER_READ] Variable is never read.
> W2.kt:11:43: warning: [ASSIGNED_VALUE_IS_NEVER_READ] Assigned value is never read.
> W2.kt:11:50: warning: [ASSIGNED_VALUE_IS_NEVER_READ] Assigned value is never read.
> W2.kt:13:36: warning: [VARIABLE_INITIALIZER_IS_REDUNDANT] Initializer is redundant.
> W2.kt:17:37: warning: [REDUNDANT_SINGLE_EXPRESSION_STRING_TEMPLATE] Redundant string template.
> W2.kt:25:46: warning: [USELESS_CALL_ON_NOT_NULL] Unnecessary call on a non-null value.
> W2.kt:27:43: warning: [UNUSED_ANONYMOUS_PARAMETER] Parameter 'x: Int' is never used, consider renaming it to '_'.
> W2.kt:37:24: warning: [REDUNDANT_RETURN_UNIT_TYPE] Redundant return 'Unit' type.
> W2.kt:43:58: warning: [UNREACHABLE_CODE] Unreachable code.
```

#### E03. `-Xwarning-level`, interaction with `-Werror` and `-nowarn`

- **[FH]** `-Xwarning-level=X:error` promotes one warning; `:warning` exempts one warning from `-Werror`;
  `:disabled` removes it. `-Werror` overrides `-nowarn` (warnings are still printed and still fail). Errors
  cannot be downgraded. A removed flag fails a `-Werror` build.

`Dep.kt`:

```kotlin
package dep
@Deprecated("old") fun old(): Int = 1
fun use(): Int = old()
fun cast(x: Any): List<String> = x as List<String>
```

```text
$ kotlinc -Xwarning-level=UNCHECKED_CAST:error -Xwarning-level=DEPRECATION:disabled Dep.kt
Dep.kt:4:36: error: [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
=> compiler exit code 1, class files: 0
$ kotlinc -Werror -Xwarning-level=DEPRECATION:warning Dep.kt
error: warnings found and -Werror specified
Dep.kt:3:18: warning: [DEPRECATION] 'fun old(): Int' is deprecated. old.
Dep.kt:4:36: warning: [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
=> compiler exit code 1, class files: 0
$ kotlinc -Werror -Xwarning-level=DEPRECATION:warning -Xwarning-level=UNCHECKED_CAST:disabled Dep.kt
Dep.kt:3:18: warning: [DEPRECATION] 'fun old(): Int' is deprecated. old.
=> compiler exit code 0, class files: 1
$ kotlinc -Werror -nowarn Dep.kt
error: warnings found and -Werror specified
Dep.kt:3:18: warning: [DEPRECATION] 'fun old(): Int' is deprecated. old.
Dep.kt:4:36: warning: [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
=> compiler exit code 1, class files: 0
$ kotlinc -Xwarning-level=NO_SUCH_DIAG:error -Xwarning-level=UNRESOLVED_REFERENCE:warning Dep.kt
error: [ERROR_SEVERITY_CHANGED] Diagnostic "UNRESOLVED_REFERENCE" is an error. Changing the severity of errors is prohibited
error: [MISSING_DIAGNOSTIC_NAME] Warning with name "NO_SUCH_DIAG" does not exist
=> compiler exit code 1, class files: 0
$ kotlinc -Werror -Xsuppress-warning=DEPRECATION Dep.kt
warning: [REMOVED_CLI_ARG] The argument '-Xsuppress-warning' was removed in Kotlin 2.5.0. It has no effect.
error: warnings found and -Werror specified
=> compiler exit code 1, class files: 0
```

#### E04. `-Xexplicit-api=strict`: what it enforces and what it exempts

- **[FH]** Enforced (errors): visibility and return type on top-level functions and properties, classes,
  nested classes, companion objects, secondary constructors, members of classes, interfaces, enums and
  objects, including `const val C = 1` and `@JvmField val`. Return type also on `protected` members (even in
  a final class), on `override fun toString() = ...` and on `@PublishedApi internal fun`.
- **[FH]** Exempt (no diagnostic): `internal` and `private` declarations (lines 8, 9), local declarations
  (23, 24), functions with a block body and no return type (21), `override` without a visibility modifier (29),
  annotation parameters (36), **data class primary-constructor properties (37)**, enum entries (35), the
  primary constructor itself, property setters (46). A primary-constructor property of a *non-data* class is
  not exempt (20:23).

`Api.kt`:

```kotlin
package api

fun topLevelNoVisibility() = 42                         // public by default, no visibility, no return type
public fun explicitVisNoType() = listOf(1)              // visibility ok, return type missing
public fun explicitBoth(): Int = 1                      // ok
val topLevelProp = "x"                                  // no visibility, no type
public val explicitProp = "x"                           // type missing
internal fun internalFun() = 1                          // exempt: not public API
private fun privateFun() = 1                            // exempt

class NoVisClass {                                      // no visibility
    fun member() = 1                                    // no visibility, no return type
    val prop = 1
    constructor()                                       // secondary constructor without visibility
    constructor(x: Int)
    class Nested                                        // nested class without visibility
    companion object { fun make() = NoVisClass() }
}

public class Explicit(val ctorProp: Int, private val hidden: Int) {   // primary-constructor property without visibility
    public fun blockBody() { }                          // Unit block body: no return type needed?
    public fun localStuff(): Int {
        fun local() = 1                                 // local: exempt
        val v = 2                                       // local: exempt
        return local() + v
    }
    protected fun prot() = 1                            // protected in final class
    public override fun toString() = "Explicit"         // override: return type?
    override fun hashCode(): Int = 1                    // override without visibility
}

public open class OpenClass { protected fun protInOpen() = 1 }   // protected in open class = API

public interface Iface { fun m() = 1; val p: Int }      // interface members
public enum class E { A, B; fun f() = 1 }
public annotation class Ann(val v: Int)                  // annotation parameter
public data class D(val a: Int, val b: String)          // data class properties
public fun interface SAM { fun run(): Int }
public object Obj { const val C = 1; @JvmField val F = 2 }
public typealias T = List<Int>
typealias T2 = List<Int>
@PublishedApi internal fun published() = 1              // @PublishedApi internal
public fun getterTest(): Int = 1
public val withGetter get() = 1                         // getter without explicit type
public var mutableTop: Int = 0
    set(value) { field = value }                        // setter visibility
public fun String.ext() = length                        // extension
public val lambdaProp = { x: Int -> x + 1 }             // function-typed property inferred
```

```text
$ kotlinc -Xexplicit-api=strict Api.kt
Api.kt:3:1: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:3:5: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:4:12: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:6:1: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:6:5: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:7:12: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:11:1: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:12:5: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:12:9: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:13:5: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:13:9: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:14:5: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:15:5: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:16:5: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:17:5: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:17:24: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:17:28: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:20:23: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:27:19: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:28:25: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:32:45: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:34:26: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:34:30: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:34:39: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:35:29: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:35:33: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:38:28: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:39:21: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:39:31: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:39:48: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:39:52: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:41:1: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE]
Api.kt:42:28: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:44:12: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:47:19: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api.kt:48:12: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
=> compiler exit code 1, class files: 0
```

#### E05. `-Xexplicit-api=warning`, hidden `-XXexplicit-return-types=strict`, and `-Wextra`

- **[FH]** `warning` mode reports the same places as warnings with the `_WARNING` suffix.
- **[FH]** `-XXexplicit-return-types=strict` (without explicit API mode) requires a return type on every
  non-local function at any visibility (lines 3, 4, 5, 10, 11, 12, 19, 21) and on the public property (8), but
  not on internal or private properties (6, 7, 13) and not on local functions (15).
- **[FH]** `-Wextra` alone reports explicit `public` as `REDUNDANT_VISIBILITY_MODIFIER`; with
  `-Xexplicit-api=strict` it does not. So `-Werror -Wextra` without explicit API mode *forbids* writing
  `public`, and with explicit API mode *requires* it.
- **[FH]** Combining `-Xexplicit-api=strict` with `-XXexplicit-return-types=strict` is accepted and reports
  the union of both (run on the same file; output not repeated here), although the hidden option's help text
  says "please don't use them altogether".

`Api2.kt`:

```kotlin
package api2

fun publicNoType() = 42
internal fun internalNoType() = listOf(1)
private fun privateNoType() = "x"
internal val internalProp = mapOf(1 to "a")
private val privateProp = 1
val publicProp = 1
class C {
    fun member() = 1
    internal fun internalMember() = 1
    private fun privateMember() = 1
    private val privateVal = 2
    fun block() {
        fun local() = 1
        val l = { 1 }
        println(local() + l())
    }
    override fun toString() = "C"
}
fun unitExpr() = println("x")
```

`Api3.kt`:

```kotlin
package api3
public class P { public fun f(): Int = 1 }
public fun g(): Int = 2
```

```text
$ kotlinc -Xexplicit-api=warning Api2.kt
Api2.kt:3:1: warning: [NO_EXPLICIT_VISIBILITY_IN_API_MODE_WARNING]
Api2.kt:3:5: warning: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE_WARNING]
Api2.kt:8:1: warning: [NO_EXPLICIT_VISIBILITY_IN_API_MODE_WARNING]
Api2.kt:8:5: warning: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE_WARNING]
Api2.kt:9:1: warning: [NO_EXPLICIT_VISIBILITY_IN_API_MODE_WARNING]
Api2.kt:10:5: warning: [NO_EXPLICIT_VISIBILITY_IN_API_MODE_WARNING]
Api2.kt:10:9: warning: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE_WARNING]
Api2.kt:14:5: warning: [NO_EXPLICIT_VISIBILITY_IN_API_MODE_WARNING]
Api2.kt:19:18: warning: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE_WARNING]
Api2.kt:21:1: warning: [NO_EXPLICIT_VISIBILITY_IN_API_MODE_WARNING]
Api2.kt:21:5: warning: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE_WARNING]
=> compiler exit code 0, class files: 2
$ kotlinc -XXexplicit-return-types=strict Api2.kt
Api2.kt:3:5: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:4:14: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:5:13: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:8:5: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:10:9: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:11:18: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:12:17: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:19:18: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
Api2.kt:21:5: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE]
=> compiler exit code 1, class files: 0
$ kotlinc -Wextra Api3.kt
Api3.kt:2:1: warning: [REDUNDANT_VISIBILITY_MODIFIER] Redundant visibility modifier.
Api3.kt:2:18: warning: [REDUNDANT_VISIBILITY_MODIFIER] Redundant visibility modifier.
Api3.kt:3:1: warning: [REDUNDANT_VISIBILITY_MODIFIER] Redundant visibility modifier.
=> compiler exit code 0, class files: 2
$ kotlinc -Wextra -Xexplicit-api=strict Api3.kt
=> compiler exit code 0, class files: 2
```

#### E06. `-progressive`

- **[FH]** `"a"::javaClass` is a warning by default ("This will become an error in language version 2.6") and
  an error with `-progressive` or `-language-version 2.6`. `-progressive` together with an older language
  version prints `COMPILER_ARGUMENTS_WARNING`; language version 2.6 prints `EXPERIMENTAL_LANGUAGE_VERSION`.

`Prog.kt`:

```kotlin
package prog

fun ref1() = "a"::javaClass           // JAVA_CLASS_PROPERTY_REFERENCE: warning in 2.5, error from language version 2.6
fun ref2() = String::javaClass
```

```text
$ kotlinc  Prog.kt
Prog.kt:3:19: warning: [JAVA_CLASS_PROPERTY_REFERENCE_WARNING] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver. This will become an error in lan
Prog.kt:4:22: warning: [JAVA_CLASS_PROPERTY_REFERENCE_WARNING] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver. This will become an error in lan
=> compiler exit code 0, class files: 3
$ kotlinc -progressive Prog.kt
Prog.kt:3:19: error: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver.
Prog.kt:4:22: error: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver.
=> compiler exit code 1, class files: 0
$ kotlinc -progressive -language-version 2.4 Prog.kt
warning: [COMPILER_ARGUMENTS_WARNING] '-progressive' is meaningful only for the latest language version (2.5), while this build uses 2.4
Prog.kt:3:19: error: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver.
Prog.kt:4:22: error: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver.
=> compiler exit code 1, class files: 0
$ kotlinc -language-version 2.6 Prog.kt
warning: [EXPERIMENTAL_LANGUAGE_VERSION] Language version 2.6 is experimental, there are no backwards compatibility guarantees for new language and library features. Use the stable version 2.5 instead.
Prog.kt:3:19: error: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver.
Prog.kt:4:22: error: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver.
=> compiler exit code 1, class files: 0
```

#### E07. Unused return value checker

- **[FH]** With no flag at all, 2.5.0 reports ignored results of standard-library functions (`trim`, `map`,
  `length`, `plus`, `runCatching`); `-Xreturn-value-checker=default` and `=check` behave identically. The
  module's own functions (`compute`, `Builder.add`) are reported only in `full` mode. `MutableList.add` is
  never reported. `val _ = compute(2)` is accepted without any flag.
- **[FH]** `@file:MustUseReturnValues`, class-level `@MustUseReturnValues` and `@IgnorableReturnValue` compile
  without any opt-in. A lambda whose result is coerced to `Unit` gets the separate diagnostic
  `RETURN_VALUE_NOT_USED_COERCION`. The diagnostics are warnings; `-Werror` or
  `-Xwarning-level=RETURN_VALUE_NOT_USED:error` makes them fatal.

`Rv.kt`:

```kotlin
package rv

fun compute(x: Int): Int = x * 2                      // plain function in this module
class Builder { fun add(x: Int): Builder = this }     // fluent API

fun useAll(list: MutableList<Int>, s: String, b: Builder) {
    compute(1)                // own function result dropped
    s.trim()                  // stdlib pure function result dropped
    listOf(1, 2).map { it }   // stdlib collection op dropped
    list.add(3)               // stdlib function whose result is conventionally ignorable
    b.add(1)                  // own fluent API
    s.length                  // property read dropped
    1 + 2                     // operator result dropped
    val _ = compute(2)        // explicitly ignored (unnamed local variable, stable in 2.5)
    runCatching { compute(3) }   // Result dropped
}
```

```text
$ kotlinc -Xreturn-value-checker=default Rv.kt
Rv.kt:8:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'trim'.
Rv.kt:9:18: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'map'.
Rv.kt:12:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'length'.
Rv.kt:13:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'plus'.
Rv.kt:15:5: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'runCatching'.
=> compiler exit code 0, class files: 2
$ kotlinc -Xreturn-value-checker=disable Rv.kt
=> compiler exit code 0, class files: 2
$ kotlinc -Xreturn-value-checker=check Rv.kt
Rv.kt:8:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'trim'.
Rv.kt:9:18: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'map'.
Rv.kt:12:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'length'.
Rv.kt:13:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'plus'.
Rv.kt:15:5: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'runCatching'.
=> compiler exit code 0, class files: 2
$ kotlinc -Xreturn-value-checker=full Rv.kt
Rv.kt:7:5: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'compute'.
Rv.kt:8:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'trim'.
Rv.kt:9:18: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'map'.
Rv.kt:11:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'add'.
Rv.kt:12:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'length'.
Rv.kt:13:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'plus'.
Rv.kt:15:5: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'runCatching'.
=> compiler exit code 0, class files: 2
```

`Rv2.kt`:

```kotlin
@file:MustUseReturnValues
package rv2

fun compute(x: Int): Int = x * 2

@IgnorableReturnValue
fun log(msg: String): Boolean = msg.isNotEmpty()

interface Repo {
    fun save(x: Int): Int
    @IgnorableReturnValue fun touch(x: Int): Int
}
class RepoImpl : Repo {
    @IgnorableReturnValue override fun save(x: Int): Int = x    // makes a must-use function ignorable
    override fun touch(x: Int): Int = x                         // overriding ignorable with must-use
}

fun use(r: Repo) {
    compute(1)                              // must-use by file annotation
    log("x")                                // ignorable
    r.save(1)
    r.touch(1)
    val f: () -> Unit = { compute(5) }      // coercion to Unit of last lambda expression
    f()
    listOf(1).forEach { compute(it) }       // last expression of a Unit lambda
    if (compute(1) > 0) compute(2) else compute(3)   // branches as statements
    compute(1).let { }                       // used as receiver
}
```

```text
$ kotlinc  Rv2.kt
Rv2.kt:15:18: warning: [OVERRIDING_IGNORABLE_WITH_MUST_USE] Method 'touch' is located in a scope marked as '@MustUseReturnValues', but marked as '@IgnorableReturnValue' in parent type 'rv2.Repo' or its supertypes. Overriding ignorable
Rv2.kt:19:5: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'compute'.
Rv2.kt:21:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'save'.
Rv2.kt:23:27: warning: [RETURN_VALUE_NOT_USED_COERCION] Unused return value of 'compute'. It was coerced to 'Unit' due to a functional parameter type.
Rv2.kt:25:25: warning: [RETURN_VALUE_NOT_USED_COERCION] Unused return value of 'compute'. It was coerced to 'Unit' due to a functional parameter type.
Rv2.kt:26:25: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'compute'.
Rv2.kt:26:41: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'compute'.
=> compiler exit code 0, class files: 3
```

`Rv3.kt`:

```kotlin
package rv3

@MustUseReturnValues
class Account(val balance: Int) {
    fun withdraw(n: Int): Account = Account(balance - n)
    @IgnorableReturnValue fun audit(): Boolean = true
}

fun use(a: Account) {
    a.withdraw(1)
    a.audit()
}
```

```text
$ kotlinc  Rv3.kt
Rv3.kt:10:7: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'withdraw'.
=> compiler exit code 0, class files: 2
$ kotlinc -Xwarning-level=RETURN_VALUE_NOT_USED:error Rv3.kt
Rv3.kt:10:7: error: [RETURN_VALUE_NOT_USED] Unused return value of 'withdraw'.
=> compiler exit code 1, class files: 0
```

#### E08. Java nullness annotations: `-Xjspecify-annotations`, `-Xjsr305`, `-Xnullability-annotations`

Classpath: `jspecify-1.0.0.jar`, `jsr305-3.0.2.jar`, JetBrains `annotations-23.0.0.jar`. The two
`androidx.annotation.Recently*` annotations are local stubs with the real fully qualified names (shown below).

- **[FH]** Errors with default settings: JetBrains `@Nullable` (line 13), JSpecify `@NullMarked`/`@Nullable`
  including the type argument in `List<@Nullable String>` (18 to 21), plain JSR-305 `@Nonnull`, `@Nullable`,
  `@CheckForNull` (26 to 28).
- **[FH]** Only warnings with default settings (and invisible unless `-Xreport-all-warnings` is set, because
  errors exist): `androidx.annotation.RecentlyNullable/RecentlyNonNull` (14, 15) and the JSR-305 type-qualifier
  default `@ParametersAreNonnullByDefault` (25). `-Xjsr305=strict` and
  `-Xnullability-annotations=@androidx.annotation:strict` turn these three into errors.
- **[FH]** `-Xjspecify-annotations=warn` downgrades the JSpecify errors to warnings. `-Xjsr305=ignore` does not
  relax plain `@Nonnull`/`@Nullable` (26 to 28 stay errors).
- **[FH]** No diagnostic at any setting for the unannotated Java API (lines 8 to 10): `val s: String =
  Plain.giveNull()`, `val l: List<String> = Plain.listWithNull()`, `Plain.len(null)`.

`java/jn/Plain.java`:

```java
package jn;
import java.util.List;
public class Plain {
    public static String giveNull() { return null; }              // unannotated: platform type String!
    public static List<String> listWithNull() { return java.util.Arrays.asList("a", null); }
    public static int len(String s) { return s.length(); }        // unannotated parameter
    @org.jetbrains.annotations.Nullable public static String jbNullable() { return null; }
    @androidx.annotation.RecentlyNullable public static String recentlyNullable() { return null; }
    public static void recentlyNonNull(@androidx.annotation.RecentlyNonNull String s) { }
}
```

`java/jsp/Spec.java`:

```java
package jsp;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import java.util.List;
@NullMarked
public class Spec {
    public static @Nullable String maybe() { return null; }
    public static String never() { return "x"; }
    public static void take(String s) { }
    public static List<@Nullable String> nullableElements() { return java.util.Arrays.asList("a", null); }
}
```

`java/j305/Old.java`:

```java
package j305;
import javax.annotation.CheckForNull;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
@ParametersAreNonnullByDefault
public class Old {
    @CheckForNull public static String checkForNull() { return null; }
    @Nullable public static String nullable() { return null; }
    @Nonnull public static String nonnull() { return "x"; }
    public static void byDefault(String s) { }
    public static void explicit(@Nonnull String s) { }
}
```

`java/androidx/annotation/RecentlyNullable.java`:

```java
package androidx.annotation;
import java.lang.annotation.*;
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.METHOD, ElementType.PARAMETER, ElementType.FIELD})
public @interface RecentlyNullable {}
```

`java/androidx/annotation/RecentlyNonNull.java`:

```java
package androidx.annotation;
import java.lang.annotation.*;
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.METHOD, ElementType.PARAMETER, ElementType.FIELD})
public @interface RecentlyNonNull {}
```

`JNull.kt`:

```kotlin
package jnull

import jn.Plain
import jsp.Spec
import j305.Old

fun plain(): Int {
    val s: String = Plain.giveNull()          // platform type: compiles, NPE at run time (null assertion on the assignment)
    val l: List<String> = Plain.listWithNull() // elements are not checked at all
    Plain.len(null)                            // null into an unannotated Java parameter
    return s.length + l.size
}
fun jetbrains(): Int = Plain.jbNullable().length          // JetBrains @Nullable: always an error
fun recently(): Int = Plain.recentlyNullable().length     // androidx Recently*: warning by default
fun recently2() = Plain.recentlyNonNull(null)

fun jspecify(): Int {
    Spec.take(null)                           // @NullMarked parameter
    val a: String = Spec.maybe()              // @Nullable return
    val e: List<String> = Spec.nullableElements()   // List<@Nullable String> to List<String>
    return Spec.maybe().length + a.length + e.size
}

fun jsr305(): Int {
    Old.byDefault(null)                       // @ParametersAreNonnullByDefault (type qualifier default)
    Old.explicit(null)                        // @Nonnull parameter
    val n: String = Old.nullable()            // javax.annotation.Nullable
    return Old.checkForNull().length + n.length
}
```

```text
$ kotlinc -Xreport-all-warnings JNull.kt <the five .java files>
JNull.kt:13:42: error: [UNSAFE_CALL] Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
JNull.kt:14:23: warning: [RECEIVER_NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS] Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
JNull.kt:15:41: warning: [TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS] Java type mismatch: inferred type is 'Nothing?', but 'String' was expected.
JNull.kt:18:15: error: [NULL_FOR_NONNULL_TYPE] Null cannot be a value of a non-null type 'String'.
JNull.kt:19:26: error: [INITIALIZER_TYPE_MISMATCH] Initializer type mismatch: expected 'String', actual 'String?'.
JNull.kt:20:32: error: [INITIALIZER_TYPE_MISMATCH] Initializer type mismatch: expected 'List<String>', actual '(Mutable)List<String?>'.
JNull.kt:21:24: error: [UNSAFE_CALL] Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
JNull.kt:25:19: warning: [TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS] Java type mismatch: inferred type is 'Nothing?', but 'String' was expected.
JNull.kt:26:18: error: [NULL_FOR_NONNULL_TYPE] Null cannot be a value of a non-null type 'String'.
JNull.kt:27:25: error: [INITIALIZER_TYPE_MISMATCH] Initializer type mismatch: expected 'String', actual 'String?'.
JNull.kt:28:30: error: [UNSAFE_CALL] Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
=> compiler exit code 1, class files: 0
$ kotlinc -Xreport-all-warnings -Xjsr305=strict -Xnullability-annotations=@androidx.annotation:strict JNull.kt <the five .java files>
JNull.kt:14:47: error: [UNSAFE_CALL] Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
JNull.kt:15:41: error: [NULL_FOR_NONNULL_TYPE] Null cannot be a value of a non-null type 'String'.
JNull.kt:25:19: error: [NULL_FOR_NONNULL_TYPE] Null cannot be a value of a non-null type 'String'.
=> compiler exit code 1, class files: 0
$ kotlinc -Xreport-all-warnings -Xjspecify-annotations=warn -Xjsr305=ignore JNull.kt <the five .java files>
JNull.kt:19:21: warning: [TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS] Java type mismatch: inferred type is 'String?', but 'String' was expected.
JNull.kt:20:27: warning: [TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS] Java type mismatch: inferred type is '(Mutable)List<String?>!', but 'List<String>' was expected.
JNull.kt:21:12: warning: [RECEIVER_NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS] Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
JNull.kt:26:18: error: [NULL_FOR_NONNULL_TYPE] Null cannot be a value of a non-null type 'String'.
JNull.kt:27:25: error: [INITIALIZER_TYPE_MISMATCH] Initializer type mismatch: expected 'String', actual 'String?'.
JNull.kt:28:30: error: [UNSAFE_CALL] Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
=> compiler exit code 1, class files: 0
$ kotlinc -Xtype-enhancement-improvements-strict-mode JNull.kt <the five .java files>
warning: [REMOVED_CLI_ARG] The argument '-Xtype-enhancement-improvements-strict-mode' was removed in Kotlin 2.5.0. It has no effect. It enables the features that are already on by default in every supported language version.
=> compiler exit code 1, class files: 0
```

#### E09. Run-time null assertions on platform values

- **[FH]** The file compiles with zero diagnostics under `-Werror -Wextra`. At run time the generated
  assertion throws at the assignment or call site (`giveNull(...) must not be null`). An inferred platform
  type carries the null onward silently. A `List<String>` that contains `null` passes the assignment check and
  fails only when an element is used. With the three `-Xno-*-assertions` flags the null is assigned to a
  `String` without any check.

`JNull2.kt`:

```kotlin
package jnull2

import jn.Plain

fun takesString(s: String): Int = s.length

fun main(args: Array<String>) {
    val mode = args.firstOrNull() ?: "assign"
    try {
        when (mode) {
            "assign" -> { val s: String = Plain.giveNull(); println("assigned: $s") }       // typed as non-null
            "infer"  -> { val s = Plain.giveNull(); println("inferred platform type, value=$s") }   // stays String!
            "call"   -> println(takesString(Plain.giveNull()))                              // passed to a Kotlin non-null parameter
            "member" -> println(Plain.giveNull().length)                                    // dereference
            "list"   -> { val l: List<String> = Plain.listWithNull(); println("list ok, size=${l.size}, second=${l[1]}") }
            "listuse" -> { val l: List<String> = Plain.listWithNull(); println(l[1].length) }
        }
    } catch (e: Throwable) { println("$mode -> ${e::class.simpleName}: ${e.message}") }
}
```

```text
$ kotlinc -Werror -Wextra JNull2.kt java/jn/Plain.java java/androidx/annotation/RecentlyNullable.java java/androidx/annotation/RecentlyNonNull.java
=> compiler exit code 0, class files: 1
$ java jnull2.JNull2Kt assign
assign -> NullPointerException: giveNull(...) must not be null
$ java jnull2.JNull2Kt infer
inferred platform type, value=null
$ java jnull2.JNull2Kt call
call -> NullPointerException: giveNull(...) must not be null
$ java jnull2.JNull2Kt member
member -> NullPointerException: Cannot invoke "String.length()" because the return value of "jn.Plain.giveNull()" is null
$ java jnull2.JNull2Kt list
list ok, size=2, second=null
$ java jnull2.JNull2Kt listuse
listuse -> NullPointerException: Cannot invoke "String.length()" because the return value of "java.util.List.get(int)" is null
$ kotlinc -Xno-call-assertions -Xno-param-assertions -Xno-receiver-assertions JNull2.kt java/jn/Plain.java java/androidx/annotation/RecentlyNullable.java java/androidx/annotation/RecentlyNonNull.java
=> compiler exit code 0, class files: 1
$ java jnull2.JNull2Kt assign
assigned: null
$ java jnull2.JNull2Kt call
call -> NullPointerException: Cannot invoke "String.length()" because "s" is null
```

#### E10. Opt-in requirement annotations, `@SubclassOptInRequired`, `-opt-in`

- **[FH]** A `RequiresOptIn(level = WARNING)` marker gives `OPT_IN_USAGE` (a warning, fatal under `-Werror`);
  level `ERROR` gives `OPT_IN_USAGE_ERROR`; subclassing a class marked `@SubclassOptInRequired` gives
  `OPT_IN_TO_INHERITANCE_ERROR`. `-opt-in=<marker>` silences all of them for the module. An unused
  `@OptIn(...)` is not reported.

`Opt.kt`:

```kotlin
package opt

@RequiresOptIn(level = RequiresOptIn.Level.WARNING, message = "Unverified: not covered by the proof.")
@Retention(AnnotationRetention.BINARY)
annotation class Unverified

@RequiresOptIn(level = RequiresOptIn.Level.ERROR, message = "Trusted axiom: correctness is assumed, not checked.")
@Retention(AnnotationRetention.BINARY)
annotation class TrustedAxiom

@Unverified fun risky(): Int = 1
@TrustedAxiom fun axiom(): Int = 2

@SubclassOptInRequired(TrustedAxiom::class)
open class Core { open fun step(): Int = 0 }

class Sub : Core()                                // OPT_IN_TO_INHERITANCE_ERROR

fun caller(): Int = risky() + axiom()             // OPT_IN_USAGE (warning) + OPT_IN_USAGE_ERROR

@OptIn(TrustedAxiom::class) fun optedIn(): Int = axiom()
@TrustedAxiom fun propagated(): Int = axiom()

@OptIn(ExperimentalStdlibApi::class) fun unusedOptIn(): Int = 1
```

```text
$ kotlinc -Xreport-all-warnings Opt.kt
Opt.kt:17:13: error: [OPT_IN_TO_INHERITANCE_ERROR] This class or interface requires opt-in to be implemented: Trusted axiom: correctness is assumed, not checked.
Opt.kt:19:21: warning: [OPT_IN_USAGE] Unverified: not covered by the proof.
Opt.kt:19:31: error: [OPT_IN_USAGE_ERROR] Trusted axiom: correctness is assumed, not checked.
=> compiler exit code 1, class files: 0
$ kotlinc -opt-in=opt.TrustedAxiom -opt-in=opt.Unverified -opt-in=no.such.Marker Opt.kt
warning: [OPT_IN_REQUIREMENT_MARKER_IS_UNRESOLVED] Opt-in requirement marker 'no.such.Marker' is unresolved. Make sure it's present in the module dependencies.
=> compiler exit code 0, class files: 5
```

#### E11. Data class `copy()` visibility

- **[FH]** By default 2.5.0 only warns that `copy()` exposes a private constructor. `-progressive` does not
  change that: both gating features (`ErrorAboutDataClassCopyVisibilityChange`,
  `DataClassCopyRespectsConstructorVisibility`) have no scheduled version in the 2.5.0 enum.
  `-Xconsistent-data-class-copy-visibility` makes the call an `INVISIBLE_REFERENCE` error.
- **[PS]** The migration "starts with Kotlin 2.0.20, which issues warnings"; later stages have no version in
  the documentation. [What's new in Kotlin 2.0.20](https://kotlinlang.org/docs/whatsnew2020.html)

`Copy.kt`:

```kotlin
package copy

data class Money private constructor(val cents: Long) {
    companion object { fun of(cents: Long): Money { require(cents >= 0); return Money(cents) } }
}

fun breakInvariant(m: Money): Money = m.copy(cents = -1)     // copy() bypasses the private constructor
```

```text
$ kotlinc  Copy.kt
Copy.kt:3:18: warning: [DATA_CLASS_COPY_VISIBILITY_WILL_BE_CHANGED_WARNING] Non-public primary constructor is exposed via the generated 'copy()' method of the 'data' class.
Copy.kt:7:41: warning: [DATA_CLASS_INVISIBLE_COPY_USAGE_WARNING] This 'copy()' exposes the non-public primary constructor of a 'data class'. See the appropriate 'data class' documentation or contact the 'data class' author for migratio
=> compiler exit code 0, class files: 3
$ kotlinc -Xconsistent-data-class-copy-visibility Copy.kt
Copy.kt:7:41: error: [INVISIBLE_REFERENCE] Cannot access 'fun copy(cents: Long = ...): Money': it is private in 'copy.Money'.
=> compiler exit code 1, class files: 0
$ kotlinc -progressive Copy.kt
Copy.kt:3:18: warning: [DATA_CLASS_COPY_VISIBILITY_WILL_BE_CHANGED_WARNING] Non-public primary constructor is exposed via the generated 'copy()' method of the 'data' class.
Copy.kt:7:41: warning: [DATA_CLASS_INVISIBLE_COPY_USAGE_WARNING] This 'copy()' exposes the non-public primary constructor of a 'data class'. See the appropriate 'data class' documentation or contact the 'data class' author for migratio
=> compiler exit code 0, class files: 3
$ kotlinc -XXLanguage:+ErrorAboutDataClassCopyVisibilityChange Copy.kt
Copy.kt:3:18: error: [DATA_CLASS_COPY_VISIBILITY_WILL_BE_CHANGED_ERROR] Non-public primary constructor is exposed via the generated 'copy()' method of the 'data' class.
Copy.kt:7:41: error: [DATA_CLASS_INVISIBLE_COPY_USAGE_ERROR] This 'copy()' exposes the non-public primary constructor of a 'data class'. See the appropriate 'data class' documentation or contact the 'data class' author for migration gu
=> compiler exit code 1, class files: 0
$ kotlinc -XXLanguage:+DataClassCopyRespectsConstructorVisibility Copy.kt
Copy.kt:7:41: error: [INVISIBLE_REFERENCE] Cannot access 'fun copy(cents: Long = ...): Money': it is private in 'copy.Money'.
=> compiler exit code 1, class files: 0
```

#### E12. Exhaustiveness

- **[FH]** Errors without any flag (`NO_ELSE_IN_WHEN`): non-exhaustive `when` on a sealed type, enum, Boolean
  or nullable enum, both as expression and as statement. Data-flow-based exhaustiveness (line 21) works at
  language version 2.5 and fails at 2.2.
- **[FH]** No diagnostic: `when` over `Int` or `String` without `else` used as a statement, subject-less `when`
  without `else`, an `if / else if` chain without a final `else`, and an `else` branch on a sealed type that
  will silently absorb future subclasses.

`Exh.kt`:

```kotlin
package exh

sealed interface Shape
data class Circle(val r: Double) : Shape
data class Square(val a: Double) : Shape
data object Empty : Shape
enum class Level { LOW, MID, HIGH }

fun whenExprMissing(s: Shape): Double = when (s) { is Circle -> 1.0; is Square -> 2.0 }     // NO_ELSE_IN_WHEN (expression)
fun whenStmtMissing(l: Level) { when (l) { Level.LOW -> println("low") } }                    // NO_ELSE_IN_WHEN (statement, error since 1.7)
fun whenBool(b: Boolean) { when (b) { true -> println("t") } }
fun whenNullable(l: Level?) { when (l) { Level.LOW, Level.MID, Level.HIGH -> println("x") } }  // null branch missing
fun whenInt(x: Int) { when (x) { 1 -> println("one") } }                                      // not an algebraic subject: allowed
fun whenString(s: String) { when (s) { "a" -> println("a") } }                                // allowed
fun whenNoSubject(x: Int) { when { x > 0 -> println("pos") } }                                // allowed
fun ifChain(x: Int) { if (x > 0) println("pos") else if (x < 0) println("neg") }              // allowed: no final else
fun ifExpr(x: Int): String = if (x > 0) "pos" else if (x < 0) "neg" else "zero"
fun elseSwallows(s: Shape): Double = when (s) { is Circle -> 1.0; else -> 0.0 }               // 'else' hides future subclasses: allowed

// data-flow based exhaustiveness (2.3+): the null / Empty case was excluded before the when
fun dfa(s: Shape): Double { if (s is Empty) return 0.0; return when (s) { is Circle -> 1.0; is Square -> 2.0 } }
```

```text
$ kotlinc  Exh.kt
Exh.kt:9:41: error: [NO_ELSE_IN_WHEN] 'when' expression must be exhaustive. Add the 'Empty' branch or an 'else' branch.
Exh.kt:10:33: error: [NO_ELSE_IN_WHEN] 'when' expression must be exhaustive. Add the 'MID', 'HIGH' branches or an 'else' branch.
Exh.kt:11:28: error: [NO_ELSE_IN_WHEN] 'when' expression must be exhaustive. Add the 'false' branch or an 'else' branch.
Exh.kt:12:31: error: [NO_ELSE_IN_WHEN] 'when' expression must be exhaustive. Add the 'null' branch or an 'else' branch.
=> compiler exit code 1, class files: 0
$ kotlinc -language-version 2.2 Exh.kt
Exh.kt:21:64: error: [NO_ELSE_IN_WHEN] 'when' expression must be exhaustive. Add the 'Empty' branch or an 'else' branch.
=> compiler exit code 1, class files: 0
```

#### E13. `@Suppress` under the strict flags

- **[FH]** `@Suppress("UNCHECKED_CAST")`, `@Suppress("warnings")` and `@file:Suppress(...)` remove warnings
  before `-Werror` and `-Wextra` see them. `-Xwarning-level=UNCHECKED_CAST:error` is defeated the same way.
- **[FH]** Suppressing a compile *error* still works in 2.5.0: `@Suppress("UNSAFE_CALL")` lets `s.length`
  compile for `s: String?`, and the program throws `NullPointerException`. The compiler adds the warning
  `ERROR_SUPPRESSION`, which cannot itself be suppressed (`Sup4.kt` lists it in `@Suppress` and still gets
  it). So `-Werror`, or `-Xwarning-level=ERROR_SUPPRESSION:error`, closes this hole, and
  `-Xdont-warn-on-error-suppression` reopens it.

`Sup1.kt`:

```kotlin
package sup1

@Suppress("UNCHECKED_CAST")
fun cast(x: Any): List<String> = x as List<String>

@Suppress("warnings")
fun all(x: Any, s: String): Int { val l = x as List<String>; return l.size + (s ?: "").length }

fun inline(x: Any): Map<String, Int> {
    @Suppress("UNCHECKED_CAST") val m = x as Map<String, Int>
    return m
}
```

`Sup2.kt`:

```kotlin
@file:Suppress("UNCHECKED_CAST", "DEPRECATION", "RETURN_VALUE_NOT_USED")
package sup2

@Deprecated("old") fun old(): Int = 1
fun cast(x: Any): List<String> { old(); "a".trim(); return x as List<String> }
```

`Sup3.kt`:

```kotlin
package sup3

class Holder { private val secret: Int = 42 }

@Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
fun peek(h: Holder): Int = h.secret                  // suppressing an ERROR

@Suppress("UNSAFE_CALL")
fun len(s: String?): Int = s.length                  // suppressing a null-safety ERROR
```

`Sup4.kt`:

```kotlin
package sup4

@Suppress("UNSAFE_CALL", "ERROR_SUPPRESSION")
fun len(s: String?): Int = s.length                  // suppressing a null-safety ERROR and the warning about doing so

fun main() { try { println(len(null)) } catch (e: Throwable) { println("${e::class.simpleName}") } }
```

```text
$ kotlinc -Werror -Wextra Sup1.kt
=> compiler exit code 0, class files: 1
$ kotlinc -Werror -Wextra Sup2.kt
=> compiler exit code 0, class files: 1
$ kotlinc -Xwarning-level=UNCHECKED_CAST:error Sup1.kt
=> compiler exit code 0, class files: 1
$ kotlinc  Sup3.kt
Sup3.kt:5:31: warning: [ERROR_SUPPRESSION] Suppression of error 'INVISIBLE_REFERENCE' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PRESERVED. Please report your use case to the Kotlin issue tracker i
Sup3.kt:8:11: warning: [ERROR_SUPPRESSION] Suppression of error 'UNSAFE_CALL' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PRESERVED. Please report your use case to the Kotlin issue tracker instead:
=> compiler exit code 0, class files: 2
$ kotlinc -Werror Sup3.kt
error: warnings found and -Werror specified
=> compiler exit code 1, class files: 0
$ kotlinc -Werror -Xdont-warn-on-error-suppression Sup3.kt
=> compiler exit code 0, class files: 2
$ kotlinc -Werror Sup4.kt
error: warnings found and -Werror specified
Sup4.kt:3:11: warning: [ERROR_SUPPRESSION] Suppression of error 'UNSAFE_CALL' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PRESERVED. Please report your use case to the Kotlin issue tracker instead:
=> compiler exit code 1, class files: 0
$ kotlinc -Xdont-warn-on-error-suppression -Werror -Wextra Sup4.kt
=> compiler exit code 0, class files: 1
$ java sup4.Sup4Kt
NullPointerException
```

#### E14. Equality checks, `-Xstrict-equality-for-structural-classes`

- **[FH]** Default: errors for unrelated enums (`INCOMPATIBLE_ENUM_COMPARISON_ERROR`) and unrelated value
  classes (`EQUALITY_NOT_APPLICABLE`); warning for `===` on `Int` (`DEPRECATED_IDENTITY_EQUALS`).
  With the flag: warnings for unrelated data classes and for data class versus unrelated interface.
- **[FH]** No diagnostic at any setting: `==` between two unrelated final classes (line 13), final class versus
  unrelated interface (14), `String.equals(Int)` (18), `List<Int>.contains<Any>(String)` (19), an enum compared
  after a cast to `Any` (21). Adding `-XXLanguage:+ProhibitComparisonOfIncompatibleClasses` and
  `-XXLanguage:+ReportErrorsForComparisonOperators` changed nothing on this file.
- **[PS]** "Kotlin 2.5.0 introduces additional analysis of equality comparisons involving data classes, data
  objects, final value classes, and enum classes, collectively referred to as structural classes."
  [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)

`Eq.kt`:

```kotlin
package eq

class A
class B
interface I
enum class E1 { X }
enum class E2 { Y }
data class D1(val a: Int)
data class D2(val a: Int)
@JvmInline value class V1(val v: Int)
@JvmInline value class V2(val v: Int)

fun classes(a: A, b: B): Boolean = a == b                   // unrelated final classes
fun classIface(a: A, i: I): Boolean = a == i                // final class vs interface it does not implement
fun enums(x: E1, y: E2): Boolean = x == y                   // unrelated enums
fun data(x: D1, y: D2): Boolean = x == y                    // unrelated data classes
fun values(x: V1, y: V2): Boolean = x == y                  // unrelated value classes
fun stringInt(s: String, i: Int): Boolean = s.equals(i)     // equals(Any?) on unrelated types
fun listContains(l: List<Int>, s: String): Boolean = l.contains<Any>(s)
fun identity(a: Int, b: Int): Boolean = a === b             // identity on primitives
fun whenEnum(x: E1): Int = when (x as Any) { E2.Y -> 1; else -> 0 }
fun dataVsAny(x: D1, y: Any): Boolean = x == y              // allowed
fun dataVsIface(x: D1, i: I): Boolean = x == i
```

```text
$ kotlinc -Xreport-all-warnings Eq.kt
Eq.kt:15:36: error: [INCOMPATIBLE_ENUM_COMPARISON_ERROR] Comparison of incompatible enums 'E1' and 'E2' is always unsuccessful.
Eq.kt:17:37: error: [EQUALITY_NOT_APPLICABLE] Operator '==' cannot be applied to 'V1' and 'V2'.
Eq.kt:20:41: warning: [DEPRECATED_IDENTITY_EQUALS] Identity equality for arguments of types 'Int' and 'Int' is deprecated.
=> compiler exit code 1, class files: 0
$ kotlinc -Xreport-all-warnings -Xstrict-equality-for-structural-classes Eq.kt
Eq.kt:16:35: warning: [INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON] Comparison is always unsuccessful because 'D1' and 'D2' are incompatible types with structural equality.
Eq.kt:23:41: warning: [INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON] Comparison is always unsuccessful because 'D1' and 'I' are incompatible types with structural equality.
=> compiler exit code 1, class files: 0
```

#### E15. Captured mutable variables and initialisation order

- **[FH]** A local `var` mutated from a thread and from stored lambdas compiles without diagnostics. The
  diagnostic `ESCAPING_CAPTURED_VARIABLE` exists in 2.5.0, but its feature `ReportEscapingCapturedVariable` is
  test-only, and `-Xescaping-functions` alone has no visible effect.
- **[FH]** Forward references between property initialisers are errors (`UNINITIALIZED_VARIABLE`). Calling an
  open function from a base-class `init` block and leaking `this` from `init` are not diagnosed.

`Esc.kt`:

```kotlin
package esc

import kotlin.concurrent.thread

fun store(block: () -> Unit): () -> Unit = block
fun myEscaping(block: () -> Unit) { thread { block() } }

fun counter(): Int {
    var n = 0
    val t = thread { n++ }                      // mutable local captured by a lambda that runs concurrently
    val later = store { n += 10 }               // captured by an escaping lambda
    myEscaping { n += 100 }
    listOf(1, 2).forEach { n += it }            // in-place (inline) lambda: fine
    t.join(); later()
    return n
}
```

`Order.kt`:

```kotlin
package order

open class Base { init { hook() }; open fun hook() {} }
class Leak : Base() {
    val name: String = "set"
    override fun hook() { println(name.length) }       // runs before 'name' is initialised: NPE at run time
}
class InitOrder {
    val a: Int = b + 1                                   // uses b before its initialiser ran
    val b: Int = 5
}
class LeakThis { val x: Int; init { register(this); x = 1 } }
fun register(l: LeakThis) { println(l.x) }
val top1 = top2 + 1
val top2 = 10
```

```text
$ kotlinc -Wextra Esc.kt
=> compiler exit code 0, class files: 1
$ kotlinc -XXLanguage:+ReportEscapingCapturedVariable Esc.kt
error: language feature 'ReportEscapingCapturedVariable' is test-only and cannot be enabled from command line
=> compiler exit code 1, class files: 0
$ kotlinc -Xescaping-functions=+esc.myEscaping -Xescaping-functions=+esc.store -Xescaping-functions=+kotlin.concurrent.thread Esc.kt
=> compiler exit code 0, class files: 1
$ kotlinc -Wextra -Xreport-all-warnings Order.kt
Order.kt:9:18: error: [UNINITIALIZED_VARIABLE] Variable 'b' must be initialized.
Order.kt:14:12: error: [UNINITIALIZED_VARIABLE] Variable 'top2' must be initialized.
=> compiler exit code 1, class files: 0
```

#### E16. Experimental and newly stable language features in 2.5.0

- **[FH]** E16a: rich errors. The parser accepts `error object` and `T | E`, then reports
  `UNSUPPORTED_FEATURE: The feature "rich errors" is unsupported` and cannot find `kotlin.RichError` in the
  2.5.0 standard library. The feature switch is test-only.
- **[FH]** E16b: explicit backing fields, context parameters, `when` guards, `returns() implies`, `holdsIn`
  and conditional `returnsNotNull` contracts, the full form of name-based destructuring, unnamed local
  variables, nested type aliases and non-local `break` all compile with **no compiler flag** (contracts still
  need `@OptIn`).
- **[FH]** E16c: a multi-field `value class` without `@JvmInline` needs `-Xfull-value-classes`; identity
  comparison of such values is then an error (`FORBIDDEN_IDENTITY_EQUALS`).
- **[FH]** E16d: name-based destructuring modes. Default: swapped names in `val (age, name) = user` compile
  silently. `name-mismatch`: warnings. `complete`: the short form binds by name, so the swapped case becomes
  correct and unrelated names become errors.
- **[FH]** E16e: contracts need `@OptIn(ExperimentalContracts::class)`, the newer forms also
  `ExperimentalExtendedContracts`. `callsInPlace` is checked against the body (`WRONG_INVOCATION_KIND`,
  `LEAKED_IN_PLACE_LAMBDA`, warnings). A `returns(true) implies (s != null)` contract is **not** checked: a
  function that lies compiles without any diagnostic and the caller gets a `NullPointerException`.

`Rich.kt`:

```kotlin
package rich

error object NotFound
error class Invalid(val reason: String)

fun find(id: Int): String | NotFound = if (id == 1) "one" else NotFound
```

```text
$ kotlinc  Rich.kt
Rich.kt:3:1: error: [UNSUPPORTED_FEATURE] The feature "rich errors" is unsupported.
Rich.kt:3:7: error: [MISSING_DEPENDENCY_SUPERCLASS] Cannot access 'kotlin.RichError' which is a supertype of 'rich.NotFound'. Check your module classpath for missing or conflicting dependencies.
Rich.kt:3:7: error: [UNRESOLVED_REFERENCE] Unresolved reference '<init>'.
   ... (further follow-up errors trimmed)
$ kotlinc -XXLanguage:+RichErrors Rich.kt
error: language feature 'RichErrors' is test-only and cannot be enabled from command line
warning: [COMPILER_ARGUMENTS_WARNING] Following manually enabled features will force generation of pre-release binaries: RichErrors
=> compiler exit code 1, class files: 0
$ kotlinc -XXLanguage:+StrictEquals Clean.kt
error: language feature 'StrictEquals' is test-only and cannot be enabled from command line
=> compiler exit code 1, class files: 0
```

`Feat.kt`:

```kotlin
package feat

import kotlin.contracts.*

// --- explicit backing fields (KEEP-0430)
class Model {
    val items: List<Int>
        field = mutableListOf<Int>()
    fun add(x: Int) { items.add(x) }
}

// --- context parameters (KEEP-0367)
interface Log { fun log(s: String) }
context(l: Log) fun work(x: Int): Int { l.log("work $x"); return x }

// --- guard conditions in when
sealed interface Cmd; data class Move(val n: Int) : Cmd; data object Stop : Cmd
fun run(c: Cmd): String = when (c) { is Move if c.n > 0 -> "fwd"; is Move -> "back"; Stop -> "stop" }

// --- contracts: returns/implies, callsInPlace, holdsIn, conditional returnsNotNull
@OptIn(ExperimentalContracts::class)
fun requireNotBlank(s: String?): String {
    contract { returns() implies (s != null) }
    require(!s.isNullOrBlank()); return s
}
@OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
inline fun <R> runIf(cond: Boolean, block: () -> R): R? {
    contract { cond holdsIn block }
    return if (cond) block() else null
}
@OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
fun decode(s: String?): String? {
    contract { (s != null) implies (returnsNotNull()) }
    return s?.trim()
}

// --- name-based destructuring (KEEP-0438), full form
data class User(val name: String, val age: Int)
fun des(u: User): String { (val age, val name) = u; return "$name $age" }
fun desPositionalMismatch(u: User): String { val (age, name) = u; return "$name $age" }   // positional: names swapped silently

// --- unnamed local variable
fun ignore(): Int { val _ = listOf(1).size; return 0 }

// --- nested type alias, multi-dollar interpolation, non-local break
class Outer { typealias Id = Int; fun f(): Id = 1 }
fun firstNeg(l: List<Int>): Int { var r = 0; for (x in l) { l.forEach { if (it < 0) { r = it; break } } }; return r }
```

```text
$ kotlinc  Feat.kt
=> compiler exit code 0, class files: 8
```

`Val.kt`:

```kotlin
package valc

value class Point(val x: Int, val y: Int)            // multi-field value class without @JvmInline
value class Wrapper(val p: Point) { fun moved(): Wrapper = Wrapper(Point(p.x + 1, p.y)) }

fun id(a: Point, b: Point): Boolean = a === b        // identity on a value class
fun eq(a: Point, b: Point): Boolean = a == b
```

```text
$ kotlinc  Val.kt
Val.kt:3:1: error: [UNSUPPORTED_FEATURE] The feature "full value classes" is experimental and should be enabled explicitly. This can be done by supplying the compiler argument '-Xfull-value-classes', but note that no stability guarante
Val.kt:4:1: error: [VALUE_CLASS_WITHOUT_JVM_INLINE_ANNOTATION] Value classes without '@JvmInline' annotation are not yet supported.
=> compiler exit code 1, class files: 0
$ kotlinc -Xfull-value-classes Val.kt
Val.kt:6:39: error: [FORBIDDEN_IDENTITY_EQUALS] Identity equality for arguments of types 'Point' and 'Point' is prohibited.
=> compiler exit code 1, class files: 0
```

`Des.kt`:

```kotlin
package des

data class User(val name: String, val age: Int)
class Plain(val a: Int, val b: Int) { operator fun component1(): Int = a; operator fun component2(): Int = b }

fun swapped(u: User): String { val (age, name) = u; return "$name $age" }       // positional, names swapped
fun renamed(u: User): String { val (n, a) = u; return "$n $a" }                 // positional, unrelated names
fun underscore(u: User): String { val (_, age) = u; return "$age" }
fun nonData(p: Plain): Int { val (x, y) = p; return x + y }
fun lambda(l: List<User>): List<String> = l.map { (age, name) -> "$name $age" }
fun full(u: User): String { (val age, val name) = u; return "$name $age" }      // name-based, full form
fun positional(u: User): String { val [n, a] = u; return "$n $a" }              // explicit positional form
```

```text
$ kotlinc  Des.kt
=> compiler exit code 0, class files: 3
$ kotlinc -Xname-based-destructuring=only-syntax Des.kt
warning: [REDUNDANT_CLI_ARG] The argument '-Xname-based-destructuring=only-syntax' is redundant for the current language version 2.5.
=> compiler exit code 0, class files: 3
$ kotlinc -Xname-based-destructuring=name-mismatch Des.kt
Des.kt:6:37: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'age' differs from accessed property name 'name'.
Des.kt:6:42: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'name' differs from accessed property name 'age'.
Des.kt:7:37: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'n' differs from accessed property name 'name'.
Des.kt:7:40: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'a' differs from accessed property name 'age'.
Des.kt:8:40: warning: [DESTRUCTURING_SHORT_FORM_UNDERSCORE] This syntax will be used for name-based destructuring in a future release, and an underscore without renaming will become an error.
Des.kt:9:35: warning: [DESTRUCTURING_SHORT_FORM_OF_NON_DATA_CLASS] This syntax will be used for name-based destructuring in a future release which will stop compiling or change its meaning for non-data class 'Plain'.
Des.kt:10:52: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'age' differs from accessed property name 'name'.
Des.kt:10:57: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'name' differs from accessed property name 'age'.
=> compiler exit code 0, class files: 3
$ kotlinc -Xname-based-destructuring=complete Des.kt
Des.kt:7:37: error: [UNRESOLVED_REFERENCE] Unresolved reference 'n' for name-based destructuring on receiver of type 'User'. To use positional destructuring, use the 'val [...] = ...' syntax.
Des.kt:7:40: error: [UNRESOLVED_REFERENCE] Unresolved reference 'a' for name-based destructuring on receiver of type 'User'. To use positional destructuring, use the 'val [...] = ...' syntax.
Des.kt:8:40: error: [NAME_BASED_DESTRUCTURING_UNDERSCORE_WITHOUT_RENAMING] Underscore in name-based destructuring without renaming is forbidden.
Des.kt:9:35: error: [UNRESOLVED_REFERENCE] Unresolved reference 'x' on receiver of type 'Plain'.
Des.kt:9:38: error: [UNRESOLVED_REFERENCE] Unresolved reference 'y' on receiver of type 'Plain'.
=> compiler exit code 1, class files: 0
```

`Con.kt`:

```kotlin
package con

import kotlin.contracts.*

fun plainContract(s: String?): Boolean {
    contract { returns(true) implies (s != null) }         // classic contract
    return s != null
}

inline fun <R> runIf(cond: Boolean, block: () -> R): R? {
    contract { cond holdsIn block }                          // 2.2.20+ contract form
    return if (cond) block() else null
}

fun lying(s: String?): Boolean {
    contract { returns(true) implies (s != null) }         // the contract is NOT verified against the body
    return true
}
fun useLying(s: String?): Int = if (lying(s)) s.length else 0

fun main() { try { println(useLying(null)) } catch (e: Throwable) { println("lying contract -> ${e::class.simpleName}") } }
```

`Con2.kt`:

```kotlin
@file:OptIn(kotlin.contracts.ExperimentalContracts::class, kotlin.contracts.ExperimentalExtendedContracts::class)
package con

import kotlin.contracts.*

inline fun <R> runIf(cond: Boolean, block: () -> R): R? {
    contract { cond holdsIn block }
    return if (cond) block() else null
}
fun lying(s: String?): Boolean {
    contract { returns(true) implies (s != null) }         // the contract is NOT verified against the body
    return true
}
fun useLying(s: String?): Int = if (lying(s)) s.length else 0
fun callsTwice(block: () -> Unit) {
    contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) }
    block(); block()                                        // violates its own contract
}
fun leaks(block: () -> Unit): () -> Unit {
    contract { callsInPlace(block, InvocationKind.AT_MOST_ONCE) }
    return block                                            // leaks an "in-place" lambda
}
fun main() { try { println(useLying(null)) } catch (e: Throwable) { println("lying contract -> ${e::class.simpleName}") } }
```

```text
$ kotlinc  Con.kt
Con.kt:6:5: error: [OPT_IN_USAGE_ERROR] This declaration needs opt-in. Its usage must be marked with '@kotlin.contracts.ExperimentalContracts' or '@OptIn(kotlin.contracts.ExperimentalContracts::class)'
Con.kt:11:21: error: [OPT_IN_USAGE_ERROR] This declaration needs opt-in. Its usage must be marked with '@kotlin.contracts.ExperimentalContracts' or '@OptIn(kotlin.contracts.ExperimentalContracts::class)'
Con.kt:11:21: error: [OPT_IN_USAGE_ERROR] This declaration needs opt-in. Its usage must be marked with '@kotlin.contracts.ExperimentalExtendedContracts' or '@OptIn(kotlin.contracts.ExperimentalExtendedContracts::class)'
=> compiler exit code 1, class files: 0
$ kotlinc -Wextra Con2.kt
Con2.kt:16:16: warning: [WRONG_INVOCATION_KIND] Wrong invocation kind 'EXACTLY_ONCE' for 'block: () -> Unit' specified, the actual invocation kind is 'AT_LEAST_ONCE'.
Con2.kt:20:16: warning: [LEAKED_IN_PLACE_LAMBDA] Leaked in-place lambda 'block: () -> Unit'.
Con2.kt:21:12: warning: [LEAKED_IN_PLACE_LAMBDA] Leaked in-place lambda 'block: () -> Unit'.
=> compiler exit code 0, class files: 1
$ java con.Con2Kt
lying contract -> NullPointerException
```

#### E17. Flags that are redundant, deprecated or removed, each tried with `-Werror` on a clean file

- **[FH]** Format: `flag => [diagnostic] summary ... exit code`. The clean file is `Clean.kt` (shown in E18).

```text
-Xwhen-guards => [DEPRECATED_CLI_ARG] deprecated since 2.5.0 error: warnings found and -Werror specified exit 1
-Xmulti-dollar-interpolation => [DEPRECATED_CLI_ARG] deprecated since 2.5.0 error: warnings found and -Werror specified exit 1
-Xnon-local-break-continue => [DEPRECATED_CLI_ARG] deprecated since 2.5.0 error: warnings found and -Werror specified exit 1
-Xcontext-parameters => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xdata-flow-based-exhaustiveness => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xexplicit-backing-fields => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xnested-type-aliases => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xallow-holdsin-contract => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xallow-condition-implies-returns-contracts => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xallow-contracts-on-more-functions => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xallow-reified-type-in-catch => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xannotation-target-all => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xannotation-default-target=param-property => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xallow-returns-result-of => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xintrinsic-const-evaluation => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xname-based-destructuring=only-syntax => [REDUNDANT_CLI_ARG] redundant for language version 2.5 error: warnings found and -Werror specified exit 1
-Xcontext-receivers => [REMOVED_CLI_ARG] removed in 2.5.0, no effect error: warnings found and -Werror specified exit 1
-Xuse-fir-experimental-checkers => [REMOVED_CLI_ARG] removed in 2.5.0, no effect error: warnings found and -Werror specified exit 1
-Xnew-inference => [REMOVED_CLI_ARG] removed in 2.5.0, no effect error: warnings found and -Werror specified exit 1
-Xsuppress-warning=DEPRECATION => [REMOVED_CLI_ARG] removed in 2.5.0, no effect error: warnings found and -Werror specified exit 1
-Xtype-enhancement-improvements-strict-mode => [REMOVED_CLI_ARG] removed in 2.5.0, no effect error: warnings found and -Werror specified exit 1
-Xreturn-value-checker=check => exit 0
-Xreturn-value-checker=full => exit 0
-Xjspecify-annotations=strict => exit 0
-Xjsr305=strict => exit 0
-Xconsistent-data-class-copy-visibility => exit 0
-Xstrict-equality-for-structural-classes => exit 0
-Xfull-value-classes => exit 0
-Xcontext-sensitive-resolution => exit 0
-Xcollection-literals => exit 0
-Xlocal-type-aliases => exit 0
-Xeager-lambda-analysis => exit 0
```

#### E18. The combined flag set on a clean file; invalid values; `-XXLanguage` warnings

- **[FH]** Full first command: `-Werror -Wextra -progressive -Xexplicit-api=strict -Xreturn-value-checker=full
  -Xverify-ir=error -Xcheck-phase-conditions -Xvalidate-bytecode -XXdebug-level-compiler-checks
  -Xstrict-equality-for-structural-classes -Xconsistent-data-class-copy-visibility
  -Xname-based-destructuring=name-mismatch -Xjsr305=strict -Xjspecify-annotations=strict -Xreport-all-warnings
  -Xassertions=always-enable`. It compiles the clean file without diagnostics.
- **[FH]** Invalid values are rejected with `COMPILER_ARGUMENTS_ERROR`. The `-XXLanguage` "ATTENTION" warning
  does not fail a `-Werror` build on the command line. Force-enabling pre-release features prints
  `COMPILER_ARGUMENTS_WARNING`.

`Clean.kt`:

```kotlin
package clean

public sealed interface Expr
public data class Num(val v: Int) : Expr
public data class Add(val l: Expr, val r: Expr) : Expr

public fun eval(e: Expr): Int = when (e) {
    is Num -> e.v
    is Add -> eval(e.l) + eval(e.r)
}
public fun main() { println(eval(Add(Num(1), Num(2)))) }
```

```text
$ kotlinc -Werror -Wextra -progressive -Xexplicit-api=strict -Xreturn-value-checker=full -Xverify-ir=error -Xcheck-phase-conditions -Xvalidate-bytecode -XXdebug-level-compiler-checks -Xstrict-equality-for-structural-classes -Xconsisten
=> compiler exit code 0, class files: 4
$ kotlinc -Xverify-ir=bogus -Xexplicit-api=bogus -Xreturn-value-checker=bogus -Xjspecify-annotations=bogus Clean.kt
error: [COMPILER_ARGUMENTS_ERROR] Unsupported IR verification mode bogus
error: [COMPILER_ARGUMENTS_ERROR] Unknown value for parameter -Xexplicit-api: 'bogus'. Value should be one of {disable, strict, warning}
error: [COMPILER_ARGUMENTS_ERROR] Unknown value for parameter -Xreturn-value-checker: 'bogus'. Value should be one of {disable, check, full}
error: [COMPILER_ARGUMENTS_ERROR] Unrecognized -Xjspecify-annotations option: bogus. Possible values are 'ignore'/'warn'/'strict'
=> compiler exit code 1, class files: 0
$ kotlinc -Werror -XXLanguage:+ProhibitComparisonOfIncompatibleClasses -Xwarning-level=DEPRECATION:disabled -Xwarning-level=UNCHECKED_CAST:disabled Dep.kt
warning: ATTENTION!
This build uses unsafe internal compiler arguments:
-XXLanguage:+ProhibitComparisonOfIncompatibleClasses
This mode is not recommended for production use,
as no stability/compatibility guarantees are given on
compiler or generated code. Use it at your own risk!
=> compiler exit code 0, class files: 1
$ kotlinc -Werror -Xcontext-parameters -Xwarning-level=REDUNDANT_CLI_ARG:disabled Clean.kt
=> compiler exit code 0, class files: 4
$ kotlinc -XXLanguage:+LateinitVals -XXLanguage:+ContractSyntaxV2 Clean.kt
warning: [COMPILER_ARGUMENTS_WARNING] Following manually enabled features will force generation of pre-release binaries: LateinitVals, ContractSyntaxV2
=> compiler exit code 0, class files: 4
```

#### E19. `-Xassertions`

- **[FH]** With the default (`legacy`) and with `jvm`, a failed `assert()` is ignored unless the JVM runs with
  `-ea`. With `always-enable` it always throws.

`Asrt.kt`:

```kotlin
package asrt

fun checked(x: Int): Int { assert(x > 0) { "x must be positive" }; return x }
fun main() { try { println("returned " + checked(-1)) } catch (e: Throwable) { println("threw " + e.javaClass.simpleName + ": " + e.message) } }
```

```text
$ kotlinc -Xassertions=legacy Asrt.kt => compiler exit code 0, class files: 1
    java: returned -1  | java -ea: threw AssertionError: x must be positive
$ kotlinc -Xassertions=jvm Asrt.kt => compiler exit code 0, class files: 1
    java: returned -1  | java -ea: threw AssertionError: x must be positive
$ kotlinc -Xassertions=always-enable Asrt.kt => compiler exit code 0, class files: 1
    java: threw AssertionError: x must be positive  | java -ea: threw AssertionError: x must be positive
$ kotlinc -Xassertions=always-disable Asrt.kt => compiler exit code 0, class files: 1
    java: returned -1  | java -ea: returned -1
```

### Inferences

- `-Werror` without `-Wextra` gives a false sense of coverage: dead code after `return` or `TODO()` and unused
  locals are not even warnings by default in 2.5.0.
- The return value checker in `full` mode is the single most relevant new check for AI-written code, because
  it catches "computed the value and dropped it" in the module's own functions. Its cost is an
  `@IgnorableReturnValue` on every function whose result is legitimately optional (fluent builders, `add`-like
  functions).
- `@Suppress` is the weakest point of the compiler layer. The compiler will never report a suppressed warning,
  so the linter layer must own a rule that forbids `@Suppress` (or allows a short, reviewed list of names).
  Only the suppression of *errors* is covered by the compiler itself, through `ERROR_SUPPRESSION`.
- Contracts are an existing precedent for the "claimed, not verified" annotations the project is considering
  for Java interop: the compiler trusts `returns() implies ...` blindly (E16e). That shows both that the
  pattern fits Kotlin and why such claims need a visible marker. The opt-in mechanism (E10) can supply the
  marker: a `@RequiresOptIn(level = ERROR)` annotation such as `@TrustedAxiom` makes every use of an
  unverified claim show up at the call site or in the module's `-opt-in` list.
- `-Xname-based-destructuring=name-mismatch` is experimental but cheap, and it removes a whole bug class
  (position/name confusion) that a reviewer is unlikely to spot.

### Gaps

- Status labels come from the documentation where a page exists. For undocumented `-X` options
  (`-Xreport-all-warnings`, `-Xconsistent-data-class-copy-visibility`, `-Xverify-ir`, `-Xjsr305`,
  `-Xjspecify-annotations`, `-Xassertions`) no official stability statement was found beyond the generic
  "may be changed or removed without any notice".
- KEEP-0045 says explicit API mode also produces "KDoc warnings for public API declarations that lack KDoc".
  No such compiler diagnostic appeared in E04; whether this exists only in the IDE was not checked.
- `-Xreturn-value-checker=full` is described in the option's help text as "also enable automatic annotation
  insertion". What exactly is written into the class files, and how a consumer module sees it, was not
  examined.
- Checker Framework and Eclipse/Lombok/RxJava/Vert.x annotation families were not exercised; their default
  report levels are not stated on the documentation page.

## Key question 3: Which default warnings matter most for correctness once promoted to errors, and how many warning-level diagnostics does K2 define?

### Takeaway

The 2.5.0 compiler jar defines 224 warning-level diagnostics that can reach a JVM build, plus 47
"deprecation-cycle" diagnostics that are warnings today and errors in a later language version; about 40 of
them point at a real defect rather than at style. Because an AI author can fix style warnings at no human
cost, promoting all of them with `-Werror -Wextra` is simpler and safer than maintaining a hand-picked list.

### Cited Findings

#### How many warnings exist

- **[FH]** Count by reflection over the diagnostic containers in `kotlin-compiler-embeddable-2.5.0.jar` (every
  static `KtDiagnosticFactory*` field, with its `Severity`; deprecation-cycle factories counted separately):

  | Container | Errors | Warnings | Deprecation-cycle (warning now, error later) |
  |---|---|---|---|
  | `FirErrors` (all platforms) | 700 | 186 | 39 |
  | `FirJvmErrors` | 80 | 33 | 7 |
  | `JvmBackendErrors` | 15 | 1 | 1 |
  | `CommonBackendErrors` | 3 | 4 | 0 |
  | **Reachable from a JVM build** | **798** | **224** | **47** |
  | JS, Native, Wasm, web-common, inliner, klib serialization, actualization | 150 | 17 (+1 strong warning, +1 info) | 10 |
  | All containers | 948 (+3 syntax) | 241 | 57 |

  `Severity` in 2.5.0 has the values `INFO`, `ERROR`, `WARNING`, `FIXED_WARNING`, `STRONG_WARNING`. No
  diagnostic in the jar uses `FIXED_WARNING`. Three tail-recursion warnings are defined in both `FirErrors`
  and `CommonBackendErrors`, so the 224 JVM-reachable warnings are 221 distinct names.
- **[FH]** A small number of these never appear without a flag: at least 13 names need `-Wextra` (observed in E02), 3 need
  `-Xname-based-destructuring=name-mismatch` (E16d), 1 needs `-Xstrict-equality-for-structural-classes` (E14),
  2 need `-Xexplicit-api=warning` (E05), and `ESCAPING_CAPTURED_VARIABLE` cannot be enabled at all (E15).
- **[FH]** Command-line warnings (`REDUNDANT_CLI_ARG`, `DEPRECATED_CLI_ARG`, `REMOVED_CLI_ARG`,
  `COMPILER_ARGUMENTS_WARNING`, `EXPERIMENTAL_LANGUAGE_VERSION`) are defined outside these containers and are
  not in the count. They do count for `-Werror` (E17).

#### The warnings that indicate a likely defect

Each name below was produced first-hand by the 2.5.0 compiler in the evidence block given, unless the last
column says "not triggered". "Extra" means the warning only exists with `-Wextra`.

| Class of defect | Diagnostics | Needs | Evidence |
|---|---|---|---|
| A computed value is dropped | `RETURN_VALUE_NOT_USED`, `RETURN_VALUE_NOT_USED_COERCION`, `UNUSED_EXPRESSION`, `UNUSED_LAMBDA_EXPRESSION` | default (`full` mode for own functions) | E02, E07 |
| Code that can never run | `UNREACHABLE_CODE` | Extra | E01, E20 |
| Value computed and never read | `UNUSED_VARIABLE`, `VARIABLE_NEVER_READ`, `ASSIGNED_VALUE_IS_NEVER_READ`, `VARIABLE_INITIALIZER_IS_REDUNDANT` | Extra | E02 |
| Cast that cannot be checked or cannot succeed | `UNCHECKED_CAST`, `CAST_NEVER_SUCCEEDS`, `NUMERIC_CAST_NEVER_SUCCEEDS_BUT_CAN_BE_REPLACED_WITH_TO_CALL` | default | E01, E24 |
| The author's model of nullness or type is wrong | `SENSELESS_COMPARISON`, `SENSELESS_NULL_IN_WHEN`, `USELESS_ELVIS`, `USELESS_ELVIS_LEFT_IS_NULL`, `USELESS_ELVIS_RIGHT_IS_NULL`, `UNNECESSARY_SAFE_CALL`, `UNNECESSARY_NOT_NULL_ASSERTION`, `USELESS_IS_CHECK`, `USELESS_CALL_ON_NOT_NULL` (Extra) | default | E01, E02, E24 |
| Dead or duplicated branch | `DUPLICATE_BRANCH_CONDITION_IN_WHEN`, `REDUNDANT_ELSE_IN_WHEN` | default | E01 |
| Wrong kind of equality | `ARRAY_EQUALITY_OPERATOR_CAN_BE_REPLACED_WITH_CONTENT_EQUALS`, `DEPRECATED_IDENTITY_EQUALS`, `FORBIDDEN_IDENTITY_EQUALS_WARNING`, `INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON` (flag) | default | E02, E14, E24 |
| Identity-based concurrency primitive on a boxed value | `ATOMIC_REF_WITHOUT_CONSISTENT_IDENTITY`, `ATOMIC_REF_CALL_ARGUMENT_WITHOUT_CONSISTENT_IDENTITY` | default | E24 |
| Arithmetic | `DIVISION_BY_ZERO` (literal zero only) | default | E01 |
| Java nullness ignored | `TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS`, `RECEIVER_NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS` | default | E08 |
| Java nullness, other forms | `NULLABILITY_MISMATCH_BASED_ON_EXPLICIT_TYPE_ARGUMENTS_FOR_JAVA`, `WHEN_SUBJECT_CAN_BE_NULL_IN_JAVA`, `UNEXHAUSTIVE_WHEN_BASED_ON_JAVA_ANNOTATIONS`, `TYPE_MISMATCH_WHEN_FLEXIBILITY_CHANGES` | default | not triggered |
| A contract is violated by its own function | `WRONG_INVOCATION_KIND`, `LEAKED_IN_PLACE_LAMBDA` | default | E16e |
| A compile error was silenced | `ERROR_SUPPRESSION` | default | E13 |
| Use of an API that asks for care | `OPT_IN_USAGE` (for example `GlobalScope`), `DEPRECATION` (for example `Thread.stop`), `OVERRIDE_DEPRECATION` | default | E10, E20 |
| Declared intent not met | `NON_TAIL_RECURSIVE_CALL`, `NO_TAIL_CALLS_FOUND` (`tailrec` that is not tail-recursive), `UNNECESSARY_LATEINIT`, `CAN_BE_VAL` (Extra) | default | E02, E24 |
| Call resolves to something other than what was written | `EXTENSION_SHADOWED_BY_MEMBER`, `PARAMETER_NAME_CHANGED_ON_OVERRIDE` | default | E01 |
| Positional destructuring with the wrong names | `DESTRUCTURING_SHORT_FORM_NAME_MISMATCH` | flag | E16d |
| Encapsulation leak | `DATA_CLASS_COPY_VISIBILITY_WILL_BE_CHANGED_WARNING`, `DATA_CLASS_INVISIBLE_COPY_USAGE_WARNING` | default | E11 |
| Scheduled breakage | every `..._WARNING` deprecation-cycle diagnostic, for example `JAVA_CLASS_PROPERTY_REFERENCE_WARNING` | default | E06 |

- **[FH]** Warnings that are style only and carry no correctness signal, but will fail a `-Werror -Wextra`
  build: `REDUNDANT_VISIBILITY_MODIFIER`, `REDUNDANT_MODALITY_MODIFIER`, `REDUNDANT_RETURN_UNIT_TYPE`,
  `REDUNDANT_SETTER_PARAMETER_TYPE`, `REDUNDANT_SINGLE_EXPRESSION_STRING_TEMPLATE`, `REDUNDANT_NULLABLE`,
  `REDUNDANT_CALL_OF_CONVERSION_METHOD`, `PLATFORM_CLASS_MAPPED_TO_KOTLIN`, `USELESS_CAST`,
  `NON_FINAL_MEMBER_IN_FINAL_CLASS`, `NON_FINAL_MEMBER_IN_OBJECT`, `UNUSED_ANONYMOUS_PARAMETER` (E02, E24).
- **[FH]** Diagnostics that exist in the jar and did not fire on an obvious example in 2.5.0, with or without
  `-Wextra`: `EMPTY_RANGE` (`for (i in 10..1)`), `REDUNDANT_RETURN` (trailing `return` in a `Unit` function),
  `LABEL_NAME_CLASH` (nested lambdas with the same label). See E24. They should not be relied on.
- **[PS]** The extra checks were introduced in 2.1.0: "These are extra declaration, expression, and type
  checks that are usually not crucial for compilation", and "Extra checks are disabled by default." The 2.1.0
  table lists 15 names: `REDUNDANT_NULLABLE`, `PLATFORM_CLASS_MAPPED_TO_KOTLIN`,
  `ARRAY_EQUALITY_OPERATOR_CAN_BE_REPLACED_WITH_EQUALS`, `REDUNDANT_CALL_OF_CONVERSION_METHOD`,
  `USELESS_CALL_ON_NOT_NULL`, `REDUNDANT_SINGLE_EXPRESSION_STRING_TEMPLATE`, `UNUSED_ANONYMOUS_PARAMETER`,
  `REDUNDANT_VISIBILITY_MODIFIER`, `REDUNDANT_MODALITY_MODIFIER`, `REDUNDANT_SETTER_PARAMETER_TYPE`,
  `CAN_BE_VAL`, `ASSIGNED_VALUE_IS_NEVER_READ`, `UNUSED_VARIABLE`, `REDUNDANT_RETURN_UNIT_TYPE`,
  `UNREACHABLE_CODE`. [What's new in Kotlin 2.1.0](https://kotlinlang.org/docs/whatsnew21.html)
  Conflict with first-hand results for 2.5.0 (E02): four of these now fire without `-Wextra`
  (`REDUNDANT_NULLABLE`, `PLATFORM_CLASS_MAPPED_TO_KOTLIN`, `REDUNDANT_CALL_OF_CONVERSION_METHOD` and the array
  check, whose name is now `ARRAY_EQUALITY_OPERATOR_CAN_BE_REPLACED_WITH_CONTENT_EQUALS`), and `-Wextra` has
  gained `VARIABLE_NEVER_READ` and `VARIABLE_INITIALIZER_IS_REDUNDANT`. The 2.5.0 compiler is the authority.

#### E24. Further warnings probed with `-Wextra`

`W3.kt`:

```kotlin
package w3

import java.util.concurrent.atomic.AtomicReference

fun emptyRange(): Int { var s = 0; for (i in 10..1) s += i; return s }             // EMPTY_RANGE?
tailrec fun notTail(n: Int): Int = if (n == 0) 0 else 1 + notTail(n - 1)          // NON_TAIL_RECURSIVE_CALL
tailrec fun noTailCalls(n: Int): Int = n + 1                                       // NO_TAIL_CALLS_FOUND
fun castRelyingOnNull(x: Int?): String = x as String                              // ?
fun safeCastRelyingOnNull(x: Int?): String? = x as? String                        // ?
fun impossibleIs(x: Int): Boolean = (x as Any) is String && x is Number           // USELESS_IS_CHECK
fun nullInWhen(x: Int): Int = when (x) { null -> 0; else -> 1 }                   // SENSELESS_NULL_IN_WHEN
class Final { open fun f(): Int = 1 }                                              // NON_FINAL_MEMBER_IN_FINAL_CLASS
object Obj { open fun f(): Int = 1 }                                               // NON_FINAL_MEMBER_IN_OBJECT
fun atomicInt(): Boolean { val r = AtomicReference<Int>(1000); return r.compareAndSet(1000, 2000) }  // ATOMIC_REF_WITHOUT_CONSISTENT_IDENTITY
fun boxedIdentity(a: Int?, b: Int?): Boolean = a === b                            // IMPLICIT_BOXING_IN_IDENTITY_EQUALS?
fun elvisLeftNull(): Int = null ?: 1                                               // USELESS_ELVIS_LEFT_IS_NULL
fun redundantReturn() { println("x"); return }                                     // REDUNDANT_RETURN?
fun notNullOnLambda(): Int = { 1 }!!()                                             // NOT_NULL_ASSERTION_ON_LAMBDA_EXPRESSION
fun labelClash(): Int { run a@{ run a@{ return@a } }; return 1 }                  // LABEL_NAME_CLASH
fun javaEnumNullable(): Int = when (Thread.currentThread().state) { Thread.State.NEW -> 0; else -> 1 }
sealed class Shape { class Circle : Shape() }
open class Outer2 { }
fun numericCast(x: Int): Long = x as Long                                          // NUMERIC_CAST_NEVER_SUCCEEDS / CAST_NEVER_SUCCEEDS
fun literalCast(): Long = 1 as Long                                                // INTEGER_LITERAL_CAST_INSTEAD_OF_TO_CALL
class Lazy1 { val a = b(); private fun b() = c; private val c = 1 }               // order-dependent init?
```

```text
$ kotlinc -Wextra -Xreport-all-warnings W3.kt
W3.kt:8:44: warning: [CAST_NEVER_SUCCEEDS] This cast can never succeed.
W3.kt:9:49: warning: [CAST_NEVER_SUCCEEDS] This cast can never succeed.
W3.kt:10:61: warning: [USELESS_IS_CHECK] Check for instance is always 'true'.
W3.kt:11:42: warning: [SENSELESS_NULL_IN_WHEN] Expression under 'when' is never equal to null.
W3.kt:12:15: warning: [NON_FINAL_MEMBER_IN_FINAL_CLASS] 'open' has no effect on a final class.
W3.kt:13:14: warning: [NON_FINAL_MEMBER_IN_OBJECT] 'open' has no effect on object.
W3.kt:14:71: warning: [ATOMIC_REF_WITHOUT_CONSISTENT_IDENTITY] This call may have inconsistent results because 'AtomicReference' uses identity equality and 'Int' does not have a consistent identity. Consider using 'AtomicInteger' inste
W3.kt:14:87: warning: [ATOMIC_REF_CALL_ARGUMENT_WITHOUT_CONSISTENT_IDENTITY] This call may have inconsistent results because the type of this argument, 'Int', does not have a consistent identity.
W3.kt:14:93: warning: [ATOMIC_REF_CALL_ARGUMENT_WITHOUT_CONSISTENT_IDENTITY] This call may have inconsistent results because the type of this argument, 'Int', does not have a consistent identity.
W3.kt:15:48: warning: [FORBIDDEN_IDENTITY_EQUALS_WARNING] Identity equality for arguments of types 'Int?' and 'Int?' is prohibited.
W3.kt:16:28: warning: [USELESS_ELVIS_LEFT_IS_NULL] Elvis operator (?:) is redundant if the left operand is always null.
W3.kt:18:35: warning: [NOT_NULL_ASSERTION_ON_LAMBDA_EXPRESSION] Non-null assertion (!!) called on a lambda expression.
W3.kt:23:35: warning: [NUMERIC_CAST_NEVER_SUCCEEDS_BUT_CAN_BE_REPLACED_WITH_TO_CALL] This cast can never succeed. Use 'toLong' to perform numeric conversion.
W3.kt:24:29: warning: [NUMERIC_CAST_NEVER_SUCCEEDS_BUT_CAN_BE_REPLACED_WITH_TO_CALL] This cast can never succeed. Use 'toLong' to perform numeric conversion.
W3.kt:6:1: warning: [NO_TAIL_CALLS_FOUND] A function is marked as tail-recursive but no tail calls are found.
W3.kt:6:59: warning: [NON_TAIL_RECURSIVE_CALL] Recursive call is not a tail call.
W3.kt:7:1: warning: [NO_TAIL_CALLS_FOUND] A function is marked as tail-recursive but no tail calls are found.
=> compiler exit code 0, class files: 8
```

### Inferences

- For human teams the usual advice is to promote a curated list, because style warnings cause friction. For
  AI-written code the trade-off inverts: fixing `REDUNDANT_MODALITY_MODIFIER` costs the model one edit, and a
  blanket `-Werror` removes the need to audit the list at every compiler upgrade. The only warnings worth
  exempting are the ones a project cannot fix itself, typically `DEPRECATION` from a dependency
  (`-Xwarning-level=DEPRECATION:warning`).
- The "author's model is wrong" group deserves special attention with AI authors. `USELESS_ELVIS`,
  `UNNECESSARY_SAFE_CALL` and `SENSELESS_COMPARISON` mean the code was written under a wrong belief about a
  type. That is exactly the kind of signal that separates plausible-looking code from understood code.
- Several promising diagnostics are narrower than their names suggest: `DIVISION_BY_ZERO` needs a literal
  zero, `EMPTY_RANGE` did not fire, and the unused-code family stops at local variables (no unused parameter,
  no unused private function). The linter layer has to cover the rest.

### Gaps

- The count comes from static fields found by reflection. Diagnostics created by compiler plugins, by the
  command-line argument validator, or reported only inside the IDE are not included.
- The Java-interop warnings in the "other forms" row, `MISSING_BRANCH_FOR_NON_ABSTRACT_SEALED_CLASS`,
  `IMPLICIT_PROPERTY_TYPE_MAKES_BEHAVIOR_ORDER_DEPENDANT`, `MUTABLE_PROPERTY_WITH_CAPTURED_TYPE` and
  `UNSAFE_CAST_RELYING_ON_NULL` exist in the jar but were not triggered, so their exact scope is unverified.
- No public statement was found on how many K2 warnings exist or on a recommended set to promote.

## Key question 4: Which experimental or upcoming Kotlin language features bear on correctness, and has JetBrains said anything about language design for AI-generated code?

### Takeaway

Of the correctness features in the pipeline, only the unused return value checker and name-based
destructuring reached Stable in 2.5.0; full value classes and strict equality are experimental previews, and
rich errors, the captured-variable check, deep immutability, refinement types and lifetimes cannot be used
in 2.5.0 at all. I found no official JetBrains statement that Kotlin's language design is being steered
towards AI-generated code: the public material is survey and benchmark data that argues the existing type
system already helps.

### Cited Findings

#### Status of each feature

"Official status" is from the Kotlin documentation or the KEEP. "In the 2.5.0 compiler" is first-hand.

| Feature | Official status | In the 2.5.0 compiler (first-hand) | Why it matters for correctness |
|---|---|---|---|
| Unused return value checker (KEEP-0412, KT-12719) | Stable in 2.5.0, "now enabled by default in `check` mode" | On by default; `full` mode behind `-Xreturn-value-checker=full` (E07) | Dropped results, including dropped error values |
| Name-based destructuring | Stable in 2.5.0 (syntax); `name-mismatch` and `complete` modes Experimental | Full form `(val age, val name) = u` compiles without a flag; migration warnings behind a flag (E16b, E16d) | Removes position/name mix-ups |
| Strict equality for structural classes (KEEP-0456, KT-83683) | In preview since 2.5.0; "Phase 1: experimental in 2.5.0" | Warning `INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON` behind `-Xstrict-equality-for-structural-classes` (E14) | Comparisons that are always false |
| Full (multi-field) value classes (KEEP-0454, KT-77734) | In preview since 2.5.0; KEEP status "Experimental (phase I) in 2.5" | Behind `-Xfull-value-classes`; `var` and backing fields rejected, no `copy`, `===` forbidden, mutable field types accepted (E16c, E16f) | Shallow immutability and no identity, enforced by the compiler |
| Immutability (KT-77734) | "Exploration and design" | Nothing beyond value classes | Deep immutability is not available |
| Rich errors (KEEP-0441, KEEP-0462, KT-68296) | KEEP discussion; "Design review" / "Public discussion"; no target version | Syntax is parsed, then `UNSUPPORTED_FEATURE`; switch is test-only; no `kotlin.RichError` in the standard library (E16a) | Typed, non-ignorable error results without exceptions |
| Mutable variable captured by an escaping lambda (KEEP-0463, KT-15514) | Public discussion | Diagnostic `ESCAPING_CAPTURED_VARIABLE` exists; its switch is test-only (E15) | Data races on captured locals |
| Contracts: `returns() implies`, `holdsIn`, conditional `returnsNotNull`, `returnsResultOf` | No status page read | No compiler flag needed, but `@OptIn(ExperimentalContracts::class)` (and `ExperimentalExtendedContracts` for the newer forms) is still required; `implies` is trusted, not verified (E16b, E16e) | Unverified claims that smart casts rely on |
| Data-flow-based exhaustiveness (KEEP-0442) | Stable in 2.3.0 | On by default (E12) | Fewer `else` branches that hide cases |
| Guard conditions in `when` | Stable in 2.2.0 | No flag needed (E16b) | Neutral |
| Context parameters | Stable in 2.4.0 | No flag needed (E16b) | Makes capabilities (logger, transaction, clock) explicit in signatures |
| Explicit backing fields | Stable in 2.4.0 | No flag needed (E16b) | Read-only public type over a private mutable field |
| `@SubclassOptInRequired` | Stable in 2.1.0 | Works (E10) | Controls who may implement an interface |
| Refinement types | "postpone[d] ... indefinitely" | Nothing | Would have been the in-language route to value constraints |
| Local lifetimes / `local` modifier | "research in progress" | Nothing | Would restrict escaping references |
| Purity, effects, ownership, checked exceptions, full union types | Not on the proposals page; union types and checked exceptions are named non-goals of rich errors | No matching entry among the 461 language features | Not planned in any public document I found |

- **[PS]** Unused return value checker: Stable; the 2.5.0 notes say it is "now enabled by default in `check`
  mode", and Gradle gets `returnValueCheckerMode` and `returnValueCheckerModeForTests`.
  [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html),
  [Kotlin language features and proposals](https://kotlinlang.org/docs/kotlin-language-features-and-proposals.html)
- **[PS]** The proposals page lists "Support immutability" (KT-77734) under exploration and design; Rich
  Errors (KEEP-0441, KT-68296) under KEEP discussion; full value classes (KEEP-0454), strict equality
  (KEEP-0456), companion blocks and extensions (KEEP-0449), collection literals (KEEP-0416) and
  context-sensitive resolution as "in preview"; name-based destructuring, the unused return value checker,
  context parameters (2.4.0), explicit backing fields (2.4.0), data-flow exhaustiveness (2.3.0), guard
  conditions (2.2.0) and `@SubclassOptInRequired` (2.1.0) as Stable; context receivers as revoked. It has no
  entry for union types, effects, ownership or purity.
  [Kotlin language features and proposals](https://kotlinlang.org/docs/kotlin-language-features-and-proposals.html)
- **[PS]** Rich errors, motivation KEEP: status "Design review", no timeline; non-goals include full union
  types and checked exceptions. Design KEEP-0462: status "Public discussion", no target version and no
  compiler flag; ignored error results would be reported through the unused return value checker.
  [KEEP-0441](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0441-rich-errors-motivation.md),
  [KEEP-0462](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0462-rich-errors.md)
- **[PS]** The only trace of rich errors in the 2.5.0 release documents is a compatibility note: `error` is
  now parsed as a soft-keyword modifier (KTLC-420).
  [Compatibility guide for Kotlin 2.5](https://kotlinlang.org/docs/compatibility-guide-25.html)
- **[PS]** Immutability plan: multi-field value classes first, then "copy vars", deep immutability later.
  "Deep immutability is currently not supported in Kotlin in any shape or form besides manual user control."
  [KEEP-0453](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0453-better-immutability-value-classes-motivation.md)
- **[PS]** Multi-field value classes: status "Experimental (phase I) in 2.5"; they are "shallow immutable",
  the proposal's own example holds a `MutableMap`; "the `===` operator is forbidden on MFVCs"; extra stored
  properties and delegated properties are disallowed; "MFVCs do not support positional-based destructuring by
  default"; deep immutability is future work.
  [KEEP-0454](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0454-better-immutability-value-classes-MFVC.md)
- **[PS]** 2.5.0 notes on full value classes: experimental, enabled with `-Xfull-value-classes`, no
  `componentN` or `copy` yet. [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)
- **[PS]** Strict equality: "Phase 1: experimental in 2.5.0, under `-Xstrict-equality-for-structural-classes`";
  a second phase with an `@EqualityBound` annotation is in progress.
  [KEEP-0456](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0456-equals.md)
- **[PS]** Captured variables: status "Public discussion"; the plan is a warning, shipped first as an IDE
  inspection with an allow-list of non-escaping functions.
  [KEEP-0463](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0463-var-capture-in-escaping-lambdas.md)
- **[PS]** Refinement types: "we decided to postpone the introduction of refinement types for Kotlin
  indefinitely". The note describes prototypes built as a K2 compiler plugin and mentions SMT solving.
  [KEEP notes: refinement types](https://github.com/Kotlin/KEEP/blob/main/notes/0006-refinement-types.md)
- **[PS]** Local lifetimes: "This work is still research in progress".
  [KEEP notes: local lifetimes](https://github.com/Kotlin/KEEP/blob/main/notes/0007-local-lifetimes.md)
- **[PS]** Two 2.5.0 behaviour changes tighten soundness without any flag: unsound non-null smart casts after
  an equality check are disabled (KTLC-410), and Java collections annotated `@Unmodifiable` are treated as
  read-only, which produces new errors (KTLC-377).
  [Compatibility guide for Kotlin 2.5](https://kotlinlang.org/docs/compatibility-guide-25.html)
- **[PS]** Other proposals exist by title in the KEEP repository and were not read: named-only parameters
  (0439), assign-once (0452), `lateinit val` (0455), inline value classes (0468), explicit type parameters
  (0469), will-become-value (0470), Valhalla value classes (0471), extensible classes (0473).
  [KEEP proposals directory](https://github.com/Kotlin/KEEP/tree/main/proposals)
- **[FH]** Matching unscheduled switches in the 2.5.0 `LanguageFeature` enum: `FullValueClasses`,
  `LateinitVals`, `ContractSyntaxV2`, `CollectionLiterals`, `CompanionBlocks`, `StrictEqualsForStructuralClasses`.
  `-XXLanguage:+LateinitVals -XXLanguage:+ContractSyntaxV2` is accepted and forces pre-release binaries (E18).
  A search of the enum for "pure", "effect", "owner", "immutab", "readonly", "lifetime", "union" finds only
  unrelated entries (for example `UseReturnsEffect` from 1.3 and `ConcurrentMapPurelyImplemented`).

#### E16f. Full value classes are shallowly immutable (first-hand)

- **[FH]** With `-Xfull-value-classes`: a `var` constructor property and an extra stored property are errors,
  `copy` does not exist, and a `MutableList` field is accepted. The second file compiles cleanly with
  `-Wextra`; mutating the list through one value is visible through the other, and the short destructuring
  form binds **by name** on a value class (names written in swapped order still give the right result).

`Val2.kt`:

```kotlin
package val2

value class Tagged(val id: Int, val tags: MutableList<String>)      // mutable field type: allowed?
value class Bad1(val id: Int, var count: Int)                       // var in a value class
value class Bad2(val id: Int, val other: Int) { val cached: Int = id + other }   // extra stored property
fun mutate(t: Tagged): Tagged { val unused: Boolean = t.tags.add("x"); println(unused); return t }
fun destructure(t: Tagged): Int { val (id, tags) = t; return id + tags.size }    // positional destructuring
fun copyIt(t: Tagged): Tagged = t.copy(id = 2)                      // copy()
```

`Val3.kt`:

```kotlin
package val3

value class Tagged(val id: Int, val tags: MutableList<String>)      // mutable field type is accepted
fun mutate(t: Tagged): Tagged { val unused: Boolean = t.tags.add("x"); println(unused); return t }
fun destructure(t: Tagged): Int { val (tags, id) = t; return id + tags.size }    // short form, names in swapped order
fun main() {
    val a = Tagged(1, mutableListOf())
    val b = mutate(a)
    println("a.tags=${a.tags} b.tags=${b.tags} a==b: ${a == b} destructure=${destructure(a)}")
}
```

```text
$ kotlinc -Xfull-value-classes -Xreport-all-warnings Val2.kt
Val2.kt:4:31: error: [VALUE_CLASS_CONSTRUCTOR_NOT_FINAL_READ_ONLY_PARAMETER] Final value class primary constructor must only have final read-only ('val') property parameters.
Val2.kt:5:49: error: [PROPERTY_WITH_BACKING_FIELD_INSIDE_VALUE_CLASS] Value class cannot have properties with backing fields.
Val2.kt:8:35: error: [UNRESOLVED_REFERENCE] Unresolved reference 'copy' on receiver of type 'Tagged'.
=> compiler exit code 1, class files: 0
$ kotlinc -Xfull-value-classes -Wextra -Xreport-all-warnings Val3.kt
=> compiler exit code 0, class files: 2
$ java val3.Val3Kt
true
a.tags=[x] b.tags=[x] a==b: true destructure=2
```

#### JetBrains on Kotlin and AI-generated code

- **[PS]** The roadmap page (last modified August 2026, next update announced for February 2027) has no
  language items of its own; it points to the proposals page. It contains no item on AI-oriented language
  design, rich errors, immutability or verification. [Kotlin roadmap](https://kotlinlang.org/docs/roadmap.html)
- **[PS]** JetBrains' "State of Kotlin 2026" page reports a survey of 623 Kotlin users: 81% say AI-generated
  Kotlin is usually correct or needs only minor fixes (18% usable as is, 63% minor fixes); to validate it,
  88% review manually, 75% run it, 66% write or run tests. The page argues that "static typing, null safety,
  and coroutines" pay off twice in the AI era because they make "AI-generated code easier to trust", and
  that when a model invents an API or misuses a nullable value, the code fails to compile. It announces no
  language-design plan for AI. [State of Kotlin 2026](https://kotlinlang.org/state-of-kotlin-2026/)
- **[PS]** The same page presents a "Kotlin Benchmark" of 105 tasks for models. Its headline figure (86%) and
  the top entry of its own leaderboard (75.3%) do not agree; the page does not explain the difference.
  [State of Kotlin 2026](https://kotlinlang.org/state-of-kotlin-2026/)
- **[SS]** JetBrains blog posts that exist according to search results but could not be read (HTTP 403 on
  every `blog.jetbrains.com` URL): KotlinConf'26 keynote highlights (May 2026), "Help Shape the Future of
  Kotlin in the Age of AI" (May 2026, a survey call), "How Kotlin developers are using AI today"
  (December 2026), a Kotlin Benchmark announcement and a KotlinLLM research post (July 2026).
- **[SS]** Contradicted secondary claim: a Telegram channel post and a Medium article state that rich errors
  are "experimental in 2.4" or in 2.5.0. First-hand result: the 2.5.0 compiler rejects the feature and the
  switch cannot be enabled from the command line (E16a).

### Inferences

- JetBrains' direction on correctness is incremental and compiler-diagnostic-shaped (ignored results, equality,
  value classes, captured variables). The heavier guarantees a verified core would want (purity, deep
  immutability, value constraints, ownership) are postponed or unscheduled, so a plugin or linter that supplies
  them will not be made redundant by the language in the near term.
- The refinement-types note is the closest official precedent for this project: JetBrains itself prototyped
  value constraints as a K2 plugin with an SMT back end and then shelved the language feature. That supports
  the plugin route and warns that the language team does not plan to absorb it.
- Rich errors would fit an AI-oriented subset well, because an error result that cannot be ignored is checked
  by the compiler, whereas exceptions are invisible in signatures. Until they ship, the nearest substitute in
  2.5.0 is a sealed result type combined with `-Xreturn-value-checker=full`, which makes dropping the result a
  compile error under `-Werror`.
- Full value classes are the only compiler-enforced immutability in 2.5.0, and it is shallow: a subset rule
  "value classes may only contain value classes, primitives, `String` and read-only collections" would still
  have to be a linter or plugin rule.

### Gaps

- The JetBrains blog posts listed above were not read, so any AI-related language announcement made only
  there is missing from these notes.
- The KotlinConf 2026 keynote page has no abstract; a talk titled "Increasing quality of AI generated Kotlin
  code" exists by title only and its content is unknown.
- Schedules are unknown for: rich errors, the escaping-capture warning, the end of the data-class `copy`
  migration, and deep immutability. No source gives a version.
- The KEEPs for the unused return value checker (0412), assign-once (0452) and `lateinit val` (0455) were not
  read.

## Key question 5: How useful are Kotlin's "library modes" for application code, and what do they cost in annotations?

### Takeaway

Explicit API mode, opt-in requirement annotations and ABI validation all work on an ordinary application
module in 2.5.0 and each gives AI-written code something concrete: forced decisions on visibility and
signatures, a compiler-enforced marker for "trusted but unverified" code, and a reviewable diff of the public
surface. The cost is one visibility keyword per non-private declaration, one opt-in annotation per marked
declaration or use site, and one generated dump file per module.

### Cited Findings

#### Explicit API mode

- **[PS]** Purpose and status: designed for library authors, stable since Kotlin 1.4; the official API
  guidelines recommend it for libraries. Gradle offers `explicitApi()` and `explicitApiWarning()`.
  [KEEP-0045 Explicit API mode](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0045-explicit-api-mode.md),
  [API guidelines: simplicity](https://kotlinlang.org/docs/api-guidelines-simplicity.html)
- **[FH]** It works unchanged on an application module (`product: jvm/app` in the Kotlin Toolchain,
  `kotlin("jvm")` in Gradle): E21, E22.
- **[FH]** What it requires and exempts in 2.5.0 is listed in E04. The points that matter for application
  code:
  - Every declaration must carry `public`, `internal`, `protected` or `private`. Writing `internal` satisfies
    the visibility rule **and** switches off the return-type rule for that declaration (E04 lines 8 and 9).
  - Explicit return types are required on public and protected declarations, including overrides written as
    expression bodies and `const val`.
  - Data class constructor properties are exempt, so the most common declaration in a domain model needs no
    extra keyword.
- **[FH]** Test sources are not checked: neither the Toolchain nor Gradle applied explicit API mode to a test
  file that omits visibility (E25). This matches the design note that the mode applies to production sources.
- **[FH]** Annotation cost, measured on a synthetic 300-file corpus in which every declaration is public:
  9,000 `public` keywords in 58,500 lines, about one keyword per 6.5 lines. In an application where most
  declarations become `internal`, the same number of keywords is needed but far fewer return types.
- **[FH]** Without explicit API mode, `-Werror -Wextra` rejects every explicit `public` as
  `REDUNDANT_VISIBILITY_MODIFIER` (E05). A project therefore has to choose one of the two styles; they cannot
  be mixed between modules that share a flag set.
- **[FH]** The hidden option `-XXexplicit-return-types=strict` extends the return-type rule to internal and
  private functions (E05) and, unlike `explicitApi()`, it also applies to test sources when passed through
  `freeCompilerArgs` (E25). It has no documentation and no stability promise.

#### Opt-in requirement annotations and `@SubclassOptInRequired`

- **[PS]** A marker is an annotation class annotated with `@RequiresOptIn`; the level is `WARNING` or `ERROR`
  (default `ERROR`). A use site either propagates the requirement by carrying the marker itself, or accepts
  it with `@OptIn(Marker::class)`, or the whole module accepts it with `-opt-in=<fq.name>`.
  `@SubclassOptInRequired` (stable since 2.1.0) demands opt-in only from code that subclasses or implements.
  Markers need `BINARY` or `RUNTIME` retention and cannot be applied to local variables or value parameters.
  [Opt-in requirements](https://kotlinlang.org/docs/opt-in-requirements.html)
- **[FH]** All three mechanisms behave as documented in 2.5.0 (E10): `OPT_IN_USAGE_ERROR` at an unmarked call
  site, `OPT_IN_TO_INHERITANCE_ERROR` at an unmarked subclass, silence after `@OptIn`, after propagation, or
  after `-opt-in`. A `WARNING`-level marker becomes fatal under `-Werror`.
- **[FH]** Limits observed: an `@OptIn` that is not needed is not reported (E10, last line), and a module-wide
  `-opt-in=` entry is invisible in the source. Markers defined by libraries already work this way, for
  example `GlobalScope` reports `OPT_IN_USAGE` ("This is a delicate API ...") in E20.
- **[FH]** Annotation cost: one marker class per category, one annotation per marked declaration, and one
  `@OptIn` per use site (or per enclosing function, class or file).

#### `@PublishedApi`

- **[PS]** A `@PublishedApi internal` declaration is part of the binary surface because public inline
  functions may call it; under explicit API mode it needs an explicit return type but no visibility modifier.
  [KEEP-0045 Explicit API mode](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0045-explicit-api-mode.md)
- **[FH]** Confirmed: `@PublishedApi internal fun published() = 1` is reported with
  `NO_EXPLICIT_RETURN_TYPE_IN_API_MODE` (E04, line 42).
- **[FH]** The 2.5.0 jar contains deprecation-cycle diagnostics about inline functions that expose non-public
  declarations (`NON_PUBLIC_CALL_FROM_PUBLIC_INLINE_DEPRECATION`,
  `PRIVATE_TYPE_USED_IN_NON_PRIVATE_INLINE_FUNCTION`, four `IR_PRIVATE_...` diagnostics). They were not
  triggered in my tests.

#### ABI validation in the Kotlin Gradle plugin

- **[PS]** The former binary-compatibility-validator plugin is built into the Kotlin Gradle plugin. It is
  enabled with `abiValidation()` inside `kotlin {}` and needs
  `@OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)`. `checkKotlinAbi` compares
  the current public ABI with a committed dump and runs as part of `check`; `updateKotlinAbi` rewrites the
  dump. Filters by name and by annotation are available.
  [Binary compatibility validation in the Kotlin Gradle plugin](https://kotlinlang.org/docs/gradle-binary-compatibility-validation.html)
- **[FH]** Works on a plain `kotlin("jvm")` application module with Kotlin Gradle plugin 2.5.0 and Gradle
  9.9.1 (E22): `updateKotlinAbi` wrote `api/<project>.api` (34 lines for a 10-line source file);
  `checkKotlinAbi` passed on the unchanged source, and failed with a unified diff after one return type was
  changed and one function was added. Tasks registered: `checkKotlinAbi`, `updateKotlinAbi`,
  `internalDumpKotlinAbi`, `checkLegacyAbi`, `updateLegacyAbi`.
- **[FH]** The Kotlin Toolchain 0.15.0 command list (`./kotlin --help`) has no ABI command; the word "abi"
  does not occur in its help output. `settings.kotlin` has no ABI key either (key list under key question 7).
- **[FH]** The dump lists generated members too: for a data class it contains `componentN`, `copy`,
  `copy$default`, `equals`, `hashCode`, `toString` (dump shown in E22).

### Inferences

- For application code the value of explicit API mode is not binary compatibility but forced intent: an AI
  author must state for each declaration whether other modules may use it, and public signatures cannot
  silently inherit an inferred type (a platform type from Java, or an implementation type such as
  `ArrayList`). The price is low for a model and the result is easier to review.
- The exemption of `internal` declarations is the main weakness for a single-module application, where almost
  everything can be `internal` and so almost nothing needs a return type. A linter rule "explicit return type
  on every non-local function" is the stable way to close this; `-XXexplicit-return-types=strict` does the
  same today but is a hidden switch.
- Opt-in markers are a ready-made, compiler-enforced carrier for the project's "claimed correct, verification
  skipped" idea. A marker such as `@TrustedAxiom` with level `ERROR` on every unverified specification makes
  each dependence on an unproven claim visible at the use site, and `@SubclassOptInRequired` can guard
  interfaces whose implementations the verifier must see. The module-wide `-opt-in` flag is the escape hatch
  that a linter or build check should forbid inside the verified core.
- The ABI dump is useful beyond libraries as a review aid: an AI change that alters the public surface of a
  core module shows up as a small textual diff that fails the build until a human or a deliberate step
  regenerates the file. This is available only through Gradle today.

### Gaps

- Whether `checkKotlinAbi` can be limited to selected packages of an application (for example only the
  verified core) through the documented filters was not tested.
- No official guidance was found on using explicit API mode or ABI validation for applications; the
  usefulness assessment above is my inference.
- `@RequiresOptIn` markers on a specification annotation (rather than on the function itself) and their
  interaction with a compiler plugin were not tested.
- The annotation-cost figure comes from a synthetic corpus, not from a real application.

## Key question 6: What does the compiler still accept at its strictest? (one file of risky constructs, compiled under the maximal configuration)

### Takeaway

A 544-line file containing 24 groups of risky constructs compiled under the maximal flag set (22 options,
including hidden ones) with exit code 0 and not one source diagnostic; all 23 run-time probes of the resulting
program then showed the intended failure (an exception, a wrong value or a swallowed error). The compiler at
its strictest has no check for partiality (`!!`,
casts, `lateinit`, partial library calls), shared mutable state, arithmetic, exception handling, complexity,
purity or termination; all of these have to be handled by the linter or verifier layer.

### Cited Findings

#### The flag set used (`strict-args.txt`)

- **[FH]** Passed to the compiler as an argument file (`kotlinc @strict-args.txt ...`). This is the maximal
  set: every strictness option from key question 1 that the command-line compiler accepts together.

```text
-Werror
-Wextra
-progressive
-Xexplicit-api=strict
-XXexplicit-return-types=strict
-Xreturn-value-checker=full
-Xconsistent-data-class-copy-visibility
-Xstrict-equality-for-structural-classes
-Xname-based-destructuring=name-mismatch
-Xjsr305=strict
-Xjspecify-annotations=strict
-Xnullability-annotations=@androidx.annotation:strict
-Xwarning-level=ERROR_SUPPRESSION:error
-Xverify-ir=error
-Xcheck-phase-conditions
-Xvalidate-bytecode
-Xreport-all-warnings
-XXLanguage:+ForbidInferringTypeVariablesIntoEmptyIntersection
-XXLanguage:+ProhibitAllMultipleDefaultsInheritedFromSupertypes
-XXLanguage:+ForbidParenthesizedLhsInAssignments
-XXLanguage:+ProhibitCallableReferencesToStaticsWithTypeArgumentsOrNullMarkInLhs
-XXLanguage:+ForbidUsingParameterWithDefaultValueTypesWithInaccessibleContent
```

#### E20b. Result: everything below compiles without a diagnostic

- **[FH]** Command and output. The only output is the unnamed notice that `-XXLanguage` prints; 17 class files
  are produced. Classpath: `kotlin-stdlib-2.5.0.jar` and `kotlinx-coroutines-core-jvm-1.8.0.jar`.

```text
$ kotlinc @strict-args.txt Gaps.kt GapsMain.kt
warning: ATTENTION!
=> compiler exit code 0, class files: 17
$ java gaps.GapsMainKt
bangBang(null)                    threw NullPointerException
Late().len()                      threw UninitializedPropertyAccessException
castToString(1)                   threw ClassCastException
platformAssign()                  threw NullPointerException
platformList()                    threw NullPointerException
overflowConst()                   returned -2147483648
absMin()                          returned -2147483648
truncate(5_000_000_000)           returned 705032704
floatEq(0.1, 0.2)                 returned false
div(1, 0)                         threw ArithmeticException
divByZeroVal(1)                   threw ArithmeticException
swallow("/no/such/file")          returned ''
swallowFinally()                  returned 1
parse("abc")                      returned 0
Derived()                         threw NullPointerException
true
read-only list after downcast     returned [1, 1]
downcastToMutable(listOf(1))      threw UnsupportedOperationException
Key(1) in hashSetOf(Key(1))       returned false
WithArray == WithArray            returned false
assertOnly(-1)                    returned -1
notDone()                         threw NotImplementedError
partial(emptyList(), ...)         threw NoSuchElementException
recurse(1_000_000)                threw StackOverflowError
```

#### What passes, by group (line numbers refer to `Gaps.kt` below)

"Observed at run time" is the output of the driver program above. "none run" means the construct compiled
and was not executed.

| # | Construct that compiles with no diagnostic | Lines | Observed at run time |
|---|---|---|---|
| 1 | Not-null assertion `!!` on a nullable value, `map[k]!!` | 11, 12 | `NullPointerException` |
| 2 | `lateinit var` in a class and at top level | 15, 16 | `UninitializedPropertyAccessException` |
| 3 | Public `var` properties, including constructor properties | 19 | none run |
| 4 | Public `MutableList`, `HashMap`, `IntArray`; read-only `List` getter backed by a live mutable list | 23 to 27 | none run |
| 4 | Downcast `l as MutableList<Int>` of a parameter typed `List<Int>` | 29 | caller's "read-only" list changed to `[1, 1]`; `UnsupportedOperationException` for an immutable JDK list |
| 5 | Cast to a class type `x as String`, `(x as Int)` | 32, 33 | `ClassCastException` |
| 6 | Java reflection: `getDeclaredField`, `isAccessible = true`, `Field.set`, `Class.forName(...).newInstance()` | 36 to 41 | none run |
| 7 | Top-level `var`, `object` with `var` and a mutable map, function mutating a global | 44 to 46 | none run |
| 8 | `CoroutineScope(Dispatchers.Default).launch` with the scope dropped, `runBlocking`, raw `Thread { }.start()`, unsynchronised write to a global from another thread | 49 to 51 | none run |
| 9 | Unannotated Java platform types: assigned to `String`, dereferenced, inferred, `listFiles().size` | 54 to 57 | `NullPointerException` (twice) |
| 10 | `Int.MAX_VALUE + 1` (a constant expression), `a * b + a`, `Long.toInt()`, `Int.toByte()`, `abs(Int.MIN_VALUE)` | 60 to 64 | `-2147483648`; `-2147483648`; `truncate(5_000_000_000)` returned `705032704` |
| 10 | `==` on `Double` | 65 | `0.1 + 0.2 == 0.3` is `false` |
| 11 | Integer division and remainder by a variable, and by a local `val zero = 0` | 68 to 70 | `ArithmeticException` (twice) |
| 12 | Empty `catch (e: Exception) { }`, `catch (_: Throwable) { }`, `return` inside `finally` | 73 to 75 | error swallowed, `''` returned; thrown exception replaced by `1` |
| 13 | `runCatching { }.getOrDefault(0)` and `.getOrNull()` (failure discarded, also catches `Error` and cancellation) | 78, 79 | `parse("abc")` returned `0` |
| 14 | `if / else if` without `else`; `when` on `Int` or `String` or without subject, as a statement, without `else`; `else` on a sealed type | 82 to 87 | none run |
| 15 | `open` class calling an `open` function from `init` | 90, 91 | `NullPointerException` in the subclass override |
| 16 | `return@label`, `break@label`, non-local `return` from a lambda | 94 to 100 | none run |
| 17 | Seven levels of nesting in one function | 103 to 107 | none run |
| 18 | One function with 400 statements and 200 branches | 141 to 544 | none run |
| 19 | Partial library calls: `first()`, `l[5]`, `String.toInt()`, `Map.getValue`, `single()`, `substring(3)` | 110 | `NoSuchElementException` |
| 20 | `TODO()`, `error()`, `exitProcess()` as a function body | 113 to 115 | `NotImplementedError` |
| 21 | Lambda parameter shadowing a function parameter; unused parameters; unused private function; 12 parameters | 118 to 121 | none run |
| 22 | `equals` without `hashCode`; array inside a data class; `equals` between unrelated classes | 124 to 127 | `Key(1) in hashSetOf(Key(1))` is `false`; two equal-looking data objects compare `false` |
| 23 | `println`, `System.nanoTime()`, `Random` inside an `Int -> Int` function; `assert` as the only guard; `while (true)`; unbounded recursion | 130 to 133 | `assertOnly(-1)` returned `-1`; `StackOverflowError` |
| 24 | `Any?` parameters and results, star projection, `null` as a "not found" result | 136 to 138 | none run |

- **[FH]** Gaps found in the other experiments, also with no diagnostic at any setting:
  - `@Suppress("...")` of any warning, `@Suppress("warnings")` and `@file:Suppress` defeat `-Werror`,
    `-Wextra` and `-Xwarning-level=...:error` (E13).
  - A false `returns(true) implies (x != null)` contract (E16e).
  - A `List<String>` received from unannotated Java that contains `null` (E09).
  - A local `var` captured and mutated by a thread or a stored lambda (E15).
  - Leaking `this` from `init` (E15).
  - Unrelated final classes compared with `==`, `String.equals(Int)`, `contains` with an unrelated type, an
    enum compared after a cast to `Any` (E14, and `crossEnum` in the control file below).
  - Unused function parameters and unused private functions, even with `-Wextra` (E02).
  - A mutable collection inside a full value class (E16f).
  - A module-wide `-opt-in=` waiver and an unnecessary `@OptIn` (E10).

#### E20a. Control: the same flags do reject what the compiler knows about

- **[FH]** To show that the clean result above is not an artefact of the set-up, a second file with one
  construct per known diagnostic was compiled with the identical argument file. It fails with 24 diagnostics
  under 21 distinct names (exit code 1, no class files). Warnings are printed as `warning:` and fail the build through
  `-Werror`. The one line that is not reported is `crossEnum` (line 23).

`Caught.kt`:

```kotlin
package caught

import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

fun noVisibility() = 1                                                      // explicit API mode
public fun uncheckedCast(x: Any): List<String> = x as List<String>          // unchecked generic cast
public fun globalScope(): Job = GlobalScope.launch { println("x") }         // delicate API (opt-in, warning level)
public fun constDivZero(a: Int): Int = a / 0                                // literal zero divisor
public fun droppedResult(s: String) { s.trim(); runCatching { s.toInt() } }  // unused return values
public fun unusedLocal(): Int { val x = 1; return 2 }
public fun unreachable(): Int { return 1; println("x") }
public fun afterTodo(): Int { TODO(); return 1 }
public fun uselessBang(s: String): Int = s!!.length
public fun deprecatedJava(t: Thread) { t.stop() }                           // deprecated Java API
public fun javaClassRef(s: String): Any = s::javaClass                      // deprecation cycle, error in progressive mode
public fun privateInFile(): Int { var v = 1; return v }                     // var never reassigned
public fun swappedDestructuring(p: Pair<Int, Int>): Int { val (second, first) = p; return first - second }
public data class Token private constructor(val raw: String) { public companion object { public fun of(s: String): Token = Token(s.trim()) } }
public fun forge(t: Token): Token = t.copy(raw = "")                        // copy() of a data class with a private constructor
public enum class Unit1 { A }; public enum class Unit2 { B }
public fun crossEnum(a: Unit1, b: Unit2): Boolean = (a as Any) == b
public data class M1(val v: Int); public data class M2(val v: Int)
public fun crossData(a: M1, b: M2): Boolean = a == b                        // structural classes that can never be equal
public fun arrayEq(a: IntArray, b: IntArray): Boolean = a == b
@Suppress("UNSAFE_CALL") public fun suppressedError(s: String?): Int = s.length
public fun emptyWhenBranchDup(x: Int): Int = when (x) { 1 -> 1; 1 -> 2; else -> 3 }
public fun nullCheckOnNonNull(s: String): Boolean = s == null
public fun identityOnInts(a: Int, b: Int): Boolean = a === b
public fun implicitNothing(l: List<Int>): Int = l.map { it }.size.also { listOf(1) }
```

```text
$ kotlinc @strict-args.txt Caught.kt
warning: ATTENTION!
Caught.kt:7:1: error: [NO_EXPLICIT_VISIBILITY_IN_API_MODE] Visibility must be specified in explicit API mode.
Caught.kt:7:5: error: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE] Return type must be specified in explicit API mode.
Caught.kt:8:52: warning: [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
Caught.kt:9:33: warning: [OPT_IN_USAGE] This is a delicate API and its use requires care. Make sure you fully read and understand documentation of the declaration that is marked as a delicate API.
Caught.kt:10:40: warning: [DIVISION_BY_ZERO] Division by zero.
Caught.kt:11:41: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'trim'.
Caught.kt:11:49: warning: [RETURN_VALUE_NOT_USED] Unused return value of 'runCatching'.
Caught.kt:12:37: warning: [UNUSED_VARIABLE] Variable is unused.
Caught.kt:13:43: warning: [UNREACHABLE_CODE] Unreachable code.
Caught.kt:14:39: warning: [UNREACHABLE_CODE] Unreachable code.
Caught.kt:15:43: warning: [UNNECESSARY_NOT_NULL_ASSERTION] Unnecessary non-null assertion (!!) on a non-null receiver of type 'String'.
Caught.kt:16:42: warning: [DEPRECATION] 'fun stop(): Unit' is deprecated. Deprecated in Java.
Caught.kt:17:46: error: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of the receiver
Caught.kt:18:35: warning: [CAN_BE_VAL] This 'var' property is never written to, it can be declared as 'val'.
Caught.kt:19:64: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'second' differs from accessed property name 'first'. This syntax will be used for name-based destructuring in a future
Caught.kt:19:72: warning: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'first' differs from accessed property name 'second'. This syntax will be used for name-based destructuring in a future
Caught.kt:21:39: error: [INVISIBLE_REFERENCE] Cannot access 'fun copy(raw: String = ...): Token': it is private in 'caught.Token'.
Caught.kt:25:47: warning: [INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON] Comparison is always unsuccessful because 'M1' and 'M2' are incompatible types with structural equality.
Caught.kt:26:59: warning: [ARRAY_EQUALITY_OPERATOR_CAN_BE_REPLACED_WITH_CONTENT_EQUALS] '==' on arrays compares only references. Replace '==' with 'contentEquals' to compare the arrays' contents or us
Caught.kt:27:11: error: [ERROR_SUPPRESSION] Suppression of error 'UNSAFE_CALL' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PRESERVED. Please report your use case t
Caught.kt:28:65: warning: [DUPLICATE_BRANCH_CONDITION_IN_WHEN] Duplicate branch condition in 'when'.
Caught.kt:29:53: warning: [SENSELESS_COMPARISON] Condition is always 'false'.
Caught.kt:30:54: warning: [DEPRECATED_IDENTITY_EQUALS] Identity equality for arguments of types 'Int' and 'Int' is deprecated.
Caught.kt:31:74: warning: [RETURN_VALUE_NOT_USED_COERCION] Unused return value of 'listOf'. It was coerced to 'Unit' due to a functional parameter type.
=> compiler exit code 1, class files: 0
```

#### Test source `Gaps.kt` (hand-written part; the generated function is abbreviated)

`Gaps.kt`:

```kotlin
package gaps

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

// 1. not-null assertion
public fun bangBang(s: String?): Int = s!!.length
public fun mapBang(m: Map<String, Int>): Int = m["k"]!!

// 2. lateinit
public class Late { public lateinit var name: String; public fun len(): Int = name.length }
public lateinit var topLate: String

// 3. public var properties
public class Account(public var balance: Long) { public var owner: String = "" }

// 4. mutable collections exposed publicly
public class Registry {
    public val items: MutableList<String> = mutableListOf()
    public val byName: HashMap<String, Int> = HashMap()
    public val array: IntArray = IntArray(3)
    private val backing: MutableList<Int> = mutableListOf()
    public val view: List<Int> get() = backing                     // read-only type, live mutable object
}
public fun downcastToMutable(l: List<Int>) { val unused: Boolean = (l as MutableList<Int>).add(1); println(unused) }

// 5. checked-at-runtime cast to a class type
public fun castToString(x: Any): String = x as String
public fun castNullable(x: Any?): Int = (x as Int) + 1

// 6. reflection
public fun reflectSet(target: Any, field: String, value: Any?) {
    val f: java.lang.reflect.Field = target.javaClass.getDeclaredField(field)
    f.isAccessible = true
    f.set(target, value)
}
public fun reflectLoad(name: String): Any = Class.forName(name).getDeclaredConstructor().newInstance()

// 7. top-level and object mutable state
public var globalCounter: Int = 0
public object Config { public var debug: Boolean = false; public val cache: MutableMap<String, String> = mutableMapOf() }
public fun bump(): Int { globalCounter++; return globalCounter }

// 8. unstructured concurrency without GlobalScope, blocking, raw threads
public fun fireAndForget(): Job = CoroutineScope(Dispatchers.Default).launch { globalCounter++ }
public fun blocking(): Int = runBlocking { 1 }
public fun rawThread() { Thread { globalCounter++ }.start() }

// 9. unannotated Java platform types
public fun platformAssign(): String { val s: String = System.getProperty("no.such.property"); return s }
public fun platformDeref(): Int = System.getProperty("no.such.property").length
public fun platformInferred(): Int { val f = File("x").parentFile; return f.name.length }
public fun platformList(): Int = File("/no/such/dir").listFiles().size

// 10. integer overflow and lossy conversions
public fun overflowConst(): Int = Int.MAX_VALUE + 1
public fun overflow(a: Int, b: Int): Int = a * b + a
public fun truncate(l: Long): Int = l.toInt()
public fun narrow(i: Int): Byte = i.toByte()
public fun absMin(): Int = kotlin.math.abs(Int.MIN_VALUE)
public fun floatEq(a: Double, b: Double): Boolean = a + b == 0.3

// 11. division by zero (non-literal)
public fun div(a: Int, b: Int): Int = a / b
public fun divByZeroVal(a: Int): Int { val zero: Int = 0; return a / zero }
public fun mod(a: Int, b: Int): Int = a % b

// 12. swallowing exceptions
public fun swallow(path: String): String { try { return File(path).readText() } catch (e: Exception) { } ; return "" }
public fun swallowThrowable(block: () -> Unit) { try { block() } catch (_: Throwable) { } }
public fun swallowFinally(): Int { try { throw IllegalStateException("x") } finally { return 1 } }

// 13. runCatching with the failure discarded
public fun parse(s: String): Int = runCatching { s.toInt() }.getOrDefault(0)
public fun parseOrNull(s: String): Int? = runCatching { s.toInt() }.getOrNull()

// 14. non-exhaustive branching
public fun ifChain(x: Int) { if (x > 0) println("pos") else if (x < 0) println("neg") }
public fun whenNoElse(x: Int) { when (x) { 1 -> println("one"); 2 -> println("two") } }
public fun whenNoSubject(x: Int) { when { x > 10 -> println("big") } }
public fun whenString(s: String) { when (s) { "a" -> println("a") } }
public sealed interface Ev; public data object Start : Ev; public data object Stop : Ev
public fun elseHidesNewCases(e: Ev): Int = when (e) { Start -> 1; else -> 0 }

// 15. open classes and open members, virtual call in constructor
public open class Base { init { hook() }; public open fun hook() { println("base") } }
public class Derived : Base() { private val msg: String = "derived"; override fun hook() { println(msg.length) } }

// 16. labelled and non-local returns, labelled break
public fun labelled(l: List<Int>): Int {
    var sum = 0
    l.forEach { if (it < 0) return@forEach; sum += it }
    outer@ for (i in l) { for (j in l) { if (i * j > 100) break@outer; sum += j } }
    l.forEach { if (it == 42) return -1 }
    return sum
}

// 17. deep nesting
public fun deep(a: Int, l: List<List<Int>>): Int {
    var r = 0
    if (a > 0) { for (x in l) { if (x.isNotEmpty()) { for (y in x) { if (y > 0) { while (r < y) { if (r % 2 == 0) { when { r > 5 -> { r += 2 } else -> { r++ } } } else { r++ } } } } } } }
    return r
}

// 19. unsafe partial stdlib functions and parsing
public fun partial(l: List<Int>, s: String, m: Map<String, Int>): Int = l.first() + l[5] + s.toInt() + m.getValue("k") + l.single() + s.substring(3).length

// 20. failure markers that compile
public fun notDone(): Int = TODO("later")
public fun giveUp(): Nothing = error("boom")
public fun exit(): Nothing = kotlin.system.exitProcess(1)

// 21. shadowing, unused parameter, unused private function, wide signatures
public fun shadow(x: Int): Int { val f: (Int) -> Int = { x -> x + 1 }; return f(x) }
public fun unusedParam(a: Int, b: Int, c: Int): Int = a
private fun neverCalled(): Int = 7
public fun many(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, g: Int, h: Int, i: Int, j: Int, k: Int, l: Int): Int = a + b + c + d + e + f + g + h + i + j + k + l

// 22. equality pitfalls
public class Key(public val id: Int) { override fun equals(other: Any?): Boolean = other is Key && other.id == id }   // no hashCode
public data class WithArray(val bytes: ByteArray)                                                                       // array in data class
public class P; public class Q
public fun unrelatedEq(p: P, q: Q): Boolean = p.equals(q) || (p as Any) == q

// 23. non-determinism, I/O and side effects in pure-looking code
public fun impure(x: Int): Int { println(x); return x + (System.nanoTime() % 2).toInt() + java.util.Random().nextInt(2) }
public fun assertOnly(x: Int): Int { assert(x > 0) { "ignored unless -ea" }; return x }
public fun endless(): Nothing { while (true) { Thread.sleep(1000) } }
public fun recurse(n: Int): Int = if (n == 0) 0 else 1 + recurse(n - 1)

// 24. Any-typed APIs, star projections, null as a sentinel
public fun anything(x: Any?): Any? = x
public fun starList(l: List<*>): Any? = l.firstOrNull()
public fun find(l: List<String>, k: String): String? = l.firstOrNull { it == k }

// 18. very long function (generated): 400 statements, 200 branches
public fun veryLong(a: Int): Int {
    var r = a
    if (r % 2 == 0) r += 0
    r = r xor 1
    if (r % 3 == 0) r += 1
    r = r xor 8
    if (r % 4 == 0) r += 2
    r = r xor 15
    if (r % 5 == 0) r += 3
    r = r xor 22
    // ... lines 151 to 534: 192 more generated pairs of the same two statements ...
    if (r % 198 == 0) r += 196
    r = r xor 1373
    if (r % 199 == 0) r += 197
    r = r xor 1380
    if (r % 200 == 0) r += 198
    r = r xor 1387
    if (r % 201 == 0) r += 199
    r = r xor 1394
    return r
}
```

#### Driver `GapsMain.kt`

`GapsMain.kt`:

```kotlin
package gaps

private fun attempt(name: String, block: () -> Any?) {
    val outcome: String = try { "returned " + block() } catch (e: Throwable) { "threw " + e.javaClass.simpleName }
    println(name.padEnd(34) + outcome)
}

public fun main() {
    attempt("bangBang(null)") { bangBang(null) }
    attempt("Late().len()") { Late().len() }
    attempt("castToString(1)") { castToString(1) }
    attempt("platformAssign()") { platformAssign() }
    attempt("platformList()") { platformList() }
    attempt("overflowConst()") { overflowConst() }
    attempt("absMin()") { absMin() }
    attempt("truncate(5_000_000_000)") { truncate(5_000_000_000L) }
    attempt("floatEq(0.1, 0.2)") { floatEq(0.1, 0.2) }
    attempt("div(1, 0)") { div(1, 0) }
    attempt("divByZeroVal(1)") { divByZeroVal(1) }
    attempt("swallow(\"/no/such/file\")") { "'" + swallow("/no/such/file") + "'" }
    attempt("swallowFinally()") { swallowFinally() }
    attempt("parse(\"abc\")") { parse("abc") }
    attempt("Derived()") { Derived() }
    attempt("read-only list after downcast") { val l: List<Int> = mutableListOf(1); downcastToMutable(l); l }
    attempt("downcastToMutable(listOf(1))") { downcastToMutable(java.util.List.of(1)) }
    attempt("Key(1) in hashSetOf(Key(1))") { Key(1) in hashSetOf(Key(1)) }
    attempt("WithArray == WithArray") { WithArray(byteArrayOf(1)) == WithArray(byteArrayOf(1)) }
    attempt("assertOnly(-1)") { assertOnly(-1) }
    attempt("notDone()") { notDone() }
    attempt("partial(emptyList(), ...)") { partial(emptyList(), "x", emptyMap()) }
    attempt("recurse(1_000_000)") { recurse(1_000_000) }
}
```

### Inferences

- The gap list maps onto five rule families that a "strict Kotlin" linter would need, none of which the
  compiler can supply through flags:
  1. **Totality**: forbid `!!`, unchecked `as`, `lateinit`, partial collection and parsing calls, `TODO()`,
     `error()`; require `else` or exhaustive sealed matching (groups 1, 2, 5, 14, 19, 20).
  2. **State**: forbid top-level and `object` `var`, public `var`, public mutable collection types, downcasts
     to mutable types, reflection (groups 3, 4, 6, 7).
  3. **Effects and concurrency**: forbid ad-hoc scopes, `runBlocking`, raw threads; forbid I/O, time and
     randomness in code marked pure (groups 8, 23).
  4. **Failure handling**: forbid empty `catch`, catching `Throwable`, `return` in `finally`, `runCatching`
     with the failure discarded (groups 12, 13).
  5. **Size and shape**: limits on nesting, function length, branch count, parameter count; unused
     parameters and private functions (groups 17, 18, 21).
- Two groups are beyond syntactic linting and are natural targets for the formal layer rather than the
  linter: arithmetic (overflow, division by a non-literal zero, lossy conversion, floating-point equality;
  groups 10 and 11) and termination (group 23).
- Platform types (group 9) cannot be fixed by the compiler without annotations on the Java side. The
  practical rule is a boundary one: Java values must be given an explicit Kotlin type at the point of entry,
  and unannotated Java APIs are only callable from a designated adapter layer. That adapter layer is also
  where "claimed but unverified" specifications would live.
- Rules that only a linter enforces can be switched off by `@Suppress` unless the linter itself forbids the
  annotation, so "no `@Suppress` outside an allow-list" has to be the first rule of that layer.

### Gaps

- The list is a designed sample, not an exhaustive enumeration of unsafe Kotlin. Not probed: delegation
  (`by`), operator overloading, extension-receiver ambiguity, `inline`/`reified` misuse, `suspend` and
  cancellation errors, `Dispatchers` misuse, serialization, `Nothing`-typed tricks, labelled `this`,
  `companion object` state, type-alias confusion, inheritance from Java classes, and string-template
  injection.
- Which of these constructs existing linters already detect was not examined here; that belongs to the
  linter research.
- The control file shows one diagnostic per rule, not the boundaries of each rule.
- Kotlin/JVM only. Other targets were not compiled.

## Key question 7: Ready-to-paste strictest configuration for the Kotlin Toolchain and for Gradle, its compile-time cost, and options that conflict

### Takeaway

Both configurations below were built first-hand: a clean file compiles and a file with one violation per
option fails with the same 12 errors in the Kotlin Toolchain 0.15.0 and in Gradle 9.9.1 with Kotlin Gradle
plugin 2.5.0. On a 58,500-line corpus the strict set cost about 5% wall-clock time and the compiler
self-checks about 6% more. The main traps are that hidden `-XXLanguage` switches break a Gradle build that
treats warnings as errors, that explicit API mode is not applied to tests, and that redundant or removed
flags fail a `-Werror` build.

### Cited Findings

#### Kotlin Toolchain 0.15.0: `module.yaml` (tested)

- **[FH]** Recommended strict set. Tested in E21: builds and runs the clean file; fails with 12 errors on the
  violating file. `./kotlin show settings` confirms each key is read from `module.yaml`.

```yaml
product: jvm/app

settings:
  kotlin:
    version: 2.5.0
    allWarningsAsErrors: true        # -Werror
    progressiveMode: true            # -progressive
    explicitApi: strict              # -Xexplicit-api=strict (main sources only, see E25)
    freeCompilerArgs:
      - -Wextra                                      # no dedicated key in the Toolchain
      - -Xreturn-value-checker=full                  # stable feature; 'full' covers the module's own functions
      - -Xconsistent-data-class-copy-visibility      # undocumented -X option
      - -Xstrict-equality-for-structural-classes     # experimental (preview in 2.5.0)
      - -Xname-based-destructuring=name-mismatch     # experimental mode
      - -Xjsr305=strict                              # 'strict' is documented as experimental
      - -Xwarning-level=ERROR_SUPPRESSION:error      # keeps the check even if -Werror is ever relaxed
      - -Xrender-internal-diagnostic-names           # output only: prints [DIAGNOSTIC_NAME]
      - -Xreport-all-warnings                        # output only: show warnings even when errors exist
```

- **[FH]** Maximal set. Tested in E21 on the clean file only (builds, runs, prints `3`); the failing case was
  not repeated with this variant. Add these lines to `freeCompilerArgs` above:

```yaml
      - -Xassertions=always-enable                   # assert() no longer depends on 'java -ea' (run-time effect)
      # compiler self-checks: no source-level diagnostics, about 6% slower
      - -Xverify-ir=error
      - -Xcheck-phase-conditions
      - -Xvalidate-bytecode
      # hidden switches: undocumented, "not intended for production use"
      - -XXexplicit-return-types=strict              # return type on every non-local function, also in tests
      - -XXLanguage:+ForbidInferringTypeVariablesIntoEmptyIntersection
      - -XXLanguage:+ProhibitAllMultipleDefaultsInheritedFromSupertypes
      - -XXLanguage:+ForbidParenthesizedLhsInAssignments
```

- **[FH]** Keys available under `settings.kotlin` in Toolchain 0.15.0 (`./kotlin show settings`):
  `allWarningsAsErrors`, `apiVersion`, `compileIncrementally`, `compilerPlugins`, `explicitApi` (default
  `disable`), `freeCompilerArgs`, `languageFeatures`, `languageVersion`, `optIns`, `progressiveMode`,
  `suppressWarnings`, `verbose`, `version` (default 2.5.0), plus plugin blocks (`allOpen`, `noArg`,
  `powerAssert`, `ksp`, `dataframe`). There is no key for extra warnings, the return value checker or ABI
  validation. `languageFeatures` is marked deprecated in the tool's own description, which advises
  `freeCompilerArgs: [-XXLanguage:+feature]` instead.
- **[PS]** The Kotlin Toolchain is in Alpha; its documentation page has no settings reference.
  [Kotlin Toolchain](https://kotlinlang.org/docs/multiplatform/kotlin-toolchain.html)

#### E21. Kotlin Toolchain build results

- **[FH]** Scratch project: the `kotlin` wrapper (Toolchain 0.15.0), `module.yaml` as above, `src/main.kt`
  equal to `Clean.kt` (E18). The violating file is `Bad.kt` below, copied to `src/bad.kt`. Output is trimmed
  to the status lines and the first line of each error.

`Bad.kt`:

```kotlin
package bad

fun noVisibility() = 1                                                                       // explicit API mode: visibility + return type
public fun ignored(s: String) { s.trim() }                                                   // return value checker (check)
public fun own(): Int = 1
public fun ignoredOwn() { own() }                                                            // return value checker (full)
public fun unchecked(a: Any): List<String> = a as List<String>                               // -Werror
public fun dead(): Int { return 1; println("x") }                                            // -Wextra + -Werror
public fun prog(): Any = "a"::javaClass                                                      // -progressive
public data class Token private constructor(val raw: String) { public companion object { public fun of(s: String): Token = Token(s) } }
public fun copyIt(t: Token): Token = t.copy(raw = "x")                                       // -Xconsistent-data-class-copy-visibility
public data class M1(val a: Int)
public data class M2(val a: Int)
public fun eq(a: M1, b: M2): Boolean = a == b                                                // -Xstrict-equality-for-structural-classes
public fun swap(p: Pair<Int, Int>): Int { val (second, first) = p; return first - second }   // -Xname-based-destructuring=name-mismatch
@Suppress("UNSAFE_CALL") public fun sup(s: String?): Int = s.length                          // ERROR_SUPPRESSION:error
```

```text
$ ./kotlin build      # module.yaml = strict set, src/main.kt = Clean.kt
✓ Compilation successful for 'toolchain' [jvm]
Build successful
$ ./kotlin run
3
$ ./kotlin build      # after adding src/bad.kt
ERROR: [NO_EXPLICIT_VISIBILITY_IN_API_MODE] Visibility must be specified in explicit API mode.
ERROR: [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE] Return type must be specified in explicit API mode.
ERROR: [RETURN_VALUE_NOT_USED] Unused return value of 'trim'.
ERROR: [RETURN_VALUE_NOT_USED] Unused return value of 'own'.
ERROR: [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
ERROR: [UNREACHABLE_CODE] Unreachable code.
ERROR: [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to access the Java class of
ERROR: [INVISIBLE_REFERENCE] Cannot access 'fun copy(raw: String = ...): Token': it is private in 'bad.Token'.
ERROR: [INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON] Comparison is always unsuccessful because 'M1' and 'M2' are incompatible types with structural equality.
ERROR: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'second' differs from accessed property name 'first'. This syntax will be used for name-based destructuring
ERROR: [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'first' differs from accessed property name 'second'. This syntax will be used for name-based destructuring
ERROR: [ERROR_SUPPRESSION] Suppression of error 'UNSAFE_CALL' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PRESERVED. Please report yo
ERROR: Task ':toolchain:compileJvm' failed: Kotlin compilation failed with 12 errors (see above)
$ ./kotlin build      # module.yaml = maximal set (adds self-checks, -XXexplicit-return-types, three -XXLanguage switches)
✓ Compilation successful for 'toolchain' [jvm]
Build successful
$ ./kotlin run
3
```

#### Gradle 9.9.1 with Kotlin Gradle plugin 2.5.0: `build.gradle.kts` (tested)

- **[FH]** Tested in E22 exactly as shown: `clean build` succeeds on the clean file (including
  `checkKotlinAbi`), `compileKotlin` fails with the same 12 errors on `Bad.kt`. A smaller variant without the
  ABI block, the assertions line, the self-checks and the hidden switch was tested earlier in the same
  session with the same pass/fail behaviour.

```kotlin
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.ReturnValueCheckerMode

plugins {
    kotlin("jvm") version "2.5.0"
}

@OptIn(ExperimentalKotlinGradlePluginApi::class)
kotlin {
    explicitApi()                                            // -Xexplicit-api=strict (main source sets only)
    returnValueCheckerMode = ReturnValueCheckerMode.Full     // -Xreturn-value-checker=full
    // returnValueCheckerModeForTests = ReturnValueCheckerMode.Check   // untested; unset, tests got 'full' too

    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation()                                          // checkKotlinAbi (part of 'check'), updateKotlinAbi

    compilerOptions {
        allWarningsAsErrors.set(true)                        // -Werror
        extraWarnings.set(true)                              // -Wextra
        progressiveMode.set(true)                            // -progressive
        freeCompilerArgs.addAll(
            // documented options
            "-Xstrict-equality-for-structural-classes",      // experimental (preview in 2.5.0)
            "-Xname-based-destructuring=name-mismatch",      // experimental mode
            "-Xwarning-level=ERROR_SUPPRESSION:error",
            // undocumented -X options
            "-Xconsistent-data-class-copy-visibility",
            "-Xjsr305=strict",                               // 'strict' is documented as experimental
            "-Xreport-all-warnings",                         // output only
            "-Xrender-internal-diagnostic-names",            // output only
            // ---- maximal tier: delete from here down for the recommended set ----
            "-Xassertions=always-enable",                    // run-time effect
            "-Xverify-ir=error",                             // compiler self-checks
            "-Xcheck-phase-conditions",
            "-Xvalidate-bytecode",
            "-XXexplicit-return-types=strict",               // hidden switch; applies to tests as well
        )
    }
}
```

  `settings.gradle.kts` used with it:

```kotlin
pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }
dependencyResolutionManagement { repositories { mavenCentral() } }
rootProject.name = "strict-gradle"
```

- **[FH]** Do **not** add `-XXLanguage:+...` switches in Gradle together with `allWarningsAsErrors`: the
  unnamed "ATTENTION! This build uses unsafe internal compiler arguments" notice is reported as `e:` and
  the build fails. With `allWarningsAsErrors.set(false)` the same notice is a `w:` and the build passes
  (end of E22). The command-line compiler and the Kotlin Toolchain do not fail on it (E18, E21).
- **[PS]** Gradle DSL names: `allWarningsAsErrors` ("Report an error if there are any warnings"),
  `extraWarnings`, `progressiveMode`, `optIn`, `suppressWarnings`, all default `false` or empty. The same page
  says: "We are going to deprecate the attribute `freeCompilerArgs` in future releases." It has no entry for
  explicit API mode or the return value checker.
  [Compiler options in the Kotlin Gradle plugin](https://kotlinlang.org/docs/gradle-compiler-options.html)
- **[PS]** `returnValueCheckerMode` and `returnValueCheckerModeForTests` are the Gradle properties for the
  return value checker introduced with 2.5.0.
  [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)

#### E22. Gradle build results, including ABI validation

- **[FH]** Invocation: `gradle -g <isolated gradle home> --no-daemon --console=plain <tasks>` with the JDK
  25.0.5.1 as `JAVA_HOME`. The reference ABI dump `api/strict-gradle.api` had been written before by
  `updateKotlinAbi`; its content for `Clean.kt`:

```text
public final class clean/Add : clean/Expr {
	public fun <init> (Lclean/Expr;Lclean/Expr;)V
	public final fun component1 ()Lclean/Expr;
	public final fun component2 ()Lclean/Expr;
	public final fun copy (Lclean/Expr;Lclean/Expr;)Lclean/Add;
	public static synthetic fun copy$default (Lclean/Add;Lclean/Expr;Lclean/Expr;ILjava/lang/Object;)Lclean/Add;
	public fun equals (Ljava/lang/Object;)Z
	public final fun getL ()Lclean/Expr;
	public final fun getR ()Lclean/Expr;
	public fun hashCode ()I
	public fun toString ()Ljava/lang/String;
}

public final class clean/CleanKt {
	public static final fun eval (Lclean/Expr;)I
	public static final fun main ()V
	public static synthetic fun main ([Ljava/lang/String;)V
}

public abstract interface class clean/Expr {
}

public final class clean/Num : clean/Expr {
	public fun <init> (I)V
	public final fun component1 ()I
	public final fun copy (I)Lclean/Num;
	public static synthetic fun copy$default (Lclean/Num;IILjava/lang/Object;)Lclean/Num;
	public fun equals (Ljava/lang/Object;)Z
	public final fun getV ()I
	public fun hashCode ()I
	public fun toString ()Ljava/lang/String;
}
```

```text
$ gradle clean build        # build.gradle.kts as shown, src/main/kotlin/Clean.kt
> Task :compileKotlin
> Task :checkKotlinAbi
> Task :check
> Task :build
BUILD SUCCESSFUL in 4s
$ gradle compileKotlin      # after adding src/main/kotlin/Bad.kt
> Task :compileKotlin FAILED
e: src/main/kotlin/Bad.kt:3:1 [NO_EXPLICIT_VISIBILITY_IN_API_MODE] Visibility must be specified in explicit API mode.
e: src/main/kotlin/Bad.kt:3:5 [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE] Return type must be specified in explicit API mode.
e: src/main/kotlin/Bad.kt:4:35 [RETURN_VALUE_NOT_USED] Unused return value of 'trim'.
e: src/main/kotlin/Bad.kt:6:27 [RETURN_VALUE_NOT_USED] Unused return value of 'own'.
e: src/main/kotlin/Bad.kt:7:48 [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
e: src/main/kotlin/Bad.kt:8:36 [UNREACHABLE_CODE] Unreachable code.
e: src/main/kotlin/Bad.kt:9:31 [JAVA_CLASS_PROPERTY_REFERENCE_ERROR] '::javaClass' returns a property reference and is error-prone. Use '.javaClass' or '::class.java' to
e: src/main/kotlin/Bad.kt:11:40 [INVISIBLE_REFERENCE] Cannot access 'fun copy(raw: String = ...): Token': it is private in 'bad.Token'.
e: src/main/kotlin/Bad.kt:14:40 [INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON] Comparison is always unsuccessful because 'M1' and 'M2' are incompatible types with structural
e: src/main/kotlin/Bad.kt:15:48 [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'second' differs from accessed property name 'first'. This syntax will be used for
e: src/main/kotlin/Bad.kt:15:56 [DESTRUCTURING_SHORT_FORM_NAME_MISMATCH] Variable name 'first' differs from accessed property name 'second'. This syntax will be used for
e: src/main/kotlin/Bad.kt:16:11 [ERROR_SUPPRESSION] Suppression of error 'UNSAFE_CALL' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PR
BUILD FAILED in 3s
$ gradle checkKotlinAbi     # after changing eval(): Int -> Long and adding fun extra(): Int
> Task :checkKotlinAbi FAILED
FAILURE: Build failed with an exception.
* What went wrong:
Execution failed for task ':checkKotlinAbi' (registered in build file 'build.gradle.kts').
> ABI check failed for project strict-gradle


  <<<ABI has changed>>>
  --- api/strict-gradle.api
  +++ build/kotlin/abi/strict-gradle.api
  @@ -12,7 +12,8 @@
   }

   public final class clean/CleanKt {
  -	public static final fun eval (Lclean/Expr;)I
  +	public static final fun eval (Lclean/Expr;)J
  +	public static final fun extra ()I
   	public static final fun main ()V
   	public static synthetic fun main ([Ljava/lang/String;)V
   }

  You can run ':updateKotlinAbi' task to create or overwrite reference ABI declarations
$ gradle checkKotlinAbi     # source restored
BUILD SUCCESSFUL in 4s
$ gradle compileKotlin      # same build file plus three -XXLanguage:+... switches in freeCompilerArgs
> Task :compileKotlin
e: ATTENTION!
This build uses unsafe internal compiler arguments:
-XXLanguage:+ForbidInferringTypeVariablesIntoEmptyIntersection
-XXLanguage:+ProhibitAllMultipleDefaultsInheritedFromSupertypes
-XXLanguage:+ForbidParenthesizedLhsInAssignments
This mode is not recommended for production use,
as no stability/compatibility guarantees are given on
compiler or generated code. Use it at your own risk!
> Task :compileKotlin FAILED
BUILD FAILED in 4s
$ gradle compileKotlin      # as above but allWarningsAsErrors.set(false)
w: ATTENTION!
BUILD SUCCESSFUL in 5s
```

#### E25. Which options reach test sources

- **[FH]** A test file with three violations was added to each project. Explicit API mode is not applied to
  tests in either tool (no visibility error for line 3). Everything passed through `freeCompilerArgs`, and
  warnings-as-errors, does apply to tests. In Gradle, `returnValueCheckerMode = Full` also reached the tests
  while `returnValueCheckerModeForTests` was unset, and the hidden `-XXexplicit-return-types=strict` produced
  a return-type error in the test file.

`TestSrc.kt`:

```kotlin
package t

fun noVisibilityInTest() = 1                                   // explicit API mode would reject this
fun own(): Int = 2
fun ignoredInTest() { own() }                                   // return value checker 'full' would reject this
fun uncheckedInTest(a: Any): List<String> = a as List<String>   // -Werror rejects this
```

```text
$ ./kotlin build      # strict module.yaml, test/t.kt added
✓ Compilation successful for 'toolchain' [jvm]
ERROR: warnings found and -Werror specified
ERROR: [RETURN_VALUE_NOT_USED] Unused return value of 'own'.
→ test/t.kt:5:23 (toolchain)
ERROR: [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
→ test/t.kt:6:47 (toolchain)
ERROR: Task ':toolchain:compileJvmTest' failed: Kotlin compilation failed with 3 errors (see above)
$ gradle compileTestKotlin      # final build.gradle.kts, src/test/kotlin/T.kt added
> Task :compileTestKotlin FAILED
e: src/test/kotlin/T.kt:3:5 [NO_EXPLICIT_RETURN_TYPE_IN_API_MODE] Return type must be specified in explicit API mode.
e: src/test/kotlin/T.kt:5:23 [RETURN_VALUE_NOT_USED] Unused return value of 'own'.
e: src/test/kotlin/T.kt:6:47 [UNCHECKED_CAST] Unchecked cast of 'Any' to 'List<String>'.
BUILD FAILED in 4s
```

#### E23. Compile-time effect

- **[FH]** Corpus: 300 generated files, 58,500 lines, sealed hierarchies, `when` expressions, collection
  pipelines, every declaration `public` with explicit types (9,000 `public` keywords), so that it compiles
  without diagnostics under all configurations. One file looks like this (first lines of `M0.kt`):

```kotlin
package bench.m0

public sealed interface Node0
public data class Leaf0x0(val value: Int, val label: String) : Node0
// ... five more leaves ...
public data class Branch0(val left: Node0, val right: Node0) : Node0

public fun eval0(n: Node0): Int = when (n) {
    is Leaf0x0 -> n.value + 0 + n.label.length
    // ...
    is Branch0 -> eval0(n.left) + eval0(n.right)
}

public fun compute0x0(input: List<Int>, seed: Int): Map<String, Int> {
    val filtered: List<Int> = input.filter { it % 2 != seed % 2 }.map { it * 1 + seed }
    val grouped: Map<Int, List<Int>> = filtered.groupBy { it % 3 }
    val result: MutableMap<String, Int> = mutableMapOf()
    for (entry in grouped) {
        val total: Int = entry.value.fold(0) { acc, v -> acc + v }
        if (total > seed) { result["k${entry.key}"] = total } else { result["s${entry.key}"] = seed - total }
    }
    return result.toMap()
}
```

- **[FH]** Method: full, non-incremental command-line compile of the whole directory in a fresh JVM, three
  runs per configuration, wall-clock seconds including JVM start, nothing else running. Configurations:
  *baseline* = no options; *strict-supported* = `-Werror -Wextra -progressive -Xexplicit-api=strict
  -Xreturn-value-checker=full -Xconsistent-data-class-copy-visibility -Xstrict-equality-for-structural-classes
  -Xname-based-destructuring=name-mismatch -Xjsr305=strict`; *strict+verify+debugchecks* = the same plus
  `-Xverify-ir=error -Xcheck-phase-conditions -Xvalidate-bytecode -XXdebug-level-compiler-checks`.

```text
baseline run1 rc=0 17.65s diagnostics=0
baseline run2 rc=0 17.92s diagnostics=0
baseline run3 rc=0 17.77s diagnostics=0
strict-supported run1 rc=0 19.07s diagnostics=0
strict-supported run2 rc=0 18.43s diagnostics=0
strict-supported run3 rc=0 18.7s diagnostics=0
strict+verify+debugchecks run1 rc=0 19.53s diagnostics=0
strict+verify+debugchecks run2 rc=0 20.09s diagnostics=0
strict+verify+debugchecks run3 rc=0 19.85s diagnostics=0
baseline run1 rc=0 17.7s diagnostics=0
baseline run2 rc=0 17.91s diagnostics=0
baseline run3 rc=0 17.7s diagnostics=0
```

  | Configuration | Median | Against baseline (17.7 to 17.8 s) |
  |---|---|---|
  | baseline (run before and after) | 17.77 s and 17.70 s | n/a |
  | strict-supported | 18.70 s | about +5% |
  | strict + self-checks + debug-level checks | 19.85 s | about +12% |

- **[FH]** An earlier, noisier series (other builds were running on the machine) gave the same ordering:
  baseline 17.4 to 19.1 s; `-Wextra -Xexplicit-api=strict` 18.4 to 20.4 s; strict-supported 18.4 to 19.9 s;
  strict with self-checks 19.8 to 21.5 s; with `-XXdebug-level-compiler-checks` 20.9 to 24.1 s; strict with
  the hidden switches 18.8 to 23.8 s.
- **[FH]** A build that fails in the front end stops early: the same corpus under `-Werror -Wextra` without
  explicit API mode (9,000 `REDUNDANT_VISIBILITY_MODIFIER` warnings, then the `-Werror` failure) returned in
  9.75 s and 9.68 s.

#### Options that conflict or need care

Each row is first-hand unless marked.

| Combination | What happens | What to do | Evidence |
|---|---|---|---|
| `-Werror -Wextra` without explicit API mode | Every explicit `public` is `REDUNDANT_VISIBILITY_MODIFIER` and fails the build | Use explicit API mode in all modules, or in none | E05 |
| `-Werror` plus a redundant, deprecated or removed flag | `REDUNDANT_CLI_ARG` / `DEPRECATED_CLI_ARG` / `REMOVED_CLI_ARG` fails the build | Delete the flag; as a stop-gap `-Xwarning-level=REDUNDANT_CLI_ARG:disabled` | E17, E18 |
| `-Werror -nowarn` | `-Werror` wins; warnings are still printed and still fail | To exempt one diagnostic use `-Xwarning-level=NAME:warning` | E03 |
| `-progressive` with `-language-version` below 2.5 | `COMPILER_ARGUMENTS_WARNING`, fatal under `-Werror` | Leave the language version at its default | E26 |
| `-Werror -language-version 2.6` | `EXPERIMENTAL_LANGUAGE_VERSION`, fatal | Use `-progressive` to get the 2.6 errors early | E26 |
| `-Werror -language-version 2.2` | `DEPRECATED_LANGUAGE_VERSION`, fatal | Do not pin old language versions | E26 |
| `-Xname-based-destructuring=name-mismatch` and `=complete` together | Unnamed warning "passed multiple times ... The last value will be used"; not fatal | Pick one. `only-syntax` is the default and is reported as redundant | E26, E17 |
| `-Xexplicit-api=strict` with `-XXexplicit-return-types=strict` | Accepted by the command-line compiler, the Toolchain and Gradle, although the hidden option's help text says not to combine them | Works today; unsupported | E05, E21, E22, E26 |
| `-XXLanguage:+...` with Gradle `allWarningsAsErrors` | Build fails on the "unsafe internal compiler arguments" notice | Do not use `-XXLanguage` in Gradle strict builds | E22 |
| `-Xdont-warn-on-error-suppression` | Reopens `@Suppress` of compile errors, even under `-Werror` | Never set it | E13 |
| `-Xno-call-assertions`, `-Xno-param-assertions`, `-Xno-receiver-assertions` | Remove run-time null checks on Java values | Never set them | E09 |
| `-opt-in=<marker>` | Waives a marker for the whole module, invisible in sources | Keep the list empty in core modules; use `@OptIn` at the use site | E10 |
| `explicitApi` and test sources | Not applied to tests in either tool; `freeCompilerArgs` are | Expect `full` return-value checking and `-Werror` in tests; relax with `returnValueCheckerModeForTests` in Gradle if needed (untested) | E25 |
| `-Xreturn-value-checker=full` | Every function whose result may be ignored needs `@IgnorableReturnValue`, or the caller writes `val _ = f()` | Accept the annotation cost; it documents intent | E07 |
| `-Xjsr305=strict` | Documentation: "The `strict` value should be considered experimental" **[PS]** | Acceptable for a baseline; revisit on upgrade | [Java interop](https://kotlinlang.org/docs/java-interop.html) |
| `-Xverify-ir=error`, `-Xcheck-phase-conditions`, `-Xvalidate-bytecode`, `-XXdebug-level-compiler-checks` | No source diagnostics; about 6% slower; the last one "can slow compiler down or even crash it" | Use in CI at most; they guard against compiler bugs, not program bugs | E18, E23 |
| `-Xassertions=always-enable` | Changes run-time behaviour only | Optional; prefer `require`/`check` over `assert` | E19 |
| Toolchain key `languageFeatures` | Deprecated in the tool's own description | Use `freeCompilerArgs` | `./kotlin show settings` (key list above) |
| Gradle `freeCompilerArgs` | Announced for deprecation **[PS]** | Prefer DSL properties where they exist (`extraWarnings`, `returnValueCheckerMode`, `explicitApi()`) | [Gradle compiler options](https://kotlinlang.org/docs/gradle-compiler-options.html) |

#### E26. Conflict checks on the clean file

```text
$ kotlinc -Werror -language-version 2.6 Clean.kt
warning: [EXPERIMENTAL_LANGUAGE_VERSION] Language version 2.6 is experimental, there are no backwards compatibility guarantees for new language and library features. Use the stable version 2.5 instead.
error: warnings found and -Werror specified
=> compiler exit code 1, class files: 0
$ kotlinc -Werror -progressive -language-version 2.4 Clean.kt
warning: [COMPILER_ARGUMENTS_WARNING] '-progressive' is meaningful only for the latest language version (2.5), while this build uses 2.4
error: warnings found and -Werror specified
=> compiler exit code 1, class files: 0
$ kotlinc -Werror -Xname-based-destructuring=name-mismatch -Xname-based-destructuring=complete Clean.kt
warning: argument '-Xname-based-destructuring' is passed multiple times: 'name-mismatch', 'complete'. The last value will be used.
=> compiler exit code 0, class files: 4
$ kotlinc -Werror -Xexplicit-api=strict -XXexplicit-return-types=strict Clean.kt
=> compiler exit code 0, class files: 4
$ kotlinc -Werror -language-version 2.2 Clean.kt
warning: [DEPRECATED_LANGUAGE_VERSION] Language version 2.2 is deprecated and its support will be removed in a future version of Kotlin. Update the version to 2.3.
error: warnings found and -Werror specified
=> compiler exit code 1, class files: 0
```

### Inferences

- A sensible default for this project is the recommended set (first YAML block): every option in it is
  printed by `-help` or `-X`, was verified to produce a diagnostic, and costs about 5% compile time. The
  maximal additions buy little: the self-checks find compiler bugs rather than program bugs, and the three
  `-XXLanguage` switches did not change any result in my tests.
- `-XXexplicit-return-types=strict` is the one hidden switch with a clear benefit (internal and private
  functions, and tests, get explicit return types). Because it is undocumented, the durable way to get the
  same effect is a linter rule; the switch can serve until that rule exists.
- The strict set should be owned in one place (a convention plugin in Gradle, a shared template in the
  Toolchain) because it must be revisited at each Kotlin release: more than a dozen strictness-related flags
  changed status by 2.5.0, and a stale flag now fails the build.
- ABI validation exists only in Gradle. If the project stays on the Kotlin Toolchain, a public-surface diff
  for the verified core would need a separate step.

### Gaps

- The maximal Toolchain configuration was only run against the clean file, not against `Bad.kt`.
- `returnValueCheckerModeForTests`, `explicitApiWarning()` and the Gradle `optIn` list were not exercised.
- Incremental builds, the Kotlin daemon, and multi-module builds were not benchmarked. The numbers are
  full-rebuild, single-module, synthetic-corpus figures from one machine with three runs each, so the
  percentages are indicative only.
- No test with compiler plugins (serialization, Compose, a verifier plugin) under `-Xverify-ir=error`; plugin
  IR is where those self-checks are most likely to fire.
- Maven and the Kotlin command-line runner (`kotlinc` distribution) were not configured; the option names are
  the same but the build-tool wiring was not tested.
- Kotlin Toolchain behaviour is specific to 0.15.0 (Alpha); key names may change.
