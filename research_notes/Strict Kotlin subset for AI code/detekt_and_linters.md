# detekt and the Kotlin linter ecosystem (December 2026): can a conventional linter enforce a strict, "AI-friendly" Kotlin subset, or does it take a compiler plugin?

State of 2026-12-20. Kotlin 2.5.0 (released 2026-12-02) is the only Kotlin version considered.

How to read the evidence tags:

- **[first-hand]**: I ran it. Machine: macOS arm64, Temurin JDK 24.0.2, `kotlinc` 2.5.0 (the `kotlin-compiler-embeddable-2.5.0` jar), detekt CLI fat jar `detekt-cli-2.0.0-alpha.8-all.jar` (98,925,231 bytes, sha256 `ccd64e300167dea08270c51b67d5aee0cf1d5f89b1be9f03da8a9dfd4f7dcc4c`) and `detekt-cli-1.23.8-all.jar` (sha256 `2ce2ff952e150baf28a29cda70a363b0340b3e81a55f43e51ec5edffc3d066c1`), Kotlin Toolchain 0.15.0. Configs, sources and trimmed output are inline because the scratch directory is temporary. In commands, `$DETEKT` stands for `java -jar detekt-cli-2.0.0-alpha.8-all.jar`, `$CP` for `kotlin-stdlib-2.5.0.jar:kotlinx-coroutines-core-jvm-1.11.0.jar`, and "full flags" for `--analysis-mode full --classpath $CP --jvm-target 17 --jdk-home <JDK 24>`.
- **[primary]**: read from the linked primary source (documentation, source file at a release tag, release metadata, paper abstract). Sections 3 and 7 and the precedent part of section 8 were gathered by three sub-researchers who fetched the linked pages; quotations there are as extracted by the fetch tool, so wording can differ slightly from the page.
- **[unverified]**: seen only as a search snippet, or reported without my being able to open the source. Treat as a lead, not a fact.

Terms: *light* mode = detekt without compiler information (syntax tree only); *full* mode = detekt with the Kotlin Analysis API (resolved types and calls), which needs the classpath. *AA* = Kotlin Analysis API. *FIR checker* = a check that runs inside the K2 compiler front end through a compiler plugin.

## 1. What is detekt's status: versions, cadence, Kotlin 2.5.0 support, the Analysis API migration, maintainers, known limitations?

### Takeaway

detekt is actively maintained and tracks Kotlin quickly, but the only build that understands Kotlin 2.5.0 semantically is a pre-release: `dev.detekt:*:2.0.0-alpha.8` (2026-12-11, built on Kotlin 2.5.0 nine days after that release). The last stable release, 1.23.8 (2025-02-21, built on Kotlin 2.0.21), still parses 2.5 syntax but silently loses its type-aware findings on a 2.5 classpath. The 2.0 line rewrote all type-aware rules on the Analysis API, removed the compiler-plugin variant, has had 9 alphas in 15 months and has no announced final release date.

### Cited Findings

Versions and cadence

- **[first-hand]** Maven Central metadata: `io.gitlab.arturbosch.detekt:detekt-cli` ends at 1.23.8 (last updated 2025-02-21); the new group `dev.detekt:detekt-cli` lists `2.0.0-alpha.0` to `2.0.0-alpha.8` (last updated 2026-12-11). — [old group](https://repo1.maven.org/maven2/io/gitlab/arturbosch/detekt/detekt-cli/maven-metadata.xml), [new group](https://repo1.maven.org/maven2/dev/detekt/detekt-cli/maven-metadata.xml)
- **[first-hand]** GitHub release dates (API listing, 2026-12-20). Stable: 1.23.6 2024-03-25, 1.23.7 2024-09-08, 1.23.8 2025-02-21 (the last release not marked pre-release). 2.0 line: alpha.0 2025-09-04, alpha.1 2025-10-21, alpha.2 2026-01-27, alpha.3 2026-04-24, alpha.4 2026-06-13, alpha.5 2026-06-17, alpha.6 2026-08-04, alpha.7 2026-11-29, alpha.8 2026-12-11. — [detekt releases](https://github.com/detekt/detekt/releases)
- **[primary]** Compatibility table (what each detekt version is built and tested with):

  | detekt | Gradle | Kotlin | AGP | Java target | max JDK tested |
  |---|---|---|---|---|---|
  | 2.0.0-alpha.8 | 9.9.4 | 2.5.0 | 9.5.3 | 17 | 25 |
  | 2.0.0-alpha.7 | 9.9.3 | 2.4.21 | 9.5.3 | 17 | 25 |
  | 2.0.0-alpha.6 | 9.6.1 | 2.4.10 | 9.3.1 | 1.8 | 25 |
  | 2.0.0-alpha.5 | 9.5.1 | 2.4.0 | 9.2.1 | 1.8 | 25 |
  | 2.0.0-alpha.3 | 9.3.1 | 2.3.21 | 9.1.1 | 1.8 | 25 |
  | 2.0.0-alpha.2 | 9.3.0 | 2.3.0 | 9.0.0 | 1.8 | 25 |
  | 2.0.0-alpha.1 | 9.1.0 | 2.2.20 | 8.13.0 | 1.8 | 25 |
  | 2.0.0-alpha.0 | 8.13.0 | 2.2.10 | 8.13.0 | 1.8 | 21 |
  | 1.23.8 | 8.12.1 | 2.0.21 | 8.8.1 | 1.8 | 21 |
  | 1.23.7 | 8.10 | 2.0.10 | 8.5.2 | 1.8 | 21 |

  The page says "We try to provide **backward compatibility** when possible, although that's not always trivial (especially with AGP or across minor versions of Kotlin)" and makes no statement about which Kotlin versions a given detekt can analyse. — [detekt compatibility](https://detekt.dev/docs/introduction/compatibility)
- **[first-hand]** GitHub API, 2026-12-20: 7,142 stars, 166 open issues, Apache-2.0, last push the same day (commit "Revert call toString on safe call (#10035)"). Milestone `2.0.0`: 27 open, 1,350 closed, no due date. Top contributors by commit count: renovate bot 1,350, arturbosch 1,277, 3flex 959, schalkms 875, BraisGabin 747, cortinico 319. The names that appear on the 2026 changes and discussions I read are BraisGabin, 3flex and cortinico. — [detekt repository](https://github.com/detekt/detekt), [milestones](https://github.com/detekt/detekt/milestones)

What changed in 2.0 (changelog)

- **[primary]** alpha.0: packages and Maven group moved to `dev.detekt`, Gradle plugin ids to `dev.detekt.*`; `threshold` options renamed to `allowedXxx`; `Issue` removed from `Rule`; a `RuleSet` now provides rule factories; `RequiresAnalysisApi` added and many rules migrated to the Analysis API; new rules such as `ForbiddenOptIn`. alpha.1: `BindingContext` (the K1 type-resolution API) removed; report ids `xml`→`checkstyle`, `md`→`markdown`. alpha.2: rule sets renamed (`documentation`→`comments`, `empty`→`emptyblocks`, `bugs`→`potentialbugs`). alpha.7: Java 17+ required, minimum Gradle 8.14, "`detekt-compiler-plugin` has been removed", new `standard-library` rule set, stricter YAML typing, CLI moved from JCommander to Clikt, new rules (`ForbiddenSuperclass`, `EqualsWithHashCodeUseSameFields`, `MissingStackTraceRecoverable`, ...). alpha.8: Kotlin 2.5.0, "uses official Kotlin Analysis API dependencies", custom rules "may need updates for Analysis API 2.5.0", `detekt-api` no longer exposes `kotlin-compiler`, the ktlint wrapper uses ktlint 2.0.0. — [detekt 2.0.0 changelog](https://detekt.dev/changelog-2.0.0/)
- **[primary]** The migration tracking issue "Migrate to Kotlin Analysis API" was closed on 2025-03-17. — [detekt#8021](https://github.com/detekt/detekt/issues/8021)
- **[first-hand]** In 2.0.0-alpha.8, 103 of the 238 bundled rules implement `RequiresAnalysisApi` and therefore run only in full mode (counted with `javap` over the rule classes in the CLI jar; table in section 2). — [RequiresAnalysisApi.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-api/src/main/kotlin/dev/detekt/api/RequiresAnalysisApi.kt)

Kotlin 2.5.0 support, tested

- **[first-hand]** detekt 2.0.0-alpha.8, full mode, on a file using Kotlin 2.x syntax (context parameters, `when` guard conditions, explicit backing fields, non-local `continue` in an inline lambda, `$$"""` interpolation): no compiler errors reported, one ordinary finding (`MagicNumber`).

  ```kotlin
  // Modern.kt (probe)
  context(logger: Logger)
  fun area(s: Shape): Int = when (s) {
      is Circle if s.r == 0 -> 0
      is Circle -> 3 * s.r * s.r
      is Rect -> s.w * s.h
  }.also { logger.log("area=$it") }

  class Counter {
      val values: List<Int>
          field = mutableListOf<Int>()
      fun add(x: Int) { values.add(x) }
  }

  fun firstNegative(xs: List<List<Int>>): Int? {
      for (row in xs) { row.forEach { if (it < 0) return it else if (it == 0) continue } }
      return null
  }

  fun schema(name: String): String = $$"""{"$id": "$$name"}"""
  ```
  ```
  $ $DETEKT --input sample/modern --analysis-mode full --classpath kotlin-stdlib-2.5.0.jar --jvm-target 17 --jdk-home <JDK>
  e: .../Modern.kt:14:18 This expression contains a magic number. Consider defining it to a well named constant. [MagicNumber]
  Analysis failed with 1 issues.
  ```
  — [detekt v2.0.0-alpha.8 release](https://github.com/detekt/detekt/releases/tag/v2.0.0-alpha.8)
- **[first-hand]** detekt 1.23.8 on the same Kotlin 2.5 code: light mode parses the probe file and reports the same single finding; `--language-version` accepts at most 2.2. With `--classpath` pointing at Kotlin 2.5.0 jars it prints, only under `--debug`, "module was compiled with an incompatible version of Kotlin. The binary version of its metadata is 2.5.0, expected version is 2.0.0" plus unresolved references, and the type-resolution rules then report less (on my risky sample: 33 findings; `SleepInsteadOfDelay`, `HasPlatformType` and `MapGetWithNotNullAssertionOperator` are missing, all of which 2.0.0-alpha.8 reports). Without `--debug` nothing indicates the loss. — [detekt v1.23.8 release](https://github.com/detekt/detekt/releases/tag/v1.23.8)

The compiler-plugin variant is gone

- **[primary]** PR "Remove `detekt-compiler-plugin`" (merged 2026-08-15, +2/−966 lines). The author's reasons: "Right now this plugin does nothing. It is just a really convoluted way of write `tasks.withType<KotlinCompile>().configureEach { dependsOn("detekt") }`"; "Even if we change the current implementation and we use the `KtFile`s again the gain will be really small because we still need to execute AA"; "Run a static analysis tool each time that you compile feels a bit too much to me." Another maintainer: "AA is the way and it's not currently feasible to have a fast compiler plugin that takes advantage of it. We would need an analysis platform that supports the compiler itself", and "it's going to break absolutely completely in (I think) Kotlin 2.5 because the extension point it uses will be removed". One user objected on 2026-10-31. — [detekt#9611](https://github.com/detekt/detekt/pull/9611)
- **[primary]** "Kotlin's Analysis API does not support semantic analysis with the compiler itself." — [detekt#8112](https://github.com/detekt/detekt/issues/8112)
- **[primary]** Migration guide: "The Kotlin compiler plugin is gone in 2.x … There is no replacement." — [detekt migration guide](https://detekt.dev/docs/next/introduction/migration)
- **[first-hand]** Release assets: v1.23.8 ships `detekt-compiler-plugin-2.0.21-1.23.8-all.jar` (built for Kotlin 2.0.21); the last 2.0 pre-release with such an asset is alpha.6 (`…-2.4.10-2.0.0-alpha.6`). No compiler-plugin artifact exists for Kotlin 2.5. — [detekt releases](https://github.com/detekt/detekt/releases)

Satellites lag behind

- **[first-hand]** The IntelliJ plugin's latest release is v2.4.3 (2025-03-18, "Based on detekt 1.23.8"); on 2026-12-20 its `main` branch still pins `detekt = "1.23.8"` with the old `io.gitlab.arturbosch.detekt` artifacts, and its last commit is from 2026-11-12. — [detekt-intellij-plugin libs.versions.toml](https://github.com/detekt/detekt-intellij-plugin/blob/main/gradle/libs.versions.toml), [releases](https://github.com/detekt/detekt-intellij-plugin/releases)
- **[first-hand]** The official custom-rule template still depends on `io.gitlab.arturbosch.detekt:detekt-api:1.23.8` and uses the 1.x rule API (`Issue`, `Severity`, `Debt`, `CodeSmell`); the in-repo `detekt-sample-extensions` module at tag v2.0.0-alpha.8 pins `detekt-api` alpha.7. — [detekt-custom-rule-template build.gradle.kts](https://github.com/detekt/detekt-custom-rule-template/blob/main/build.gradle.kts), [detekt-sample-extensions](https://github.com/detekt/detekt/tree/v2.0.0-alpha.8/detekt-sample-extensions)

Known limitations found while testing 2.0.0-alpha.8 (all **[first-hand]**; details in sections 4 to 6)

- Rules that need the Analysis API are skipped in light mode without failing or warning. A config that activates only two such rules exits 0 with zero findings; the only trace is under `--debug`: "The rule 'ImmutableCoreState' requires type resolution but it was run without it." The migration guide confirms the design: "Rules skipped in `light` mode do not fail the run — they are simply marked inactive." — [detekt migration guide](https://detekt.dev/docs/next/introduction/migration)
- An incomplete classpath in full mode silently loses findings: dropping the coroutines jar from `--classpath` changed the strict run from 156 to 154 findings with no message.
- Code that does not compile does not fail the run. Output: "There were 3 compiler errors found during analysis. This affects accuracy of reporting." and the exit code is determined by the findings alone. — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli)
- `@Suppress("ALL")` hides every finding on the annotated element, including the findings of the two rules meant to forbid suppression (section 4). — [Suppressions.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-core/src/main/kotlin/dev/detekt/core/suppressors/Suppressions.kt)
- Small configuration traps that validation does not catch: `ForbiddenOptIn` matches the simple annotation name, so a fully qualified name silently matches nothing; `--help` and the CLI docs list the report id `md`, but `-r md:<path>` writes nothing and exits 0, while `-r markdown:<path>` works.

### Inferences

- For Kotlin 2.5.0, "detekt" means 2.0.0-alpha.8. Version 1.23.8 is only usable as a syntax-level linter, and its silent degradation on 2.5 classpaths makes it risky to keep around.
- The alpha label describes API and configuration churn more than analysis quality: every alpha renamed options, rule sets or report ids. A strict profile built today will need small config edits at each detekt bump until 2.0.0 final.
- detekt's turnaround for a new Kotlin release (9 days for 2.5.0) is short because it now consumes the official Analysis API artifacts instead of the compiler's internals; the price was the loss of the compile-time plugin.
- Day-to-day maintenance appears to rest on about three people; the project has no vendor behind it.

### Gaps

- No release date or beta/RC plan for 2.0.0 was found; the milestone has no due date.
- I did not test the 1.23.8 compiler-plugin jar against `kotlinc` 2.5.0; the maintainers' expectation that it breaks is quoted above, not verified.
- `--all-rules` on 1.23.8 produced the same counts as the default config in my runs; I did not find out why, so no claim is made about it.
- Whether detekt's full mode loads Kotlin compiler plugins (to see plugin-generated declarations) was not checked.

## 2. Which rules exist, and which matter for correctness and for keeping AI-written code small and reviewable?

### Takeaway

detekt 2.0.0-alpha.8 bundles 238 rules in 10 rule sets, 129 of them on by default; 103 need full analysis. The rules most useful for a strict subset (`Forbidden*`, `LateinitUsage`, `GlobalCoroutineUsage`, `CognitiveComplexMethod`, `ElseCaseInsteadOfExhaustiveWhen`, the coroutine-cancellation rules) are off by default, and there is no built-in rule for several obvious subset restrictions: banning `var` properties, banning `as` casts, banning mutable collection types in public API, or banning stateful `object`s.

### Cited Findings

Inventory

- **[first-hand]** Counted from the default config generated by the CLI (`--generate-config`) and from `javap` over the rule classes (does the class implement `RequiresAnalysisApi`?):

  | Rule set | Rules | Active by default | Need full analysis | Active by default and need full analysis |
  |---|---|---|---|---|
  | comments | 10 | 0 | 0 | 0 |
  | complexity | 13 | 7 | 2 | 1 |
  | coroutines | 10 | 4 | 9 | 4 |
  | empty-blocks | 15 | 15 | 0 | 0 |
  | exceptions | 15 | 13 | 4 | 4 |
  | naming | 21 | 13 | 4 | 2 |
  | performance | 6 | 2 | 2 | 1 |
  | potential-bugs | 34 | 18 | 24 | 12 |
  | standard-library | 33 | 19 | 26 | 16 |
  | style | 81 | 38 | 32 | 12 |
  | **Total** | **238** | **129** | **103** | **52** |

  For comparison, 1.23.8 has 210 rules in 9 rule sets, 116 active. — [default-detekt-config.yml at v2.0.0-alpha.8](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-core/src/main/resources/default-detekt-config.yml)
- **[first-hand]** Optional rule-set jars published next to the CLI: `detekt-rules-libraries` (3 rules: `ForbiddenPublicDataClass`, `LibraryCodeMustSpecifyReturnType`, `LibraryEntitiesShouldNotBePublic`, all active in its own config), `detekt-rules-ruleauthors`, and `detekt-rules-ktlint-wrapper` (36.5 MB; 99 wrapped ktlint rules, `autoCorrect: true`). — [detekt extensions docs](https://detekt.dev/docs/introduction/extensions)
- **[first-hand]** Every finding has severity `error` unless configured otherwise, and the CLI exits with 2 on any finding (exit codes: 0 clean, 1 unexpected error, 2 findings, 3 invalid config; I observed 0, 2 and 3). — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli)

(a) Rules relevant to correctness. "Full" = needs full analysis. Defaults are from the default config; the "needs full" column is from `javap`. Source for all rows: [default-detekt-config.yml](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-core/src/main/resources/default-detekt-config.yml) **[first-hand]**.

| Rule | Set | On by default | Full | What it reports / defaults |
|---|---|---|---|---|
| `UnsafeCallOnNullableType` | potential-bugs | yes | yes | every `!!` |
| `UnsafeCast` | potential-bugs | yes | yes | only casts that can never succeed; an ordinary `x as User` is not reported |
| `CastNullableToNonNullableType` | potential-bugs | no | yes | `ignorePlatformTypes=true` |
| `CastToNullableType` | potential-bugs | no | yes | `as T?` |
| `MapGetWithNotNullAssertionOperator` | standard-library | yes | yes | `map[key]!!` |
| `NullableToStringCall` | potential-bugs | no | yes | nullable value in a string template or `toString()` |
| `NullCheckOnMutableProperty` | potential-bugs | no | yes | null check on a `var` property |
| `HasPlatformType` | potential-bugs | yes | yes | public declaration with an inferred Java platform type |
| `UnnecessaryNotNullOperator`, `UnnecessarySafeCall` | potential-bugs | yes | yes | |
| `LateinitUsage` | potential-bugs | no | no | every `lateinit`; `ignoreOnClassesPattern=''` |
| `IgnoredReturnValue` | potential-bugs | yes | yes | `restrictToConfig=true`: only functions carrying annotations such as `CheckResult`/`CheckReturnValue` and configured types |
| `ElseCaseInsteadOfExhaustiveWhen` | potential-bugs | no | yes | `else` in a `when` over an enum or sealed subject |
| `UnreachableCode`, `UnreachableCatchBlock`, `UnusedUnaryOperator` | potential-bugs | yes | yes | |
| `AvoidReferentialEquality` | potential-bugs | yes | yes | |
| `EqualsWithHashCodeExist`, `EqualsAlwaysReturnsTrueOrFalse`, `WrongEqualsTypeParameter` | potential-bugs | yes | no | |
| `EqualsWithHashCodeUseSameFields` | potential-bugs | no | no | new in alpha.7 |
| `ImplicitDefaultLocale` | potential-bugs | yes | yes | |
| `InvalidRange`, `UselessPostfixExpression`, `ExplicitGarbageCollectionCall` | potential-bugs | yes | no | |
| `MissingSuperCall` | potential-bugs | yes | yes | |
| `PropertyUsedBeforeDeclaration`, `UnnecessaryNotNullCheck`, `IgnoredJavaDefaultMethod`, `Deprecation` | potential-bugs | no | yes | |
| `UnconditionalJumpStatementInLoop`, `MissingPackageDeclaration` | potential-bugs | no | no | |
| `ExitOutsideMain` | potential-bugs | no | yes | `exitProcess`/`System.exit` outside `main` |
| `ImplicitUnitReturnType` | potential-bugs | no | yes | `allowExplicitReturnType=true` |
| `DoubleMutabilityForCollection` | standard-library | yes | yes | `var` holding a mutable collection |
| `DontDowncastCollectionTypes`, `MissingUseCall` | standard-library | no | yes | |
| `NoNameShadowing` | naming | yes | yes | |
| `SwallowedException` | exceptions | yes | no | `allowedExceptionNameRegex='_\|(ignore\|expected).*'` |
| `TooGenericExceptionCaught`, `TooGenericExceptionThrown` | exceptions | yes | no | same name allow-list for the caught variant |
| `ThrowingExceptionsWithoutMessageOrCause`, `ThrowingExceptionFromFinally`, `PrintStackTrace`, `RethrowCaughtException` | exceptions | yes | no | |
| `ReturnFromFinally`, `InstanceOfCheckForException`, `ErrorUsageWithThrowable` | exceptions | yes | yes | |
| `NotImplementedDeclaration` | exceptions | no | no | `TODO()` |
| `EmptyCatchBlock` | empty-blocks | yes | no | same name allow-list |
| `GlobalCoroutineUsage` | coroutines | no | no | |
| `InjectDispatcher`, `SleepInsteadOfDelay`, `RedundantSuspendModifier`, `SuspendFunWithFlowReturnType` | coroutines | yes | yes | |
| `SuspendFunSwallowedCancellation`, `SuspendFunInFinallySection`, `SuspendFunWithCoroutineScopeReceiver`, `CoroutineLaunchedInTestWithoutRunTest`, `MissingStackTraceRecoverable` | coroutines | no | yes | |
| `VarCouldBeVal` | style | yes | yes | `ignoreLateinitVar=false`; reported none of the public or top-level `var`s in my sample |
| `CanBeNonNullable` | style | no | yes | |
| `UnusedParameter`, `UnusedVariable`, `UnusedPrivateProperty`, `UnusedPrivateFunction` | style | yes | yes | |

(b) Rules that keep code small and reviewable. Source: same default config **[first-hand]**.

| Rule | Set | On by default | Full | Default limit |
|---|---|---|---|---|
| `CyclomaticComplexMethod` | complexity | yes | no | `allowedComplexity=14` (1.23.8: `threshold=15`); `ignoreSingleWhenExpression`, `ignoreSimpleWhenEntries`, `ignoreNestingFunctions`, `ignoreLocalFunctions` all false; `nestingFunctions=[also, apply, forEach, isNotNull, ifNull, let, run, use, with]` |
| `CognitiveComplexMethod` | complexity | no | no | `allowedComplexity=15` |
| `LongMethod` | complexity | yes | no | `allowedLines=60` |
| `LargeClass` | complexity | yes | no | `allowedLines=600` |
| `LongParameterList` | complexity | yes | yes | 5 function / 6 constructor parameters; `ignoreDataClasses=true` |
| `NestedBlockDepth` | complexity | yes | no | `allowedDepth=4` |
| `ComplexCondition` | complexity | yes | no | `allowedConditions=3` |
| `TooManyFunctions` | complexity | yes | no | 11 per file, class, interface, object, enum |
| `ComplexInterface` | complexity | no | no | `allowedDefinitions=10` |
| `MethodOverloading` | complexity | no | no | `allowedOverloads=6` |
| `NamedArguments` | complexity | no | yes | `allowedArguments=3` |
| `StringLiteralDuplication` | complexity | no | no | `allowedDuplications=2` |
| `LabeledExpression` | complexity | no | no | |
| `NestedScopeFunctions` | standard-library | no | yes | `allowedDepth=1` |
| `ReturnCount` | style | yes | no | `max=2` |
| `ThrowsCount` | style | yes | no | `max=2` |
| `LoopWithTooManyJumpStatements` | style | yes | no | `maxJumpCount=1` |
| `MaxChainedCallsOnSameLine` | style | no | yes | `maxChainedCalls=5` |
| `MagicNumber` | style | yes | no | many `ignore*` switches |

(c) Rules that forbid language features or APIs (the building blocks of a subset). Source: same default config, plus the linked rule sources **[first-hand]**.

| Rule | Set | On by default | Full | How it matches |
|---|---|---|---|---|
| `ForbiddenMethodCall` | style | no | yes | resolved callee, written as `pkg.Class.method`, `pkg.function(param.Types)` or `pkg.Class.<init>`; visits call, binary, prefix, postfix, qualified and callable-reference expressions but not the index operator ([source](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-rules-style/src/main/kotlin/dev/detekt/rules/style/ForbiddenMethodCall.kt)) |
| `ForbiddenImport` | style | no | no | import text with globs (`java.io.*`); a fully qualified use without an import is not seen |
| `ForbiddenAnnotation` | style | no | yes | resolved annotation class |
| `ForbiddenOptIn` | style | no | yes | simple name of the marker class in `@OptIn(X::class)` ([source](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-rules-style/src/main/kotlin/dev/detekt/rules/style/ForbiddenOptIn.kt)) |
| `ForbiddenSuperclass` | style | no | yes | new in alpha.7 |
| `ForbiddenNamedParam` | style | no | yes | |
| `ForbiddenSuppress` | style | no | no | literal text of the `@Suppress`/`@SuppressWarnings` arguments; does nothing if `rules` is empty; cannot itself be suppressed ([source](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-rules-style/src/main/kotlin/dev/detekt/rules/style/ForbiddenSuppress.kt)) |
| `ForbiddenComment` | style | yes | no | |
| `ForbiddenVoid` | style | yes | yes | |
| `LateinitUsage` | potential-bugs | no | no | |
| `DataClassShouldBeImmutable` | style | no | no | `var` in a data class only |
| `DoubleMutabilityForCollection` | standard-library | yes | yes | `var` + mutable collection only |
| `GlobalCoroutineUsage` | coroutines | no | no | |

How the two complexity numbers are computed

- **[primary]** Cyclomatic complexity as implemented: +1 for the function itself; +1 per `if`; +1 per loop (`for`, `while`, `do-while`); +1 per `break` and per `continue`; +1 per `&&`, `||` and `?:`; + the number of `when` entries, the `else` entry included (with `ignoreSimpleWhenEntries` only entries with a block body); + the number of `catch` clauses; +1 per call whose name is in `nestingFunctions` and that has a lambda with a body (matched by name, without type resolution). `return` and `throw` are not counted; local functions count unless `ignoreLocalFunctions`. The documentation words it as: conditionals `if`, `else if`, `when`; jumps `continue`, `break`; loops `for`, `while`, `do-while`, `forEach`; operators `&&`, `||`, `?:`; exceptions `catch`, `use`; scope functions `let`, `run`, `with`, `apply`, `also`. — [CyclomaticComplexity.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-metrics/src/main/kotlin/dev/detekt/metrics/CyclomaticComplexity.kt), [complexity rules docs](https://detekt.dev/docs/rules/complexity)
- **[primary]** Cognitive complexity as implemented (the source cites the SonarSource white paper): +(1 + current nesting depth) for each `if`, `when`, `for`, `while`, `do-while` and `catch`; an `else if` and a plain `else` each add a flat +1; nesting depth grows inside those bodies, inside lambdas and inside nested functions; +1 for each labelled `break`, `continue` or `return`; +1 for a recursive call (same name and argument count); a run of `&&`/`||` adds +1 for the first operator and +1 each time the operator kind changes. — [CognitiveComplexity.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-metrics/src/main/kotlin/dev/detekt/metrics/CognitiveComplexity.kt), [Cognitive Complexity white paper](https://www.sonarsource.com/docs/CognitiveComplexity.pdf)
- **[first-hand]** Worked example confirming both algorithms (limits set to 0 so that detekt prints the computed values; my prediction per line is in the comments):

  ```kotlin
  fun straight(a: Int): Int = a + 1

  fun branches(a: Int?, xs: List<Int>): Int {
      val b = a ?: 0                       // CC +1 (?:)            CoCo +0
      if (b > 0 && xs.isNotEmpty()) {      // CC +2 (if, &&)        CoCo +2 (if, one && sequence)
          for (x in xs) {                  // CC +1                 CoCo +2 (for, nesting 1)
              if (x == b) continue         // CC +2 (if, continue)  CoCo +3 (if, nesting 2)
          }
      } else if (b < 0) {                  // CC +1                 CoCo +1 (else if)
          return -1
      } else {                             // CC +0                 CoCo +1 (else)
          xs.forEach { println(it) }       // CC +1 (forEach name)  CoCo +0
      }
      return when (b) {                    // CC +3 (3 entries)     CoCo +1 (when)
          0 -> 0
          1 -> 1
          else -> 2
      }
  }
  ```
  ```
  e: Metrics.kt:3:5 The function straight appears to be too complex based on Cyclomatic Complexity (complexity: 1). [CyclomaticComplexMethod]
  e: Metrics.kt:5:5 The function branches appears to be too complex based on Cognitive Complexity (complexity: 10). [CognitiveComplexMethod]
  e: Metrics.kt:5:5 The function branches appears to be too complex based on Cyclomatic Complexity (complexity: 12). [CyclomaticComplexMethod]
  ```
  Predicted 1 + 11 = 12 and 10; detekt reports 12 and 10. — [CyclomaticComplexity.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-metrics/src/main/kotlin/dev/detekt/metrics/CyclomaticComplexity.kt)

### Inferences

- detekt's "cyclomatic complexity" is not McCabe's number. It also counts `break`, `continue`, `?:`, the `else` entry of a `when`, and scope-function calls by name. For the example above a textbook count of decision points gives about 8 or 9 where detekt gives 12, so thresholds from the literature (10, 15) are stricter in detekt than their name suggests.
- More than 40% of the rules, and most of the correctness-relevant ones (24 of 34 in potential-bugs, 9 of 10 in coroutines), need full analysis. A light-mode run is a style and size check; it is not a correctness check.
- The defaults are tuned for adoption in existing code bases, not for strictness: everything in table (c) except three rules is off. A strict profile has to switch on and configure the `Forbidden*` family by hand.
- Gaps in the built-in catalogue that a strict subset would want and that need custom rules: no `var` properties (outside data classes), no `as` casts, no mutable collection types in declarations, no stateful `object`, no mutable default arguments, no index operator on lists (section 4 shows each of these slipping through).

### Gaps

- The "what it reports" cells for rules I did not exercise are from rule names, default-config comments and the detekt rule documentation, not from testing each rule.
- I did not inventory the 81 style rules individually; only those relevant to a subset are listed.

## 3. Is there evidence that complexity limits improve correctness or reviewability?

### Takeaway

No threshold (10, 15 or otherwise) is empirically derived, and the literature does not show that complexity limits predict defects beyond what code size already predicts. Cognitive complexity correlates moderately with comprehension time and subjective ratings but not with comprehension correctness. Limits are defensible as cheap guardrails on size, nesting and the number of test paths, not as correctness predictors.

### Cited Findings

Origins of the thresholds

- **[unverified]** McCabe (1976) introduced the cyclomatic number v(G) and suggested 10 as an upper limit per module. Seen as a citation and snippet only. — [McCabe, "A Complexity Measure", IEEE TSE 1976](https://doi.org/10.1109/TSE.1976.233837)
- **[primary]** NIST Special Publication 500-235 (Watson and McCabe, 1996), as quoted in Microsoft's documentation: "The original limit of 10 as proposed by McCabe has significant supporting evidence, but limits as high as 15 have been used successfully as well. Limits over 10 should be reserved for projects that have several operational advantages…". Visual Studio's own rule CA1502 warns at 25. — [Microsoft: Code metrics, cyclomatic complexity](https://learn.microsoft.com/en-us/visualstudio/code-quality/code-metrics-cyclomatic-complexity)
- **[primary]** Cognitive Complexity (Campbell, SonarSource) is built on three rules (ignore shorthand structures, increment for each break in linear flow, increment for nesting). The author's framing: "Cyclomatic Complexity works very well for measuring testability, but not for maintainability". Sonar's rule S3776 defaults to 15, which is also the default in the Kotlin analyzer (`DEFAULT_THRESHOLD = 15`). — [SonarSource blog](https://www.sonarsource.com/blog/cognitive-complexity-because-testability-understandability/), [white paper](https://www.sonarsource.com/docs/CognitiveComplexity.pdf), [sonar-kotlin repository](https://github.com/SonarSource/sonar-kotlin)

"It mostly tracks size"

- **[unverified]** Shepperd (1988) argued that cyclomatic complexity is questionable both theoretically and empirically and often no better than lines of code. Snippet only. — [Shepperd, Software Engineering Journal 3(2)](https://doi.org/10.1049/sej.1988.0003)
- **[unverified]** El Emam et al. (2001) reported a "strong size confounding effect" for class-level object-oriented metrics: after controlling for size, the associations with fault-proneness largely disappeared. Snippet only; a 2021 replication (Tahir et al., EMSE) reportedly disputes part of this. — [El Emam et al., IEEE TSE 27(7)](https://doi.org/10.1109/32.935855)
- **[primary]** Jay et al. (2009): across about 1.2 million source files, lines of code explain roughly 90% of the variance of cyclomatic complexity at file level (abstract, paraphrased). — [Jay et al., JSEA 2(3)](https://www.scirp.org/journal/paperinformation?paperid=779)
- **[primary]** Landman et al. (2016), 17.6 million Java methods and 6.3 million C functions: "linear correlation between SLOC and CC is only moderate as caused by increasingly high variance"; the correlation is "not strong enough to conclude that CC is redundant with SLOC". The strong correlations reported earlier come from aggregating to file level. An R² of 0.44 at method level was seen as a snippet only. — [Landman et al., JSEP 28(7)](https://doi.org/10.1002/smr.1760), [open copy](https://ir.cwi.nl/pub/23938/)
- **[unverified]** Gil and Lalouche (2017): "the validity of a metric can be explained by its correlation to the size of the code artifact". Abstract snippet. — [Gil and Lalouche, EMSE 22(5)](https://doi.org/10.1007/s10664-017-9513-5)

Do the metrics capture understandability?

- **[primary]** Scalabrino et al. (2019), 444 human evaluations by 63 developers: "none of the 121 experimented metrics is able to capture code understandability, not even the ones assumed to assess quality attributes apparently related, such as code readability and complexity". — [Scalabrino et al., IEEE TSE](https://doi.org/10.1109/TSE.2019.2901468)
- **[primary]** Muñoz Barón, Wyrich and Wagner (2020), meta-analysis over 427 code snippets and about 24,000 human evaluations: weighted mean correlation of cognitive complexity with comprehension time 0.54, with subjective ratings −0.29, with correctness −0.13, with physiological measures 0.00; and "we do not know at what metric value a section of code can be considered too complex". — [Muñoz Barón et al., ESEM 2020](https://arxiv.org/abs/2007.12520)
- **[primary]** Peitek et al. (2021), fMRI study with 19 participants: "complexity metrics can-to a limited degree-explain programmers' cognition", and "a code's textual size drives programmers' attention". — [Peitek et al., ICSE 2021](https://doi.org/10.1109/ICSE43902.2021.00056)
- **[primary]** Esposito et al., 216 early-career developers: Spearman correlation with perceived understandability −0.38 for cyclomatic and −0.33 for cognitive complexity. — [Esposito et al., arXiv:2303.07722](https://arxiv.org/abs/2303.07722)
- **[unverified]** Lavazza et al. (2023): cognitive complexity "does not appear to fulfill the promise of being a significant improvement over previously proposed measures". Preprint snippet. — [Lavazza et al., JSS 197](https://doi.org/10.1016/j.jss.2022.111561)
- **[unverified]** Ajami, Woodbridge and Feitelson (2019), 222 programmers: syntactic constructs are not equally hard (for example, loops harder than conditionals), which flat counting ignores. Snippet. — [Ajami et al., EMSE 24(1)](https://doi.org/10.1007/s10664-018-9628-3)

Evidence specific to LLM-written or LLM-edited code (all reported by the sub-researcher at abstract level; treat as **[unverified]** leads)

- Borg et al. (2026) report that coding agents break more often on "unhealthy" code as scored by a commercial code-health metric (for example 19.3% versus 27.8% for one open model), with a small and statistically non-significant difference for a frontier model (13.2% versus 16.0%). The authors are affiliated with the vendor of the metric. — [arXiv:2601.02200](https://arxiv.org/abs/2601.02200)
- Sepidband et al. (2025) find the direction of the complexity effect to be model-dependent; Xie et al. (2026) report that "classical complexity metrics exhibit no consistent correlation with LLM performance". — [arXiv:2505.23953](https://arxiv.org/abs/2505.23953), [arXiv:2602.07882](https://arxiv.org/abs/2602.07882), see also [arXiv:2407.06153](https://arxiv.org/abs/2407.06153)

### Inferences

- A complexity limit in a strict profile is a size-and-shape limit. It bounds how much a reviewer or a verifier has to hold at once and how many paths a test or a proof must cover. That is a reasonable goal for AI-written code, but the limit should be justified that way, not by a claimed link to defect rates.
- Because the metrics are strongly size-related, `LongMethod`, `NestedBlockDepth` and `LongParameterList` deliver most of the same effect with numbers a person or an agent can reason about directly. If only one complexity metric is kept, cognitive complexity is the better fit for reviewability (it penalises nesting) and cyclomatic complexity for test or proof path count.
- For a formally verified core the relevant quantity is closer to cyclomatic complexity (paths and loop count drive verification conditions), with the caveat from section 2 that detekt's variant over-counts relative to McCabe.
- Literature thresholds do not transfer one to one to detekt because detekt counts more constructs.

### Gaps

- No study was found that tests whether enforcing a complexity limit (as opposed to measuring complexity) reduces defects.
- No Kotlin-specific empirical study was found; the evidence is Java, C and mixed-language.
- Several older sources (McCabe 1976, Shepperd 1988, El Emam 2001, Gil and Lalouche 2017) were only seen as snippets, and the LLM-related preprints were not read in full.

## 4. What does detekt catch at its strictest? (first-hand run on a risky Kotlin 2.5 sample)

### Takeaway

With every rule switched on, tightened limits and the `Forbidden*` rules configured, detekt in full mode reported 137 findings on 255 lines in about 3 seconds and caught 20 of my 25 planted risk patterns; in light mode it caught the size, exception and import patterns but none of the type-dependent ones. What it missed is exactly the set with no built-in rule (mutable public state, `as` casts, index access, arithmetic), about half of the output was documentation and style noise, and a single `@Suppress("ALL")` silences everything, including the rules that forbid suppression.

### Cited Findings

All findings in this section are **[first-hand]** with detekt 2.0.0-alpha.8 ([release](https://github.com/detekt/detekt/releases/tag/v2.0.0-alpha.8)); the configuration options used are documented in the [default config](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-core/src/main/resources/default-detekt-config.yml).

The strict configuration (`strict.yml`), run as `$DETEKT --input sample/src --build-upon-default-config --all-rules --config strict.yml [full flags]`:

(`--all-rules` activates every rule, including those off by default; `--build-upon-default-config` keeps the default parameters for everything not listed.)

```yaml
config:
  validation: true          # unknown rule names / options are reported
  warningsAsErrors: true    # ... and fail the run

complexity:
  CyclomaticComplexMethod:
    allowedComplexity: 10   # default 14
  CognitiveComplexMethod:
    allowedComplexity: 10   # default 15
  LongMethod:
    allowedLines: 30        # default 60
  LargeClass:
    allowedLines: 200       # default 600
  LongParameterList:
    allowedFunctionParameters: 4      # default 5
    allowedConstructorParameters: 6
    ignoreDefaultParameters: false
  NestedBlockDepth:
    allowedDepth: 2         # default 4
  ComplexCondition:
    allowedConditions: 2    # default 3
  TooManyFunctions:
    allowedFunctionsPerFile: 10
    allowedFunctionsPerClass: 10
    allowedFunctionsPerInterface: 10
    allowedFunctionsPerObject: 10
    allowedFunctionsPerEnum: 10

standard-library:
  NestedScopeFunctions:
    allowedDepth: 1

potential-bugs:
  IgnoredReturnValue:
    restrictToConfig: false   # default true
  CastNullableToNonNullableType:
    ignorePlatformTypes: false
  ImplicitUnitReturnType:
    allowExplicitReturnType: true

exceptions:
  SwallowedException:
    ignoredExceptionTypes: []
    allowedExceptionNameRegex: '$^'     # no "ignored"/"expected" naming escape
  TooGenericExceptionCaught:
    allowedExceptionNameRegex: '$^'

empty-blocks:
  EmptyCatchBlock:
    allowedExceptionNameRegex: '$^'

style:
  ReturnCount:
    max: 2
    excludeGuardClauses: true
  ForbiddenMethodCall:
    methods:
      - value: 'kotlin.runCatching'
        reason: 'catches Throwable including CancellationException; return a sealed result type instead.'
      - value: 'kotlin.TODO'
        reason: 'unfinished code must not be merged.'
      - value: 'kotlin.io.println'
        reason: 'no console output in library code.'
      - value: 'kotlin.io.print'
        reason: 'no console output in library code.'
      - value: 'java.lang.System.exit'
        reason: 'only main may end the process.'
      - value: 'java.lang.Thread.sleep'
        reason: 'blocking call.'
      - value: 'java.lang.Class.forName'
        reason: 'reflection is outside the subset.'
      - value: 'java.util.Random.<init>'
        reason: 'unseeded randomness; inject a source of randomness.'
      - value: 'kotlin.collections.first(kotlin.collections.List)'
        reason: 'partial function; use firstOrNull().'
      - value: 'kotlin.collections.List.get'
        reason: 'partial function; use getOrNull().'
  ForbiddenImport:
    forbiddenImports:
      - value: 'kotlinx.coroutines.GlobalScope'
        reason: 'unstructured concurrency.'
      - value: 'java.util.Random'
        reason: 'non-deterministic.'
      - value: 'java.io.*'
        reason: 'I/O belongs in the shell, not in the core.'
      - value: 'kotlin.reflect.*'
        reason: 'reflection is outside the subset.'
      - value: 'java.lang.reflect.*'
        reason: 'reflection is outside the subset.'
  ForbiddenAnnotation:
    annotations:
      - value: 'kotlin.Suppress'
        reason: 'findings must be fixed, not suppressed.'
      - value: 'java.lang.SuppressWarnings'
        reason: 'findings must be fixed, not suppressed.'
      - value: 'kotlin.jvm.JvmField'
        reason: 'exposes a mutable field.'
  ForbiddenOptIn:
    markerClasses:
      - value: 'DelicateCoroutinesApi'   # simple name; the fully qualified name silently matches nothing
        reason: 'delicate API.'
      - value: 'ExperimentalStdlibApi'
        reason: 'experimental API.'
  ForbiddenSuppress:
    rules:
      - 'ForbiddenAnnotation'
      - 'ForbiddenMethodCall'
      - 'ForbiddenImport'
      - 'ForbiddenOptIn'
      - 'UnsafeCallOnNullableType'
      - 'UnsafeCast'
      - 'UNCHECKED_CAST'
      - 'LateinitUsage'
      - 'CyclomaticComplexMethod'
      - 'CognitiveComplexMethod'
      - 'LongMethod'
      - 'NestedBlockDepth'
      - 'SwallowedException'
      - 'TooGenericExceptionCaught'
      - 'GlobalCoroutineUsage'
      - 'DataClassShouldBeImmutable'
      - 'DoubleMutabilityForCollection'
```

The sample: three files, 255 lines. `risky/Risky.kt` (211 lines, patterns labelled R01 to R25):

```kotlin
package risky

import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.io.File
import java.util.Random

enum class Status { ACTIVE, BLOCKED, DELETED }

// R01 data class with var property, nullable field and mutable collection
data class User(var name: String?, val tags: MutableList<String>, val status: Status)

interface UserRepo {
    fun find(id: String): User?
    fun delete(id: String): Boolean
    suspend fun fetchRemote(id: String): User
}

// R02 mutable top-level state
var counter: Int = 0

// R03 mutable collection exposed through a val
val registry: MutableList<String> = mutableListOf()

// R04 var that also holds a mutable collection
var cache: MutableMap<String, Any> = mutableMapOf()

// R05 singleton with mutable state
object Session {
    var current: User? = null
}

class UserService {
    // R06 lateinit
    lateinit var repo: UserRepo

    // R07 public var property
    var lastUser: User? = null

    // R08 not-null assertions
    fun nameLength(u: User?): Int = u!!.name!!.length

    // R09 unchecked cast (generic) and unsafe cast
    fun firstName(x: Any): String = (x as List<String>)[0]

    fun asUser(x: Any): User = x as User

    // R10 unchecked cast hidden behind @Suppress
    @Suppress("UNCHECKED_CAST")
    fun <T> load(key: String): T = cache[key] as T

    // R11 map lookup with !!
    fun must(key: String): Any = cache[key]!!

    // R12 swallowed exception with a generic catch
    fun find(id: String): User? {
        try {
            return repo.find(id)
        } catch (e: Exception) {
            return null
        }
    }

    // R13 empty catch of Throwable
    fun delete(id: String) {
        try {
            repo.delete(id)
        } catch (e: Throwable) {
        }
    }

    // R14 runCatching in a suspend function (also swallows CancellationException)
    suspend fun refresh(id: String): User? = runCatching { repo.fetchRemote(id) }.getOrNull()

    // R15 GlobalScope with opt-in
    @OptIn(DelicateCoroutinesApi::class)
    fun fireAndForget(id: String) {
        GlobalScope.launch { repo.fetchRemote(id) }
    }

    // R16 blocking call inside a suspend function
    suspend fun slow() {
        Thread.sleep(1000)
    }

    // R17 nullable value in a string template, platform type as inferred public return type
    fun describe(u: User?): String = "user: $u"

    fun home() = System.getProperty("user.home")

    // R18 ignored return values (Kotlin and Java)
    fun ignoreResults(list: List<Int>, f: File) {
        list.map { it + 1 }
        f.delete()
    }

    // R19 `else` branch hides missing enum cases
    fun label(s: Status): String = when (s) {
        Status.ACTIVE -> "active"
        else -> "?"
    }

    // R20 partial functions: first() on a possibly empty list, index access, integer division
    fun average(xs: List<Int>): Int = (xs.first() + xs[1]) / (xs.size - 2)

    // R21 generic exceptions, TODO, process exit, console output
    fun fail(code: Int): Nothing {
        if (code == 1) throw Exception("boom")
        if (code == 2) throw RuntimeException()
        if (code == 3) TODO()
        println("exiting")
        System.exit(code)
        error("unreachable")
    }

    // R22 non-determinism and reflection
    fun roll(): Int = Random().nextInt(6) + Class.forName("java.lang.String").hashCode()

    // R23 mutable default argument, parameter reassigned through shadowing
    fun collect(into: MutableList<String> = mutableListOf(), name: String): List<String> {
        val name = name.trim()
        into.add(name)
        return into
    }

    // R24 return in finally
    fun cleanup(): Int {
        try {
            return 1
        } finally {
            return 2
        }
    }

    // R25 long, deeply nested, high cyclomatic and cognitive complexity
    fun process(users: List<User?>, mode: Int, dryRun: Boolean, limit: Int, verbose: Boolean, tag: String): Int {
        var processed = 0
        for (u in users) {
            if (u != null) {
                if (u.status == Status.ACTIVE || u.status == Status.BLOCKED && mode > 2 || verbose && dryRun) {
                    for (t in u.tags) {
                        if (t == tag) {
                            when (mode) {
                                0 -> {
                                    if (!dryRun) {
                                        processed++
                                    }
                                }
                                1 -> {
                                    if (verbose) {
                                        println("mode 1 $t")
                                    } else {
                                        processed += 2
                                    }
                                }
                                2 -> {
                                    try {
                                        processed += t.toInt()
                                    } catch (e: NumberFormatException) {
                                        processed -= 1
                                    }
                                }
                                else -> {
                                    if (processed > limit) {
                                        return processed
                                    }
                                }
                            }
                        } else if (t.isEmpty()) {
                            continue
                        } else {
                            if (t.length > 42) {
                                break
                            }
                        }
                    }
                } else {
                    if (u.name == null) {
                        counter++
                    } else if (u.name!!.startsWith("x")) {
                        counter += 2
                    } else {
                        counter += 3
                    }
                }
            } else {
                if (verbose) {
                    println("null user")
                }
                if (dryRun) {
                    continue
                }
                if (processed > limit) {
                    return -1
                }
            }
            while (processed < 0) {
                processed++
                if (processed == 7) {
                    break
                }
            }
            do {
                processed += if (mode > 3) 1 else 0
            } while (processed < limit && mode > 3)
        }
        lastUser = users.firstOrNull()
        return processed
    }
}
```

`risky/Probe.kt` (three follow-up probes):

```kotlin
package risky

// P01 explicit get() versus index operator, both are List.get
fun probe(xs: List<Int>): Int = xs.get(1) + xs[2]

// P02 suppressing the rule that forbids @Suppress
@Suppress("ForbiddenAnnotation", "ForbiddenSuppress", "LateinitUsage")
class Holder {
    lateinit var late: String
}

// P03 a finding hidden by a naming convention that rules allow by default
fun quiet(): Int = try { "x".toInt() } catch (ignored: NumberFormatException) { 0 }
```

`core/Pricing.kt` (30 lines of code written to be clean: immutable, sealed, exhaustive):

```kotlin
package core

@JvmInline
value class Cents(val value: Long)

sealed interface Discount {
    data class Percent(val percent: Int) : Discount
    data class Fixed(val amount: Cents) : Discount
    data object None : Discount
}

data class LineItem(val sku: String, val unitPrice: Cents, val quantity: Int)

sealed interface PriceResult {
    data class Ok(val total: Cents) : PriceResult
    data class Invalid(val reason: String) : PriceResult
}

private const val MAX_PERCENT = 100

fun total(items: List<LineItem>, discount: Discount): PriceResult {
    if (items.any { it.quantity <= 0 }) return PriceResult.Invalid("quantity must be positive")
    val gross = items.sumOf { it.unitPrice.value * it.quantity }
    val net = when (discount) {
        is Discount.Percent -> gross - gross * discount.percent / MAX_PERCENT
        is Discount.Fixed -> (gross - discount.amount.value).coerceAtLeast(0)
        Discount.None -> gross
    }
    return PriceResult.Ok(Cents(net))
}
```

Baseline: what the Kotlin 2.5.0 compiler itself says about the sample

- `kotlinc` 2.5.0 with default flags compiles the sample (2.35 s wall) with two warnings: `Risky.kt:45:40 unchecked cast of 'Any' to 'List<String>'` and `Risky.kt:94:14 unused return value of 'map'` (the return-value checker is on by default in 2.5). `-Wextra` adds nothing on this sample. `-Xreturn-value-checker=full` adds `68:18 unused return value of 'delete'` and `79:35 unused return value of 'fetchRemote'`; the ignored Java call `f.delete()` on line 95 is not reported. — [Kotlin unused return value checker](https://kotlinlang.org/docs/unused-return-value-checker.html)

Results by configuration (wall time is the second of two consecutive runs; earlier single runs were between 0.8 and 1.2 s for light and 2.7 and 2.8 s for full, so read the times as "about 1 s" and "about 3 s"):

| Run | Findings | Distinct rules | Findings in the clean file | Exit code | Wall time |
|---|---|---|---|---|---|
| default config, light | 23 | 13 | 0 | 2 | 1.30 s |
| default config, full | 36 | 23 | 0 | 2 | 3.49 s |
| strict, light | 100 | 25 | 19 | 2 | 1.50 s |
| strict, full | 137 | 44 | 19 | 2 | 3.29 s |
| strict, full, plus `detekt-rules-libraries` | 156 | 47 | 29 | 2 | 3.45 s |

Findings per rule (a dash means the rule did not fire in that run):

```
                                         default default  strict  strict
rule                                       light    full   light    full
CanBeNonNullable                               -       -       -       1
CognitiveComplexMethod                         -       -       1       1
ComplexCondition                               1       1       1       1
CyclomaticComplexMethod                        1       1       1       1
DataClassShouldBeImmutable                     -       -       1       1
DoubleMutabilityForCollection                  -       1       -       1
ElseCaseInsteadOfExhaustiveWhen                -       -       -       1
EmptyCatchBlock                                1       1       1       1
ExitOutsideMain                                -       -       -       1
ExplicitCollectionElementAccessMethod          -       1       -       1
ForbiddenAnnotation                            -       -       -       1
ForbiddenImport                                -       -       3       3
ForbiddenMethodCall                            -       -       -      11
ForbiddenOptIn                                 -       -       -       1
ForbiddenSuppress                              -       -       2       2
GlobalCoroutineUsage                           -       -       1       1
HasPlatformType                                -       1       -       1
IgnoredReturnValue                             -       -       -       6
LateinitUsage                                  -       -       1       1
LongMethod                                     1       1       1       1
LongParameterList                              -       1       -       1
LoopWithTooManyJumpStatements                  1       1       1       1
MagicNumber                                    8       8       8       8
MapGetWithNotNullAssertionOperator             -       1       -       1
NestedBlockDepth                               1       1       1       1
NoNameShadowing                                -       1       -       1
NotImplementedDeclaration                      -       -       1       1
NullableToStringCall                           -       -       -       1
OneTopLevelClassOrObjectPerFile                -       -       2       2
RedundantSuspendModifier                       -       1       -       1
ReturnCount                                    1       1       1       1
ReturnFromFinally                              -       1       -       1
SleepInsteadOfDelay                            -       1       -       1
SuspendFunSwallowedCancellation                -       -       -       1
SwallowedException                             2       2       4       4
ThrowingExceptionsWithoutMessageOrCause        1       1       1       1
TooGenericExceptionCaught                      2       2       2       2
TooGenericExceptionThrown                      2       2       2       2
TooManyFunctions                               1       1       1       1
UndocumentedPublicClass                        -       -      15      15
UndocumentedPublicFunction                     -       -      26      26
UndocumentedPublicProperty                     -       -      21      21
UnsafeCallOnNullableType                       -       4       -       4
UseIfInsteadOfWhen                             -       -       1       1
```

Strict, full mode: the output without the 62 `Undocumented*` and 8 `MagicNumber` lines (messages shortened where marked with …):

```
core/Pricing.kt:6:18 The file contains 4 top-level type declarations. … [OneTopLevelClassOrObjectPerFile]
risky/Probe.kt:4:33 Prefer usage of the indexed access operator [] for map element access or insert methods. [ExplicitCollectionElementAccessMethod]
risky/Probe.kt:4:36 The method `kotlin.collections.List.get` has been forbidden: partial function; use getOrNull(). [ForbiddenMethodCall]
risky/Probe.kt:7:1 Cannot @Suppress rules "ForbiddenAnnotation", "LateinitUsage" due to the current configuration. [ForbiddenSuppress]
risky/Probe.kt:14:47 The caught exception is swallowed. The original exception could be lost. [SwallowedException]
risky/Risky.kt:4:1 The import `kotlinx.coroutines.GlobalScope` has been forbidden: unstructured concurrency. [ForbiddenImport]
risky/Risky.kt:6:1 The import `java.io.File` has been forbidden: I/O belongs in the shell, not in the core. [ForbiddenImport]
risky/Risky.kt:7:1 The import `java.util.Random` has been forbidden: non-deterministic. [ForbiddenImport]
risky/Risky.kt:12:12 The file contains 5 top-level type declarations. … [OneTopLevelClassOrObjectPerFile]
risky/Risky.kt:12:17 The data class User contains a mutable property. The offending property is called name [DataClassShouldBeImmutable]
risky/Risky.kt:27:1 Variable cache is declared as `var` with a mutable type kotlin.collections.MutableMap. … [DoubleMutabilityForCollection]
risky/Risky.kt:34:7 Class 'UserService' with '20' functions detected. The maximum allowed functions per class is set to '10' [TooManyFunctions]
risky/Risky.kt:35:5 Usages of lateinit should be avoided. [LateinitUsage]
risky/Risky.kt:42:20 The nullable parameter 'u' can be made non-nullable. [CanBeNonNullable]
risky/Risky.kt:42:37 Calling !! on a nullable type will throw a NullPointerException at runtime … [UnsafeCallOnNullableType]   (twice)
risky/Risky.kt:50:5 Cannot @Suppress rule "UNCHECKED_CAST" due to the current configuration. [ForbiddenSuppress]
risky/Risky.kt:50:5 The annotation `kotlin.Suppress` has been forbidden: findings must be fixed, not suppressed. [ForbiddenAnnotation]
risky/Risky.kt:54:34 Calling !! on a nullable type … [UnsafeCallOnNullableType]
risky/Risky.kt:54:34 map.get() with not-null assertion operator (!!) [MapGetWithNotNullAssertionOperator]
risky/Risky.kt:60:18 The caught exception is swallowed. … [SwallowedException]
risky/Risky.kt:60:18 The caught exception is too generic. … [TooGenericExceptionCaught]
risky/Risky.kt:68:18 The call delete is returning a value that is ignored. [IgnoredReturnValue]
risky/Risky.kt:69:18 The caught exception is swallowed. … [SwallowedException]
risky/Risky.kt:69:18 The caught exception is too generic. … [TooGenericExceptionCaught]
risky/Risky.kt:69:32 Empty catch block detected. … [EmptyCatchBlock]
risky/Risky.kt:74:46 The `runCatching` has suspend call inside. You should either use specific `try-catch` … or rethrow the `CancellationException` if already caught. [SuspendFunSwallowedCancellation]
risky/Risky.kt:74:46 The method `kotlin.runCatching` has been forbidden: catches Throwable including CancellationException; return a sealed result type instead. [ForbiddenMethodCall]
risky/Risky.kt:77:5 The opt-in `DelicateCoroutinesApi` has been forbidden: delicate API. [ForbiddenOptIn]
risky/Risky.kt:79:9 This use of GlobalScope should be replaced by `CoroutineScope` or `coroutineScope`. [GlobalCoroutineUsage]
risky/Risky.kt:79:21 The call launch is returning a value that is ignored. [IgnoredReturnValue]
risky/Risky.kt:79:35 The call fetchRemote is returning a value that is ignored. [IgnoredReturnValue]
risky/Risky.kt:83:5 Function has redundant `suspend` modifier. [RedundantSuspendModifier]
risky/Risky.kt:84:16 The method `java.lang.Thread.sleep` has been forbidden: blocking call. [ForbiddenMethodCall]
risky/Risky.kt:84:16 This use of Thread.sleep() inside a suspend function should be replaced by delay(). [SleepInsteadOfDelay]
risky/Risky.kt:88:45 This call '$u' may return the string "null". [NullableToStringCall]
risky/Risky.kt:90:5 FUNCTION has implicit platform type. Type must be declared explicitly. [HasPlatformType]
risky/Risky.kt:94:14 The call map is returning a value that is ignored. [IgnoredReturnValue]
risky/Risky.kt:95:11 The call delete is returning a value that is ignored. [IgnoredReturnValue]
risky/Risky.kt:99:36 Prefer using 'if' for binary conditions instead of 'when'. [UseIfInsteadOfWhen]
risky/Risky.kt:99:36 When expression with enum class subject should not contain an `else` case. [ElseCaseInsteadOfExhaustiveWhen]
risky/Risky.kt:105:43 The method `kotlin.collections.first(kotlin.collections.List)` has been forbidden: partial function; use firstOrNull(). [ForbiddenMethodCall]
risky/Risky.kt:109:24 Exception is a too generic Exception. … [TooGenericExceptionThrown]
risky/Risky.kt:110:24 RuntimeException is a too generic Exception. … [TooGenericExceptionThrown]
risky/Risky.kt:110:30 A call to the default constructor of an exception was detected. … [ThrowingExceptionsWithoutMessageOrCause]
risky/Risky.kt:111:24 The method `kotlin.TODO` has been forbidden: unfinished code must not be merged. [ForbiddenMethodCall]
risky/Risky.kt:111:24 The NotImplementedDeclaration should only be used when a method stub is necessary. … [NotImplementedDeclaration]
risky/Risky.kt:112:9 The method `kotlin.io.println` has been forbidden: no console output in library code. [ForbiddenMethodCall]
risky/Risky.kt:113:16 Do not directly exit the process outside the `main` function. Throw an exception instead. [ExitOutsideMain]
risky/Risky.kt:113:16 The method `java.lang.System.exit` has been forbidden: only main may end the process. [ForbiddenMethodCall]
risky/Risky.kt:118:23 The method `java.util.Random.<init>` has been forbidden: unseeded randomness; inject a source of randomness. [ForbiddenMethodCall]
risky/Risky.kt:118:51 The method `java.lang.Class.forName` has been forbidden: reflection is outside the subset. [ForbiddenMethodCall]
risky/Risky.kt:122:13 Name shadowed: name [NoNameShadowing]
risky/Risky.kt:123:14 The call add is returning a value that is ignored. [IgnoredReturnValue]
risky/Risky.kt:132:13 Do not return within a finally statement. This can discard exceptions. [ReturnFromFinally]
risky/Risky.kt:137:9 Function process has 3 return statements which exceeds the limit of 2. [ReturnCount]
risky/Risky.kt:137:9 Function process is nested too deeply. [NestedBlockDepth]
risky/Risky.kt:137:9 The function process appears to be too complex based on Cognitive Complexity (complexity: 91). Defined maximum allowed complexity for methods is set to '10' [CognitiveComplexMethod]
risky/Risky.kt:137:9 The function process appears to be too complex based on Cyclomatic Complexity (complexity: 34). The maximum allowed complexity for methods is set to '10' [CyclomaticComplexMethod]
risky/Risky.kt:137:9 The function process is too long (74). The maximum length is 30. [LongMethod]
risky/Risky.kt:137:16 The function process(users: List<User?>, mode: Int, …) has too many parameters. The current maximum allowed parameters are 4. [LongParameterList]
risky/Risky.kt:141:21 This condition is too complex (5). The defined maximum number of allowed conditions is set to '2' [ComplexCondition]
risky/Risky.kt:142:21 The loop contains more than one break or continue statement. … [LoopWithTooManyJumpStatements]
risky/Risky.kt:152:41 The method `kotlin.io.println` has been forbidden: no console output in library code. [ForbiddenMethodCall]
risky/Risky.kt:160:46 The caught exception is swallowed. … [SwallowedException]
risky/Risky.kt:181:32 Calling !! on a nullable type … [UnsafeCallOnNullableType]
risky/Risky.kt:189:21 The method `kotlin.io.println` has been forbidden: no console output in library code. [ForbiddenMethodCall]

Analysis failed with 137 issues.
```

What was flagged, per planted pattern ("L" = already in light mode, "F" = only in full mode, "default" = already with the default config):

| Pattern | Caught by | Mode | Missed |
|---|---|---|---|
| R01 data class with `var`, mutable list | `DataClassShouldBeImmutable` (the `var`) | L, strict | `val tags: MutableList<String>` |
| R02 top-level `var` | nothing | | missed entirely |
| R03 `val` of `MutableList` | nothing | | missed entirely |
| R04 `var` of `MutableMap` | `DoubleMutabilityForCollection` | F, default | |
| R05 `object` with `var` | nothing | | missed entirely |
| R06 `lateinit` | `LateinitUsage` | L, strict | |
| R07 public `var` property | nothing | | missed entirely |
| R08 `!!` | `UnsafeCallOnNullableType` ×2, `CanBeNonNullable` | F, default / strict | |
| R09 `as` casts | nothing from detekt (the compiler warns about the unchecked generic cast only) | | `x as User` unreported by both |
| R10 `@Suppress("UNCHECKED_CAST")` | `ForbiddenSuppress` (L), `ForbiddenAnnotation` (F) | strict | the cast itself |
| R11 `map[key]!!` | `MapGetWithNotNullAssertionOperator`, `UnsafeCallOnNullableType` | F, default | |
| R12 generic catch returning null | `SwallowedException`, `TooGenericExceptionCaught` | L, default | |
| R13 empty catch of `Throwable` | `EmptyCatchBlock`, `SwallowedException`, `TooGenericExceptionCaught` | L, default | |
| R14 `runCatching` around a suspend call | `ForbiddenMethodCall`, `SuspendFunSwallowedCancellation` | F, strict | |
| R15 `GlobalScope` with opt-in | `ForbiddenImport`, `GlobalCoroutineUsage` (L); `ForbiddenOptIn` (F) | strict | |
| R16 `Thread.sleep` in `suspend` | `SleepInsteadOfDelay`, `RedundantSuspendModifier` (default); `ForbiddenMethodCall` (strict) | F | |
| R17 nullable in template, platform type | `NullableToStringCall` (strict), `HasPlatformType` (default) | F | |
| R18 ignored results | `IgnoredReturnValue` ×2 with `restrictToConfig: false` | F, strict | default config reports neither; the compiler reports the Kotlin one |
| R19 `else` over an enum | `ElseCaseInsteadOfExhaustiveWhen` | F, strict | |
| R20 `first()`, index, division | `ForbiddenMethodCall` for `first()` | F, strict | `xs[1]`, division by a possibly zero value |
| R21 generic throw, `TODO`, exit, println | `TooGenericExceptionThrown` ×2, `ThrowingExceptionsWithoutMessageOrCause` (L, default); `NotImplementedDeclaration` (L, strict); `ForbiddenMethodCall` ×3, `ExitOutsideMain` (F, strict) | | `error(...)` (not configured) |
| R22 `Random()`, `Class.forName` | `ForbiddenImport` (L); `ForbiddenMethodCall` ×2 (F) | strict | |
| R23 mutable default argument, shadowing | `NoNameShadowing` | F, default | the mutable default argument |
| R24 `return` in `finally` | `ReturnFromFinally` | F, default | |
| R25 long nested function | `CyclomaticComplexMethod` (34), `LongMethod` (74 lines), `NestedBlockDepth`, `ReturnCount`, `ComplexCondition`, `LoopWithTooManyJumpStatements` (L, default); `LongParameterList` (F, default); `CognitiveComplexMethod` (91) (L, strict) | | |

- Summary of the table: 20 of 25 patterns are reported at least partly in strict full mode; R02, R03, R05, R07 and R09 are not reported at all, and R01, R20 and R23 only partly. In strict light mode the type-dependent patterns R04, R08, R11, R14, R16, R17, R18, R19, R20, R23 and R24 are not reported.
- The index operator escapes `ForbiddenMethodCall`: for `xs.get(1) + xs[2]` (P01) only the explicit `get` is reported, and a second rule (`ExplicitCollectionElementAccessMethod`) then tells the author to write `xs[1]` instead, which is the unreported form. The rule's source does not visit array-access expressions. — [ForbiddenMethodCall.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-rules-style/src/main/kotlin/dev/detekt/rules/style/ForbiddenMethodCall.kt)

Noise and false positives

- The clean file gets 0 findings with the default config and 19 with the strict one, none about correctness: `UndocumentedPublicClass` 9, `UndocumentedPublicProperty` 8, `UndocumentedPublicFunction` 1, `OneTopLevelClassOrObjectPerFile` 1 (it objects to a sealed interface with nested data classes next to a value class). The libraries rule set adds 10 more (`LibraryEntitiesShouldNotBePublic` 5, `ForbiddenPublicDataClass` 5).
- Of the 137 strict findings, 62 are `Undocumented*`, 8 are `MagicNumber` and 2 are `OneTopLevelClassOrObjectPerFile`; 65 concern the planted patterns.
- Contradictory advice under `--all-rules`: on the same `when` (R19), `ElseCaseInsteadOfExhaustiveWhen` says to remove the `else` and `UseIfInsteadOfWhen` says to turn the `when` into an `if`.
- `IgnoredReturnValue` with `restrictToConfig: false` also flags `into.add(name)` and `GlobalScope.launch { … }`, where ignoring the result is normal.
- Duplicates: the same construct is reported by a generic and a specific rule (`Thread.sleep`: `ForbiddenMethodCall` + `SleepInsteadOfDelay`; `System.exit`: `ForbiddenMethodCall` + `ExitOutsideMain`; `TODO()`: `ForbiddenMethodCall` + `NotImplementedDeclaration`).
- Position quirk: `LateinitUsage` is reported at `35:5`, the comment line above the property on line 36.

Suppression: how the checks can be skipped from inside the source file

- With `ForbiddenSuppress` listing the rule names, `@Suppress("ForbiddenAnnotation", "ForbiddenSuppress", "LateinitUsage")` (P02) hides the `LateinitUsage` and `ForbiddenAnnotation` findings but produces `Probe.kt:7:1 Cannot @Suppress rules "ForbiddenAnnotation", "LateinitUsage" due to the current configuration. [ForbiddenSuppress]`, so the run still fails.
- `ForbiddenSuppress` compares the literal argument text against its list, while detekt's suppression logic also accepts prefixed and blanket forms. Test with `LateinitUsage` active, `ForbiddenAnnotation` on `kotlin.Suppress`/`java.lang.SuppressWarnings`, and `ForbiddenSuppress.rules: ['LateinitUsage', 'ForbiddenAnnotation']`:

  | Annotation on a class with a `lateinit var` | Findings |
  |---|---|
  | none | `LateinitUsage` |
  | `@Suppress("all")` | **none** |
  | `@file:Suppress("detekt.all")` | **none** |
  | `@Suppress("potential-bugs")` | `ForbiddenAnnotation` only |
  | `@Suppress("detekt:LateinitUsage")` | `ForbiddenAnnotation` only |
  | `@Suppress("potential-bugs:LateinitUsage")` | `ForbiddenAnnotation` only |
  | `@SuppressWarnings("LateinitUsage")` | `ForbiddenAnnotation`, `ForbiddenSuppress` |

- I then listed every lower-case spelling that would hide `ForbiddenAnnotation` (`all`, `detekt.all`, `detekt:all`, `style`, `detekt.style`, `detekt:style`, `ForbiddenAnnotation` and its four prefixed forms) in `ForbiddenSuppress.rules`. Each of those spellings is then reported. But `@Suppress("ALL")` and `@Suppress("Detekt.All")` still produce no finding at all:

  ```kotlin
  @Suppress("ALL") class D1 { lateinit var late: String }          // no finding of any rule
  @Suppress("Detekt.All") class D2 { lateinit var late: String }   // no finding of any rule
  @Suppress("STYLE", "lateinitusage") class D3 { lateinit var late: String }  // ForbiddenAnnotation + LateinitUsage (ids are case-sensitive)
  ```
  The reason is in the source: the accepted ids are `mutableSetOf(id, "ALL", "all", "All")` after stripping a `detekt[.:]` prefix matched with `IGNORE_CASE`, whereas `ForbiddenSuppress` tests `rules.contains(text)` on the unstripped literal. Closing the hole by enumeration would need the three spellings of "all" times every upper/lower-case variant of the `detekt.`/`detekt:` prefix (hundreds of entries). The same file shows that a rule whose name is exactly `ForbiddenSuppress` is the only one exempt from suppression (`if (isForbiddenSuppressById(id)) return false`). — [Suppressions.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-core/src/main/kotlin/dev/detekt/core/suppressors/Suppressions.kt), [ForbiddenSuppress.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-rules-style/src/main/kotlin/dev/detekt/rules/style/ForbiddenSuppress.kt)
- The documented suppression forms are `all`, `detekt:all`, `detekt.all`, a rule-set id, a rule id, and prefixed combinations; "Some rules like `TooManyFunctions` can only be suppressed by using a file level annotation". — [detekt: suppressing rules](https://detekt.dev/docs/introduction/suppressing-rules)
- Other skip routes: a baseline file (`--create-baseline` wrote 97 entries for the strict light run; the rerun with `--baseline` exits 0), the naming allow-lists of the exception rules (P03 `catch (ignored: …)` passes with the default config and is reported only because I set the regex to `'$^'`), and edits to the YAML itself.

Throughput on a larger input (200 copies of `Risky.kt`, 42,200 lines, strict config)

| Run | Wall time | Findings |
|---|---|---|
| light | 3.66 s | 15,200 |
| light, `--parallel` | 1.82 s | |
| full | 15.8 s | 22,200 |
| full, `--parallel` | 9.8 s | |
| `kotlinc` 2.5.0 compiling the same files | 8.9 s | |

### Inferences

- Type-aware mode is what makes detekt worth using for correctness: 19 of the 44 rules that fired in the strict run fire only in full mode, and they are the ones about nullability, casts, ignored results, coroutines and forbidden calls.
- `--all-rules` is not a usable strict profile. It adds documentation and layout rules that flag clean code and pairs of rules that contradict each other. A strict profile should be an explicit allow-list of rules, starting from the default config and adding the `Forbidden*`, `LateinitUsage`, `GlobalCoroutineUsage`, `ElseCaseInsteadOfExhaustiveWhen`, `NullableToStringCall`, `SuspendFunSwallowedCancellation` and the tightened size limits.
- Full-mode analysis costs about as much as compiling (15.8 s versus 8.9 s for 42k lines; about 3 s versus 2.4 s for the small sample), because it runs the same front end through the Analysis API. That is acceptable for a check that runs after each agent edit of a module, less so for per-keystroke feedback.
- detekt alone cannot guarantee that the subset is respected, because the escape hatch (`@Suppress("ALL")`) cannot be closed from detekt's configuration. Something outside detekt's suppression mechanism has to forbid `@Suppress` in the strict part of the code base: a text search in CI, a structural test, or a compiler-side check (section 8).
- The five fully missed patterns are all about mutable state and casts, which are central to any "verification-friendly" subset. They need custom rules (section 5 shows that this is cheap).

### Gaps

- One synthetic sample; no measurement on a real code base, and no measurement of how often each rule fires on real AI-written code.
- I did not tune a low-noise strict profile and re-measure; the noise numbers are for `--all-rules`.
- Division by zero, out-of-range index and similar value-dependent defects are outside what detekt (or any pattern-based linter) checks; they belong to the verifier.

## 5. How are custom detekt rules written, tested and loaded, and how much code do two subset rules take?

### Takeaway

A type-aware custom rule is a syntax-tree visitor that calls the Kotlin Analysis API inside `analyze(element) { … }`. The two requested subset rules plus their provider took about 80 lines of code, compiled in under 3 seconds, loaded with `--plugins`, and ran in 2.3 seconds. The rule API is the unstable part: it changed completely between 1.x and 2.0, the official template is still on 1.x, and the Analysis API moved declarations in 2.5. Under Kotlin Toolchain 0.15.0 the rule module builds, but detekt's test harness fails under `./kotlin test` because of a standard-library version clash in the test runner.

### Cited Findings

The rule API in 2.0

- **[primary]** A rule extends `Rule(config, description)`, overrides visitor methods of the Kotlin syntax tree (`visitNamedFunction`, `visitProperty`, …) and calls `report(Finding(Entity.from(element), message))`. Options are declared with `by config(default)`. A rule that needs resolved types additionally implements the marker interface `RequiresAnalysisApi`. Rules are grouped by a `RuleSetProvider` whose `instance()` returns `RuleSet(id, listOf(::MyRule))` (constructor references, not instances). — [Rule.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-api/src/main/kotlin/dev/detekt/api/Rule.kt), [RuleSet.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-api/src/main/kotlin/dev/detekt/api/RuleSet.kt), [RuleSetProvider.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-api/src/main/kotlin/dev/detekt/api/RuleSetProvider.kt), [RequiresAnalysisApi.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-api/src/main/kotlin/dev/detekt/api/RequiresAnalysisApi.kt)
- **[primary]** Packaging and loading: "detekt uses the ServiceLoader pattern to collect all instances of the RuleSetProvider interface"; the jar needs "a resources/META-INF/services/dev.detekt.api.RuleSetProvider file containing the fully qualified name of your RuleSetProvider"; "It's important that the dependency of dev.detekt:detekt-api is configured as compileOnly"; "All rules are disabled by default and have to be explicitly enabled in the detekt yaml configuration file"; "Pass your jar with the --plugins flag when calling the CLI fatjar" (Gradle: the `detektPlugins` configuration). Testing: "To test your rules, add the detekt-test dependency to your project", with `lint` for syntax-only rules, `lintWithContext` plus `@KotlinCoreEnvironmentTest` for rules that implement `RequiresAnalysisApi`, and `TestConfig` for options. — [detekt extensions docs](https://detekt.dev/docs/introduction/extensions)
- **[first-hand]** The published POM of `dev.detekt:detekt-api:2.0.0-alpha.8` has compile dependencies on `kotlin-stdlib:2.5.0`, `kotlin-analysis-api-surface:2.5.0` and `kotlin-analysis-api-intellij-api-surface-components:2.5.0`; `detekt-test` adds `detekt-test-utils`, `kotlin-reflect` and (runtime) `kotlin-analysis-api-implementation`. — [dev.detekt on Maven Central](https://repo1.maven.org/maven2/dev/detekt/)

Two subset rules, written and run **[first-hand]**

`StrictRules.kt` (130 lines with 34 imports; about 80 lines of code for the provider and both rules):

```kotlin
package strictrules

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.RequiresAnalysisApi
import dev.detekt.api.Rule
import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider
import dev.detekt.api.config
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.components.resolveToCall
import org.jetbrains.kotlin.analysis.api.expressions.returnType
import org.jetbrains.kotlin.analysis.api.resolution.KaCallableMemberCall
import org.jetbrains.kotlin.analysis.api.resolution.successfulCallOrNull
import org.jetbrains.kotlin.analysis.api.resolution.symbol
import org.jetbrains.kotlin.analysis.api.session.analyze
import org.jetbrains.kotlin.analysis.api.symbols.symbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.api.types.KaType
import org.jetbrains.kotlin.analysis.api.types.isSubtypeOf
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.psi.KtArrayAccessExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtOperationReferenceExpression
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtTreeVisitorVoid

class StrictRulesProvider : RuleSetProvider {
    override val ruleSetId = RuleSetId("strict")
    override fun instance(): RuleSet = RuleSet(ruleSetId, listOf(::ImmutableCoreState, ::VerifiedCallsAllowList))
}

private fun classId(fqName: String): ClassId = ClassId.topLevel(FqName(fqName))

/** Classes in the configured packages may only declare `val` properties of immutable types. */
class ImmutableCoreState(config: Config) :
    Rule(config, "Core packages may only declare `val` properties of immutable types."),
    RequiresAnalysisApi {

    private val packages: List<String> by config(listOf("core"))
    private val mutableTypes: List<String> by config(
        listOf(
            "kotlin.collections.MutableIterable", "kotlin.collections.MutableMap", "kotlin.Array",
            "kotlin.IntArray", "kotlin.LongArray", "kotlin.ByteArray", "java.lang.StringBuilder",
        )
    )

    override fun visitKtFile(file: KtFile) {
        val pkg = file.packageFqName.asString()
        if (packages.any { pkg == it || pkg.startsWith("$it.") }) super.visitKtFile(file)
    }

    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        if (!property.isLocal) check(property, property.isVar)
    }

    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        if (parameter.hasValOrVar()) check(parameter, parameter.isMutable)
    }

    private fun check(declaration: KtCallableDeclaration, isVar: Boolean) {
        if (isVar) {
            report(Finding(Entity.from(declaration), "Property `${declaration.name}` is a `var`; the core only allows `val`."))
            return
        }
        val offending = analyze(declaration) { findMutable(declaration.returnType) } ?: return
        report(Finding(Entity.from(declaration), "Property `${declaration.name}` exposes the mutable type `$offending`."))
    }

    /** The first forbidden type that [type] or one of its type arguments is a subtype of. */
    context(_: KaSession)
    private fun findMutable(type: KaType): String? {
        mutableTypes.firstOrNull { type.isSubtypeOf(classId(it)) }?.let { return it }
        return (type as? KaClassType)?.typeArguments?.firstNotNullOfOrNull { arg -> arg.type?.let { findMutable(it) } }
    }
}

/** A function annotated `@Verified` may only call allow-listed functions and functions that are `@Verified` or `@Trusted`. */
class VerifiedCallsAllowList(config: Config) :
    Rule(config, "@Verified functions may only call allow-listed, @Verified or @Trusted functions."),
    RequiresAnalysisApi {

    private val verifiedAnnotation: String by config("spec.Verified")
    private val trustedAnnotation: String by config("spec.Trusted")
    private val allowedCalls: List<String> by config(listOf("kotlin.Int.", "kotlin.Long.", "kotlin.Boolean.", "kotlin.math."))

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        val annotations = listOf(classId(verifiedAnnotation), classId(trustedAnnotation))
        val isVerified = analyze(function) { function.symbol.annotations.contains(annotations[0]) }
        if (!isVerified) return
        function.bodyExpression?.accept(object : KtTreeVisitorVoid() {
            override fun visitCallExpression(expression: KtCallExpression) {
                super.visitCallExpression(expression)
                checkCall(expression)
            }

            override fun visitArrayAccessExpression(expression: KtArrayAccessExpression) {
                super.visitArrayAccessExpression(expression)
                checkCall(expression)
            }

            override fun visitElement(element: com.intellij.psi.PsiElement) {
                super.visitElement(element)
                if (element is KtOperationReferenceExpression) checkCall(element)
            }

            private fun checkCall(element: KtElement) {
                val callee = analyze(element) {
                    val symbol = element.resolveToCall()?.successfulCallOrNull<KaCallableMemberCall<*, *>>()?.symbol
                        ?: return@analyze null
                    val name = symbol.callableId?.asSingleFqName()?.asString() ?: return@analyze null // local
                    val ok = allowedCalls.any { name.startsWith(it) } || annotations.any { symbol.annotations.contains(it) }
                    if (ok) null else name
                } ?: return
                report(Finding(Entity.from(element), "`${function.name}` is @Verified but calls `$callee`, which is neither allow-listed nor @Verified/@Trusted."))
            }
        })
    }
}
```

Service file `META-INF/services/dev.detekt.api.RuleSetProvider` containing `strictrules.StrictRulesProvider`, and the config that switches the rules on:

```yaml
strict:
  active: true
  ImmutableCoreState:
    active: true
    packages: ['core']
  VerifiedCallsAllowList:
    active: true
    verifiedAnnotation: 'spec.Verified'
    trustedAnnotation: 'spec.Trusted'
    allowedCalls: ['kotlin.Int.', 'kotlin.Long.', 'kotlin.Boolean.', 'kotlin.math.']
```

Demo input (`spec/Spec.kt` declares `annotation class Verified` and `annotation class Trusted`, both targeting functions; `core/Account.kt` below, with line numbers):

```kotlin
 1  package core
 2
 3  import spec.Trusted
 4  import spec.Verified
 5
 6  class Account(val id: String, var balance: Long, val history: MutableList<Long>, val tags: List<String>) {
 7      val limits: Map<String, IntArray> = emptyMap()
 8      val names: List<String> = ArrayList()
 9      lateinit var owner: String
10  }
11
12  @Trusted
13  fun clampJava(x: Long): Long = java.lang.Math.max(0L, x)
14
15  fun helper(x: Long): Long = x
16
17  @Verified
18  fun addClamped(a: Long, b: Long): Long {
19      val sum = a + b
20      println("sum=$sum")
21      val now = System.nanoTime()
22      return clampJava(sum) + helper(now) + listOf(1L)[0]
23  }
24
25  @Verified
26  fun twice(a: Long): Long = addClamped(a, a)
```

Build and run:

```
$ kotlinc -cp detekt-cli-2.0.0-alpha.8-all.jar -d classes StrictRules.kt        # 2.8 s
$ jar cf strict-rules.jar -C classes . ; (service file added)                    # 16,816 bytes
$ $DETEKT --input demo --disable-default-rulesets --plugins strict-rules.jar --config custom.yml \
          --analysis-mode full --classpath kotlin-stdlib-2.5.0.jar --jvm-target 17 --jdk-home <JDK>
e: core/Account.kt:6:31 Property `balance` is a `var`; the core only allows `val`. [ImmutableCoreState]
e: core/Account.kt:6:50 Property `history` exposes the mutable type `kotlin.collections.MutableIterable`. [ImmutableCoreState]
e: core/Account.kt:7:5 Property `limits` exposes the mutable type `kotlin.IntArray`. [ImmutableCoreState]
e: core/Account.kt:9:5 Property `owner` is a `var`; the core only allows `val`. [ImmutableCoreState]
e: core/Account.kt:20:5 `addClamped` is @Verified but calls `kotlin.io.println`, which is neither allow-listed nor @Verified/@Trusted. [VerifiedCallsAllowList]
e: core/Account.kt:21:22 `addClamped` is @Verified but calls `java.lang.System.nanoTime`, which is neither allow-listed nor @Verified/@Trusted. [VerifiedCallsAllowList]
e: core/Account.kt:22:29 `addClamped` is @Verified but calls `core.helper`, which is neither allow-listed nor @Verified/@Trusted. [VerifiedCallsAllowList]
e: core/Account.kt:22:43 `addClamped` is @Verified but calls `kotlin.collections.listOf`, which is neither allow-listed nor @Verified/@Trusted. [VerifiedCallsAllowList]
e: core/Account.kt:22:43 `addClamped` is @Verified but calls `kotlin.collections.List.get`, which is neither allow-listed nor @Verified/@Trusted. [VerifiedCallsAllowList]
Analysis failed with 9 issues.          (exit 2, 2.3 s)
```

- Correctly reported: the `var`, the `lateinit var`, the mutable list, the `IntArray` nested inside a `Map` type argument, the calls to `println`, a Java method, an unannotated helper, a library function and the index operator (which the built-in `ForbiddenMethodCall` misses). Correctly not reported: `a + b` (`kotlin.Long.plus` is allow-listed), the call to the `@Trusted` function, the call from `twice` to the `@Verified` function, and `tags: List<String>`. — [detekt v2.0.0-alpha.8](https://github.com/detekt/detekt/releases/tag/v2.0.0-alpha.8)
- Known hole in my rule: `val names: List<String> = ArrayList()` passes, because the rule looks at the declared type only. It also does not look at property getters, delegated properties or calls made through function-typed values.
- The same command without the full-mode flags exits 0 with no findings and no warning; with `--debug` it prints "The rule 'ImmutableCoreState' requires type resolution but it was run without it." — [detekt migration guide](https://detekt.dev/docs/next/introduction/migration)

Test harness **[first-hand]**

```kotlin
@KotlinCoreEnvironmentTest
class StrictRulesTest(private val env: KotlinEnvironmentContainer) {

    @Test
    fun `var and mutable collection are reported in core`() {
        val code = """
            package core
            class Account(val id: String, var balance: Long, val history: MutableList<Long>)
        """.trimIndent()
        val findings = ImmutableCoreState(Config.empty).lintWithContext(env, code)
        assertEquals(listOf(2 to 31, 2 to 50), findings.map { it.entity.location.source.line to it.entity.location.source.column })
    }

    @Test
    fun `other packages are ignored unless configured`() {
        val code = """
            package shell
            class Mutable(var x: Int)
        """.trimIndent()
        assertEquals(0, ImmutableCoreState(Config.empty).lintWithContext(env, code).size)
        assertEquals(1, ImmutableCoreState(TestConfig("packages" to listOf("shell"))).lintWithContext(env, code).size)
    }

    @Test
    fun `verified function may not call println`() {
        val code = """
            package core
            import spec.Verified
            @Verified fun f(a: Long): Long { println(a); return a + 1 }
        """.trimIndent()
        val spec = """
            package spec
            annotation class Verified
            annotation class Trusted
        """.trimIndent()
        assertEquals(1, VerifiedCallsAllowList(Config.empty).lintWithContext(env, code, spec).size)
    }
}
```
(imports: `dev.detekt.api.Config`, `dev.detekt.test.TestConfig`, `dev.detekt.test.lintWithContext`, `dev.detekt.test.junit.KotlinCoreEnvironmentTest`, `dev.detekt.test.utils.KotlinEnvironmentContainer`, `kotlin.test.*`)

- Building the rule set as a Kotlin Toolchain module works. `module.yaml`:

  ```yaml
  product: jvm/lib
  dependencies:
    - dev.detekt:detekt-api:2.0.0-alpha.8: compile-only
  test-dependencies:
    - dev.detekt:detekt-test:2.0.0-alpha.8
    - dev.detekt:detekt-test-junit:2.0.0-alpha.8
  settings:
    kotlin:
      version: 2.5.0
    jvm:
      release: 17
  ```
  `./kotlin build`: "Compilation successful … Build successful" (15.3 s on the first run, including dependency download). — [Kotlin Toolchain docs](https://kotlin-toolchain.org/latest/)
- `./kotlin test` fails for every test that touches the Analysis API: `java.lang.NoSuchMethodError: 'java.lang.Object[] kotlin.jvm.internal.CallableReference.getBoundContextArguments()'`. Cause, read from the test classpath: Toolchain 0.15.0's JUnit runner puts its own `build/temp/amper-junit-listeners/kotlin-stdlib-2.4.21.jar` ahead of the module's `kotlin-stdlib-2.5.0.jar`. Running the identical classpath without the listener jars through the JUnit console launcher passes all three tests (1.4 s). I found no module-level setting that changes the order. — [Kotlin Toolchain docs](https://kotlin-toolchain.org/latest/)

API stability

- **[first-hand]** The official template (1.x API) versus what compiles against 2.0.0-alpha.8: the template rule declares `override val issue = Issue(javaClass.simpleName, Severity.CodeSmell, "Custom Rule", Debt.FIVE_MINS)` and reports `CodeSmell(issue, Entity.atName(klass), "…")`, and its provider implements `instance(config: Config)` returning rule instances. None of `Issue`, `Severity`, `Debt`, `CodeSmell` or that provider signature exists in my 2.0 code above; packages moved from `io.gitlab.arturbosch.detekt.api` to `dev.detekt.api`; type information moved from `BindingContext` to `analyze { }`. A 1.x rule jar needs a rewrite, not a recompile. — [detekt-custom-rule-template MyRule.kt](https://github.com/detekt/detekt-custom-rule-template/blob/main/src/main/kotlin/org/example/detekt/MyRule.kt), [detekt 2.0.0 changelog](https://detekt.dev/changelog-2.0.0/)
- **[first-hand]** Writing the rules against Analysis API 2.5.0 produced `unresolved reference` errors for `returnType`, `.symbol` and `isSubtypeOf` until I imported them from their new packages (`…analysis.api.expressions`, `…analysis.api.symbols`, `…analysis.api.types`); the CLI jar contains two copies of `isSubtypeOf` (an old one under `components`, a new one under `types`). This matches the changelog note that custom rules "may need updates for Analysis API 2.5.0". — [detekt 2.0.0 changelog](https://detekt.dev/changelog-2.0.0/)
- **[primary]** The extensions page states no stability guarantee for the rule API. — [detekt extensions docs](https://detekt.dev/docs/introduction/extensions)

### Inferences

- The cost of a subset rule in detekt is small and mostly independent of the compiler: about 35 lines per type-aware rule, a 3-second compile, no build-tool integration. That makes detekt a good place to prototype subset rules before deciding which ones deserve to live in the compiler plugin.
- What a detekt rule can know is "what does this name resolve to, what is its type, what annotations does it carry". That is enough for allow-lists, bans and declared-type checks. It is not enough for anything that depends on values or on all paths (the hole with `ArrayList()` behind a `List` type is typical).
- The `@Verified` call-discipline rule shows that the "verified core plus trusted boundary" architecture can be policed by a linter: a `@Trusted` annotation marks functions whose contract is assumed (for example Java interop), and the rule guarantees that verified code only reaches unverified code through such marked points. The proof itself still needs the verifier.
- Expect to touch custom rules at each detekt alpha and each Kotlin minor release until detekt 2.0.0 is final. The churn is import-level so far, far smaller than the 1.x to 2.0 rewrite.
- With Kotlin Toolchain 0.15.0, rule tests have to run outside `./kotlin test` (or wait for a Toolchain whose test runner uses the 2.5 standard library).

### Gaps

- I did not find a statement from the detekt maintainers on when the rule API will be declared stable.
- I did not test reading annotations from a dependency that is only present as a compiled jar (cross-module `@Verified`/`@Trusted`), nor auto-correcting custom rules.
- The Toolchain test-runner clash was diagnosed from the classpath; I did not search for or file an issue.

## 6. How is detekt run: CLI, compiler plugin, Kotlin Toolchain, IDE, CI and SARIF, auto-correct, and as feedback for AI coding agents?

### Takeaway

The CLI is a self-contained jar that needs only a JDK 17+, so it works without Gradle; under Kotlin Toolchain 0.15.0 there is no official integration, but a 35-line local Toolchain plugin made detekt a `./kotlin check` that fails with exit code 1 and is skipped when nothing changed. `./kotlin build` does not run it. There is no compiler-plugin variant any more, and the IntelliJ plugin still bundles detekt 1.23.8, so 2.0 rules have no in-editor display. For AI agents the tool fits well (about 1 to 3 seconds, one line per finding with rule id and position, SARIF), provided the agent cannot silence it.

### Cited Findings

CLI

- **[primary]** Installation routes: Homebrew, Scoop, SDKMAN!, or the release zip (`detekt-cli-2.0.0-alpha.8.zip`, then `bin/detekt-cli`). Exit codes: 0 "detekt ran normally and no issues were found", 1 "An unexpected error occurred", 2 "At least one issue was found", 3 "Invalid detekt configuration file detected". `--auto-correct`: "The default rule sets do NOT support auto correcting and won't change any line in the users code base." `--all-rules`: "Activates all available (even unstable) rules." — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli)
- **[first-hand]** The fat jar runs as `java -jar detekt-cli-2.0.0-alpha.8-all.jar` on JDK 24 (JDK 17 is the minimum since alpha.7). Relevant options from `--help`: `--input`, `--analysis-mode=(full|light)`, `--classpath`, `--jvm-target`, `--jdk-home`, `--config` (several files, later ones override), `--build-upon-default-config`, `--all-rules`, `--disable-default-rulesets`, `--plugins`, `--baseline`/`--create-baseline`, `--report <id>:<path>`, `--base-path`, `--fail-on-severity`, `--auto-correct`, `--parallel` ("Heuristics show performance benefits starting from 2000 lines of Kotlin code"), `--generate-config`, and free compiler arguments. Observed exit codes: 0 (clean, or all findings in the baseline), 2 (findings), 3 (unknown rule name with `validation: true`: "Property 'style>NoSuchRule' is misspelled or does not exist"). — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli)
- **[first-hand]** Console output is one line per finding in compiler style: `e: <path>:<line>:<col> <message> [<RuleName>]`, then `Analysis failed with N issues.` The `reason:` text configured for the `Forbidden*` rules is appended to the message, for example "The import `java.io.File` has been forbidden: I/O belongs in the shell, not in the core." — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli)

Compiler-plugin variant

- **[primary]** Removed in 2.0.0-alpha.7 with "no replacement"; details and the maintainers' reasoning are in section 1. — [detekt migration guide](https://detekt.dev/docs/next/introduction/migration), [detekt#9611](https://github.com/detekt/detekt/pull/9611)

Kotlin Toolchain 0.15.0

- **[primary]** The Toolchain's plugin system: "Plugins can currently extend the build with custom build actions — tasks." "Tasks can also serve as checks and commands." Task actions can "resolve arbitrary Maven dependencies as an ad hoc classpath". Status: "It is a preview, and things are guaranteed to change." "Packaging and publishing plugins" is listed under "Planned for upcoming releases". — [Toolchain plugins overview](https://kotlin-toolchain.org/latest/user-guide/plugins/overview/)
- **[primary]** Checks: "Checks are tasks that validate your application or the code base and report any issues found." "To fail a check, the underlying task should throw an exception during the task execution." Without arguments `./kotlin check` runs all tests and all checks; the page's own example is `./kotlin check detekt apiCheck`; `./kotlin show checks` lists them. The page does not say whether `./kotlin build` runs checks. — [Toolchain checks](https://kotlin-toolchain.org/latest/user-guide/plugins/topics/checks/)
- **[first-hand]** A local plugin that registers detekt as a check. Project layout: `project.yaml` lists `modules: [./app, ./detekt-check]` and `plugins: [./detekt-check]`; `app/module.yaml` contains `plugins: { detekt-check: enabled }`; `detekt-check/module.yaml` is `product: jvm/amper-plugin`.

  `detekt-check/plugin.yaml`:
  ```yaml
  tasks:
    detekt:
      action: !strictcheck.detekt
        sources: ${module.kotlinJavaSources}
        moduleClasspath: ${module.compileClasspath}
        detektClasspath:
          - dev.detekt:detekt-cli:2.0.0-alpha.8
        config: ${project.rootDir}/detekt.yml
        reportDir: ${taskOutputDir}

  checks:
    - detekt
  ```
  `detekt-check/src/strictcheck/Detekt.kt` (35 lines):
  ```kotlin
  package strictcheck

  import org.jetbrains.amper.plugins.Classpath
  import org.jetbrains.amper.plugins.Input
  import org.jetbrains.amper.plugins.ModuleSources
  import org.jetbrains.amper.plugins.Output
  import org.jetbrains.amper.plugins.TaskAction
  import java.io.File
  import java.nio.file.Path
  import kotlin.io.path.Path
  import kotlin.io.path.exists

  /** Runs the detekt CLI (full analysis mode) on the module's sources in a child JVM; a non-zero exit fails the check. */
  @TaskAction
  fun detekt(
      @Input sources: ModuleSources,
      @Input moduleClasspath: Classpath,
      @Input detektClasspath: Classpath,
      @Input config: Path,
      @Output reportDir: Path,
  ) {
      val sarif = reportDir.resolve("detekt.sarif")
      val command = listOf(
          Path(System.getProperty("java.home"), "bin", "java").toString(),
          "-cp", detektClasspath.resolvedFiles.joinToString(File.pathSeparator), "dev.detekt.cli.Main",
          "--input", sources.sourceDirectories.filter { it.exists() }.joinToString(File.pathSeparator),
          "--analysis-mode", "full",
          "--classpath", moduleClasspath.resolvedFiles.joinToString(File.pathSeparator),
          "--jvm-target", "17",
          "--build-upon-default-config", "--all-rules", "--config", config.toString(),
          "--report", "sarif:$sarif",
      )
      val exitCode = ProcessBuilder(command).redirectErrorStream(true).inheritIO().start().waitFor()
      check(exitCode == 0) { "detekt failed with exit code $exitCode, report: $sarif" }
  }
  ```
  Results (the `app` module contained the risky sample, the clean file and a `main`):
  ```
  $ ./kotlin show checks            ->  tests (builtin), detekt | detekt-check
  $ ./kotlin check detekt
  ✓ Compilation successful for 'detekt-check' [jvm]
  e: app/src/risky/Risky.kt:35:5 Usages of lateinit should be avoided. [LateinitUsage]
  …
  Analysis failed with 133 issues.
  ERROR: java.lang.IllegalStateException: detekt failed with exit code 2, report: build/tasks/_app_detekt@detekt-check/detekt.sarif
  exit=1                             (13.4 s first run incl. plugin compile and download; 4.7 s on the second run)
  $ ./kotlin check                  ->  same failure, exit=1 (runs tests and detekt)
  $ ./kotlin build                  ->  "Build successful", exit=0 (4.5 s): the check is not part of build
  ```
  With a passing configuration (risky file removed, one rule active): `Check successful`, exit 0; 6.3 s for the first run after the plugin changed, 1.27 s for the next two runs (the task is skipped as up to date), 3.5 s after touching one source file (detekt runs again). — [Toolchain checks](https://kotlin-toolchain.org/latest/user-guide/plugins/topics/checks/)

IDE

- **[first-hand]** The detekt IntelliJ plugin's latest release (v2.4.3, 2025-03-18) is "Based on detekt 1.23.8" and its `main` branch still depends on the 1.23.8 artifacts in the old `io.gitlab.arturbosch.detekt` group. — [detekt-intellij-plugin](https://github.com/detekt/detekt-intellij-plugin/blob/main/gradle/libs.versions.toml)

CI, reports and SARIF

- **[primary]** Report formats: HTML, Checkstyle XML, SARIF ("a standard format for the output of static analysis tools") and Markdown; `--base-path` makes paths relative in Checkstyle and SARIF. The docs show uploading the SARIF file to GitHub code scanning with `github/codeql-action/upload-sarif`, guarded by `if: success() || failure()` because the detekt step fails when there are findings. Merging reports across modules is a Gradle task. — [detekt reporting docs](https://detekt.dev/docs/introduction/reporting)
- **[first-hand]** The SARIF file from the strict run is SARIF 2.1.0 with one `run`, tool driver `detekt` carrying metadata for 241 rules (each with `helpUri` pointing at the rule's documentation and a Markdown help text), and 156 results of the form:
  ```json
  {
    "locations": [{"physicalLocation": {
      "artifactLocation": {"uri": "sample/src/risky/Risky.kt", "uriBaseId": "%SRCROOT%"},
      "region": {"startLine": 4, "startColumn": 1, "endLine": 4, "endColumn": 38}}}],
    "message": {"text": "The import `kotlinx.coroutines.GlobalScope` has been forbidden: unstructured concurrency."},
    "partialFingerprints": {"signature/v1": "19da2d0dbc280ce48fda1dabdd842c9981d240a7"},
    "ruleId": "detekt.style.ForbiddenImport"
  }
  ```
  The file is 369 KB, most of it rule metadata. — [detekt reporting docs](https://detekt.dev/docs/introduction/reporting)
- **[first-hand]** Report id trap: `--help` and the CLI docs list `'checkstyle', 'html', 'md', 'sarif'`, but `-r md:out.md` writes no file and exits 0; `-r markdown:out.md` writes the report. An unknown report id is ignored without a message. — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli)

Auto-correct

- **[primary]** The bundled rule sets do not auto-correct; the ktlint wrapper rule set does (formatting), and needs `--auto-correct`; custom rules can implement it. — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli)

Suitability as feedback for AI coding agents

- **[first-hand]** Properties measured above that matter for an agent loop: latency of about 1 s (light) to 3.5 s (full) on a small module and 16 s for 42k lines in full mode; deterministic output; a non-zero exit code; one line per finding with file, line, column, message and rule id; messages that carry the configured limit ("complexity: 34 … maximum allowed … '10'") or the configured reason; a SARIF file for tools. — [detekt CLI docs](https://detekt.dev/docs/gettingstarted/cli), [detekt reporting docs](https://detekt.dev/docs/introduction/reporting)
- **[first-hand]** Properties that work against it: an agent can make the check pass without fixing anything by writing `@Suppress("ALL")`, by regenerating the baseline, or by editing `detekt.yml` (section 4); pairs of rules can give contradictory instructions under `--all-rules`; in light mode or with a wrong classpath, type-aware rules vanish without notice, so "no findings" can mean "not checked". — [Suppressions.kt](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/detekt-core/src/main/kotlin/dev/detekt/core/suppressors/Suppressions.kt), [detekt migration guide](https://detekt.dev/docs/next/introduction/migration)
- **[primary]** The detekt repository itself now carries an `AGENTS.md` with guidance for AI coding agents working on detekt, which tells them to run detekt on the code base before submitting. This is about contributing to detekt, not a product feature. — [detekt AGENTS.md](https://github.com/detekt/detekt/blob/v2.0.0-alpha.8/AGENTS.md)

### Inferences

- Under Kotlin Toolchain the practical setup is the local check plugin above: about 50 lines of YAML and Kotlin, detekt resolved from Maven by coordinates, full-mode classpath taken from the module. Because Toolchain plugins cannot be published yet, each project carries its own copy.
- "Fails the build" is only true if the build command is `./kotlin check` (or CI runs it). `./kotlin build` and `./kotlin run` succeed on code that violates the subset. A compiler-side check does not have this gap.
- For agents, run detekt as a post-edit step and treat the configuration, the baseline and any `@Suppress` as protected: review-only files (for example through CODEOWNERS) and a separate guard that rejects new `@Suppress` annotations in the strict packages.
- A missing classpath should be treated as a failed check, not as a pass. The wrapper can enforce this by always passing `--analysis-mode full` and by failing when the module's compile classpath is empty.
- Developers get no in-editor display of detekt 2.0 findings today; the feedback loop is the terminal, CI, or an agent hook.

### Gaps

- I did not run detekt's Gradle plugin (`dev.detekt`); Gradle is acceptable for the project but was not needed to answer the question.
- I did not test whether the 1.23.8-based IntelliJ plugin can load a 2.0 rule jar; the package rename makes that very unlikely.
- No source was found on how well AI coding agents respond to detekt output specifically (fix rates, loops); the suitability points are from the tool's observable behaviour.
- Whether the Toolchain will ship an official detekt or linter integration is not documented.

## 7. What do the neighbouring tools add beyond detekt?

### Takeaway

None of the neighbours replaces detekt as the place for subset rules, and none documents Kotlin Toolchain support. The useful additions are narrow: ktlint for formatting, Konsist or ArchUnit for architecture and layering tests (the "verified core may not depend on the shell" rule), Qodana for running IntelliJ's own Kotlin inspections in CI, and the compiler's own warning flags, which now cover some checks that used to need a linter.

### Cited Findings

All rows **[primary]** (pages fetched by a sub-researcher) unless marked.

| Tool | Version and date | Works on | What it adds beyond detekt | Limits for this purpose |
|---|---|---|---|---|
| ktlint | 2.0.0, 2026-12-07, "Update to Kotlin 2.5.0"; "This project is no longer maintained by Pinterest"; coordinates moved from `com.pinterest.ktlint` to `io.github.ktlint.core` | syntax tree only | formatting with auto-format, `.editorconfig`, standalone CLI, custom rule sets (`RuleV2`, `-R jar`) | no documented type resolution; a formatter, not a correctness tool. detekt can wrap it (99 rules) |
| Konsist | 1.0.0-beta.1, 2026-11-04 (revived after a 22-month gap) | Kotlin syntax tree ("built on top of Kotlin Compiler Psi"), run as unit tests | architecture tests in Kotlin: `assertArchitecture { val core = Layer("Core", "pkg.core.."); shell.dependsOn(core); core.dependsOnNothing() }`; declaration queries (for example "every class in package X is a data class with only `val`s") | no type resolution, function bodies as text; "Only `import` directives are checked", so a fully qualified reference without import is not seen; Kotlin 2.5 support statement not found |
| ArchUnit | 1.5.1, 2026-09-25 | JVM bytecode, run as unit tests | dependency rules that are exact because they read bytecode: `noClasses().that().resideInAPackage("..core..").should().dependOnClassesThat().resideInAPackage("..shell..")`, layered architectures, cycle detection, `FreezingArchRule` for legacy violations | sees Kotlin as bytecode: top-level functions live in `*Kt` classes (issue open since 2021), inline functions disappear, `internal` is public |
| Android Lint | bundled with the Android Gradle Plugin | UAST and PSI with types, "Data flow analysis within a method" (`DataFlowAnalyzer`) | the only neighbour with a built-in intra-procedural data-flow helper; usable for pure Kotlin modules through the Lint Gradle plugin ("no longer intended only for Android code") | "Lint's APIs are not stable"; effectively bound to Gradle; version and Kotlin 2.5 statement not found |
| Qodana | 2026.3 (CLI 2026.3.4, 2026-12-17) | IntelliJ's inspection engine, K2 mode by default | about 181 Kotlin inspections (probable bugs 45, style 47, redundant constructs 36, coroutines 15, …) in CI; quality gate with exit code 255; SARIF | free `qodana-jvm-community` linter versus paid tiers (from €5 per active contributor per month); custom rules (FlexInspect `.inspection.kts`) are paid only; resolves dependencies from Gradle or Maven, Toolchain import not found |
| SonarQube Kotlin (sonar-kotlin) | 3.14.0, 2026-11-18, "Upgrade Kotlin compiler to 2.4.x"; server docs: "Version 2.4.21 is fully supported" | K2-based analyzer | "170+" rules, cognitive complexity rule (default 15), dashboards, taint analysis in paid editions; imports detekt, ktlint and Android Lint reports | Kotlin 2.5 not listed; no custom Kotlin rules (only import of external issues); no cyclomatic-complexity rule for Kotlin |
| diktat | 2.0.0, 2023-12-18 (still the latest) | ktlint-based | a second opinionated style rule set | built for Kotlin 1.9.21; stale |
| Kotlin compiler flags | 2.5.0 | the compiler | `-Werror`; `-Wextra` (extra checks such as unreachable code, unused variables, redundant constructs, `CAN_BE_VAL`); `-Xwarning-level=NAME:(error\|warning\|disabled)` per diagnostic; the unused return value checker, stable and on by default in 2.5 in `check` mode (`-Xreturn-value-checker=full` for all functions) | fixed catalogue; no custom rules without a plugin |

Sources: [ktlint releases](https://api.github.com/repos/pinterest/ktlint/releases), [ktlint 2.x migration](https://ktlint.github.io/ktlint/dev-snapshot/api/migrate-to-ktlint-2.x/), [Konsist docs](https://docs.konsist.lemonappdev.com/), [Konsist architecture assertions](https://docs.konsist.lemonappdev.com/writing-tests/architecture-assert), [ArchUnit user guide](https://www.archunit.org/userguide/html/000_Index.html), [ArchUnit#528](https://github.com/TNG/ArchUnit/issues/528), [Android Lint API guide](https://googlesamples.github.io/android-custom-lint-rules/api-guide.html), [Qodana linters](https://www.jetbrains.com/help/qodana/linters.html), [Qodana pricing](https://www.jetbrains.com/qodana/buy/), [FlexInspect](https://www.jetbrains.com/help/qodana/flexinspect.html), [Kotlin inspections list](https://www.jetbrains.com/help/inspectopedia/Kotlin.html), [SonarQube Kotlin](https://docs.sonarsource.com/sonarqube-server/analyzing-source-code/languages/kotlin), [SonarQube: adding coding rules](https://docs.sonarsource.com/sonarqube-server/extension-guide/adding-coding-rules), [diktat releases](https://api.github.com/repos/saveourtool/diktat/releases), [What's new in Kotlin 2.5](https://kotlinlang.org/docs/whatsnew25.html), [Kotlin compiler options](https://kotlinlang.org/docs/compiler-reference.html), [unused return value checker](https://kotlinlang.org/docs/unused-return-value-checker.html).

- **[primary]** JetBrains' own page on code analysis for Kotlin/JVM covers Maven and Gradle setups only; none of the tools above documents an integration with Kotlin Toolchain. — [Kotlin: JVM code analysis](https://kotlinlang.org/docs/jvm-code-analysis.html)
- **[first-hand]** The compiler has overtaken detekt's default configuration on ignored results: `kotlinc` 2.5.0 with default flags warns about the unused `list.map { … }` in my sample, while detekt's default `IgnoredReturnValue` (`restrictToConfig: true`) reports nothing there; detekt reports it only with `restrictToConfig: false`, which also flags `MutableList.add`. Neither the compiler's `check` nor `full` mode reports the ignored Java call `File.delete()`; detekt in the non-restricted mode does. — [unused return value checker](https://kotlinlang.org/docs/unused-return-value-checker.html)

### Inferences

- For a "verified core plus easy shell" layout, the dependency direction (core must not import or call the shell, I/O, reflection, time, randomness) is the one rule family where a second tool beats detekt. ArchUnit checks it on bytecode and therefore cannot be fooled by fully qualified names or missing imports, which both detekt's `ForbiddenImport` and Konsist can.
- Qodana is the only way to get IntelliJ's Kotlin inspections (which are the checks developers already see in the editor) as a build gate, but custom rules are behind the paid tiers and it is the heaviest tool to run.
- SonarQube is not an option for Kotlin 2.5.0 today.
- Checks keep moving from linters into the Kotlin compiler (`-Wextra` in 2.1, per-diagnostic levels in 2.2, the return-value checker in 2.3 to 2.5). A strict profile should take everything the compiler offers first and use the linter for the rest.

### Gaps

- Versions and Kotlin 2.5 support statements were not found for Android Lint and Konsist.
- None of the neighbours was run first-hand.
- The other researcher's notes cover compiler flags in depth; they are only listed here.

## 8. Linter or compiler plugin for enforcing a strict Kotlin subset?

### Takeaway

Use both, each for what it is good at. Subset restrictions (bans, allow-lists, size limits) belong in the linter: detekt sees the same resolved types and calls as a compiler plugin for these purposes, a rule needs less code and no per-Kotlin-version build, the underlying API is the one JetBrains publishes for tools, and every precedent in other ecosystems puts restriction lints there. What a linter cannot do is be unskippable and be part of compilation: detekt is a separate step that `./kotlin build` does not run and that `@Suppress("ALL")` silences. The compiler plugin, which the project needs anyway for verification, should carry the few checks that must hold for a proof to be meaningful, and it needs its own defence against `@Suppress`, because I found that a K2 plugin's error diagnostics are silently suppressible too.

### Cited Findings

First-hand experiment: the same check ("no `lateinit`") as a K2 compiler plugin, and how it can be skipped **[first-hand]**

A minimal plugin for Kotlin 2.5.0 with a FIR property checker (35 lines of code without imports) and, as a second stage, an IR-phase check that reports through the message collector (50 lines in total):

```kotlin
package strictplugin
// imports omitted: org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar, …fir.extensions.*, …fir.analysis.checkers.*,
// …diagnostics.*, …backend.common.extensions.*, …ir.visitors.*, …config.MessageCollectorAccess, …config.messageCollector

class StrictRegistrar : CompilerPluginRegistrar() {
    override val pluginId = "strict.subset"
    override val supportsK2 = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        FirExtensionRegistrarAdapter.registerExtension(StrictFir())
        @OptIn(MessageCollectorAccess::class)
        IrGenerationExtension.registerExtension(StrictIr(configuration.messageCollector))
    }
}

class StrictFir : FirExtensionRegistrar() {
    override fun ExtensionRegistrarContext.configurePlugin() {
        +{ session: FirSession -> StrictCheckers(session) }
        registerDiagnosticContainers(StrictDiagnostics)
    }
}

object StrictDiagnostics : KtDiagnosticsContainer() {
    val STRICT_LATEINIT by error1<PsiElement, String>()

    override fun getRendererFactory(): BaseDiagnosticRendererFactory = Renderers

    object Renderers : BaseDiagnosticRendererFactory() {
        override val MAP by KtDiagnosticFactoryToRendererMap("Strict") { map ->
            map.put(STRICT_LATEINIT, "lateinit property ''{0}'' is outside the strict subset", CommonRenderers.STRING)
        }
    }
}

class StrictCheckers(session: FirSession) : FirAdditionalCheckersExtension(session) {
    override val declarationCheckers = object : DeclarationCheckers() {
        override val propertyCheckers: Set<FirPropertyChecker> = setOf(LateinitChecker)
    }
}

object LateinitChecker : FirPropertyChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: FirProperty) {
        if (declaration.isLateInit) {
            reporter.reportOn(declaration.source, StrictDiagnostics.STRICT_LATEINIT, declaration.name.asString())
        }
    }
}

/** Second stage: runs after FIR, reports through the message collector, which @Suppress does not filter. */
class StrictIr(private val messages: MessageCollector) : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        moduleFragment.acceptChildrenVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)

            override fun visitProperty(declaration: IrProperty) {
                if (declaration.isLateinit) {
                    messages.report(CompilerMessageSeverity.ERROR, "lateinit property '${declaration.name}' is outside the strict subset (IR-phase check)")
                }
                super.visitProperty(declaration)
            }
        })
    }
}
```

Test input:

```kotlin
package demo

class Plain { lateinit var a: String }

@Suppress("STRICT_LATEINIT")
class Quiet { lateinit var b: String }

@Suppress("ERROR_SUPPRESSION", "STRICT_LATEINIT")
class Quieter { lateinit var c: String }

class Fine { val d: String = "ok" }
```

Results with `kotlinc` 2.5.0 `-Xplugin=strict-plugin.jar`:

```
-- FIR checker only, whole file
Demo.kt:3:15: error: lateinit property 'a' is outside the strict subset          exit 1, no class files

-- FIR checker only, file without class Plain (only the two @Suppress-ed classes and Fine)
(no diagnostics)                                                                 exit 0, 3 class files
  ... same with -Werror, and with -Xwarning-level=ERROR_SUPPRESSION:error         exit 0, 3 class files

-- FIR checker + IR-phase check, file without class Plain
error: lateinit property 'b' is outside the strict subset (IR-phase check)
error: lateinit property 'c' is outside the strict subset (IR-phase check)        exit 1, no class files
```

- A plugin-defined **error** is suppressed by `@Suppress("STRICT_LATEINIT")` without any trace: no warning, exit code 0, class files written. `-Werror` does not help because nothing is reported. — [Kotlin compiler options](https://kotlinlang.org/docs/compiler-reference.html)
- For the compiler's own errors the behaviour differs: `@Suppress("VAL_REASSIGNMENT")` and `@Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")` also let the code compile, but the compiler emits the warning `ERROR_SUPPRESSION` ("suppression of error 'VAL_REASSIGNMENT' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PRESERVED"), which `-Werror` or `-Xwarning-level=ERROR_SUPPRESSION:error` turns into a build failure. That warning was not emitted for the plugin's diagnostic. — [Kotlin compiler options](https://kotlinlang.org/docs/compiler-reference.html)
- An error reported from the IR phase through the message collector is not affected by `@Suppress` and fails the build. In 2.5.0 that route is discouraged by the API itself: `configuration.messageCollector` is an error-level opt-in ("direct access to the message collector is discouraged. Consider using `CompilerConfiguration.report`", annotation `org.jetbrains.kotlin.config.MessageCollectorAccess`), and `IrPluginContext` no longer has a `messageCollector` member, only `diagnosticReporter`. Such errors carry no source position unless the plugin builds one, and they do not appear in the editor. — [Kotlin: custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html)
- Compiling the plugin without `-opt-in=org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi` fails with "this API is experimental. There are no stability guarantees for it" on `CompilerPluginRegistrar`, `ExtensionStorage` and `registerExtension`. — [Kotlin: custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html)
- A plugin jar path that does not exist is a hard error ("plugin classpath entry points to a non-existent location"), whereas a jar without a registrar service file is accepted silently and checks nothing (I produced one by accident: the build passed). — [Kotlin compiler options](https://kotlinlang.org/docs/compiler-reference.html)

Comparison along the requested dimensions. Plugin facts marked "notes" are from the project's existing research note ([kotlin_compiler_plugin.md](../Kotlin%20formal%20verification%20plugin%20design/kotlin_compiler_plugin.md), [feasibility_spike.md](../Kotlin%20formal%20verification%20plugin%20design/feasibility_spike.md)), which cites its own primary sources; everything else is from the sections above.

| Dimension | Linter: detekt 2.0.0-alpha.8 (custom rules, full mode) | K2 compiler plugin (FIR checkers) |
|---|---|---|
| Resolved types, calls, annotations | Yes, through the Analysis API: resolved callee, declared and expression types, subtyping, annotations on symbols (my two rules use all of these). None in light mode. | Yes: checkers receive the fully resolved FIR tree (notes). |
| Control flow and data flow | Limited. The bundled Analysis API exposes `KaDataFlowProvider` (`getSmartCastInfo`, `computeExitPointSnapshot`) and the compiler's diagnostics (`KaDiagnosticProvider.diagnostics`, also `diagnosticsIgnoringSuppression`); I found no control-flow-graph type in its public packages (`javap` listing of the CLI jar). | Yes: `FirControlFlowChecker.analyze(graph: ControlFlowGraph)`, smart-cast and data-flow information (notes; not exercised in the spike). |
| Cross-module facts | Sees signatures and annotations of dependencies on the classpath, never their bodies. Cannot attach facts to compiled output. A wrong classpath loses findings silently. | Same visibility of dependencies; in addition a plugin can write its own metadata into the compiled module for downstream compilations (notes). |
| Failing the build | Exit code 2; a separate step. `./kotlin build` passes on violating code; only `./kotlin check` or CI fails. | Errors stop compilation: no class files, every build path is covered. |
| How easily skipped | Not running the check; `@Suppress("ALL")` (cannot be closed by configuration); baseline file; editing the YAML; light mode or missing classpath. | `@Suppress("<DIAGNOSTIC>")` silently removes a FIR error; removing the plugin from the build file; a jar without registrar. IR-phase message-collector errors cannot be suppressed from source. |
| Suppression control | `ForbiddenSuppress` (text match, bypassable), `ForbiddenAnnotation` (itself suppressible). No per-finding justification mechanism. | Whatever the plugin implements: it can inspect `@Suppress` annotations itself, or re-check in the IR phase. Nothing built in. |
| Inline IDE diagnostics | None for 2.0 today: the IntelliJ plugin bundles 1.23.8. | IntelliJ IDEA 2026.3 or later loads third-party K2 plugins when the jar's manifest declares a matching build range; under Kotlin Toolchain IDE support for third-party plugins is "best-effort" with an open issue ([KTC-6179](https://youtrack.jetbrains.com/issue/KTC-6179)) (notes). FIR diagnostics then appear as ordinary compiler errors. |
| Incremental performance | Re-analyses the whole input on each run: about 3 s for 255 lines, 16 s for 42k lines in full mode. Build tools skip the task when inputs are unchanged (1.3 s under Toolchain). No per-file incrementality. | Rides on incremental compilation: only changed files are re-checked. The downside is stale results: unchanged callers are not re-checked when a callee's body-level specification changes, and a changed plugin jar does not trigger re-checking (notes). Checkers also run in the editor, so they must be cheap (notes). |
| API stability across Kotlin releases | Rule API still alpha and rewritten once (1.x to 2.0). The underlying Analysis API is the surface JetBrains publishes for tools; 2.5 moved declarations between packages (import-level fixes). detekt absorbs compiler changes: alpha.8 shipped 9 days after Kotlin 2.5.0. | "Unstable and introduces breaking changes in every release" per JetBrains' documentation; opt-in required; stabilisation issue [KT-49508](https://youtrack.jetbrains.com/issue/KT-49508) open since 2021 (notes). The 2.5.0 compiler refuses to compile a plugin without the experimental opt-in, and direct message-collector access needs a second, error-level opt-in (first-hand). The plugin must be rebuilt, and possibly edited, for every Kotlin release. |
| Installation and distribution | One jar plus YAML; a rules jar via `--plugins` or Maven coordinates. Runs on any JDK 17+. Tied to detekt's bundled Kotlin (2.5.0), not to the project's compiler build. | Must be published per Kotlin version and wired into every build tool; Gradle needs a companion Gradle plugin, Toolchain needs Maven coordinates (notes). |
| Kotlin Toolchain 0.15.0 | No official integration. Works as a local check plugin (35 lines, section 6). Rule module builds; rule tests fail under `./kotlin test` (section 5). | `settings.kotlin.compilerPlugins` with `id`, Maven `dependency` and `options`; a local module is rejected, so the plugin has to be published to Maven local between builds (notes). |
| Code size for one simple check | Built-in rule exists; a custom equivalent is about 10 lines plus a 4-line provider. Two type-aware rules: about 80 lines. | 35 lines for registrar, FIR registrar, diagnostics container with renderer, and checker; 50 with the IR stage. |

Precedents from other ecosystems (**[primary]**, pages fetched by a sub-researcher; quotations as extracted)

- Google and Error Prone (Java). "When possible, we try to push static analysis into the compiler." "We have found repeatedly that developers ignore compiler warnings." "We either enable a compiler check as an error (and break the build) or don't show it in compiler output." A check must be actionable, "Produce no effective false positives", and "Report issues affecting only correctness rather than style or best practices". Error Prone's own bar for an error-level check: it "should have no false positives"; "We want to fix impactful bugs, not enforce best practices or style rules." Checks are still suppressed with `@SuppressWarnings`. The cost of living in the compiler shows in the install notes: it must run on JDK 21+, each older JDK is frozen at an old Error Prone version, and `--add-exports` flags are needed. — [Software Engineering at Google, ch. 20](https://abseil.io/resources/swe-book/html/ch20.html), [Error Prone criteria](https://errorprone.info/docs/criteria), [Error Prone installation](https://errorprone.info/docs/installation)
- Checkstyle, the conventional-linter end of the Java spectrum, states its limits plainly: "You cannot determine the type of an expression." "You cannot see the contents of other files." — [Checkstyle: writing checks](https://checkstyle.org/writing-checks.html)
- NullAway (a type-system extension shipped as an Error Prone plugin): build overhead 1.15× against 2.8× to 5.1× for comparable tools; of the null-pointer failures that remained in production, the causes were "unchecked third-party libraries (64%), deliberate error suppressions (17%), or reflection and other forms of post-checking code modification (17%)". — [NullAway paper, arXiv:1907.02127](https://arxiv.org/abs/1907.02127), [NullAway repository](https://github.com/uber/NullAway)
- Rust: Clippy versus rustc. Clippy is a separate tool built against unstable compiler internals with a pinned nightly and shipped through rustup alongside the compiler. Its "restriction" group is defined as "lints which prevent the use of language and library features" and is not meant to be enabled wholesale. Lint levels include `forbid`, which cannot be overridden further down, and `clippy.toml` offers `disallowed-methods`, `disallowed-types` and `disallowed-macros`. Lints are moved up into rustc only when they are about correctness with essentially no false positives. Third-party lints (Dylint) carry the caveat that "all lints (including Clippy's) are built upon unstable compiler APIs". In 2025 Clippy announced a feature freeze for lack of maintainer capacity, at "over 750" lints. — [Clippy documentation](https://doc.rust-lang.org/clippy/), [Dylint](https://github.com/trailofbits/dylint)
- TypeScript: typescript-eslint versus `tsc`. "Typed lint rules call to the same TypeScript APIs as the command-line `tsc`"; "typed linting will slow your linting down to roughly the speed of type checking your project". The division of labour as its maintainer puts it: "TypeScript enforces what you can do, whereas ESLint enforces what you should do." The predecessor TSLint was deprecated in 2019. The dependence on the compiler's API became a problem in 2026: TypeScript 7.0 (the native rewrite, July 2026) shipped without the programmatic API that typescript-eslint uses; a typescript-eslint issue reports crashes with TypeScript 7, and the alternative that works, tsgolint, is pinned to an exact TypeScript version and covers 59 of typescript-eslint's 61 type-aware rules. — [typescript-eslint: typed linting](https://typescript-eslint.io/blog/typed-linting/), [ESLint blog: differences between ESLint and TypeScript](https://eslint.org/blog/2025/01/differences-between-eslint-and-typescript/), [oxc: type-aware linting stable](https://oxc.rs/blog/2026-07-22-type-aware-linting-stable), [typescript-eslint#12518](https://github.com/typescript-eslint/typescript-eslint/issues/12518), [TypeScript blog](https://devblogs.microsoft.com/typescript/) (the exact post URL for the 7.0 announcement was not retained)
- Jetpack Compose uses both forms at once: the Compose compiler plugin reports the errors without which generated code would be wrong (for example calling a composable from a non-composable context), while usage rules (naming, `remember` misuse, coroutine creation during composition) ship as lint checks with the library; the documentation notes that lint and library versions have to match. Sub-researcher count: 24 compiler diagnostics versus 16 runtime lint checks; no official statement of the split's rationale was found. — [Compose lint documentation](https://developer.android.com/develop/ui/compose/tooling/lint), [Compose compiler sources](https://github.com/JetBrains/kotlin/tree/v2.5.0/plugins/compose)
- Kotlin itself has moved checks from linters into the compiler: `-Wextra` (2.1.0), per-diagnostic severity with `-Xwarning-level` (2.2.0), and the unused return value checker (experimental in 2.3.0, stable and on by default in 2.5.0), which overlaps detekt's `IgnoredReturnValue`. — [What's new in Kotlin 2.5](https://kotlinlang.org/docs/whatsnew25.html), [unused return value checker](https://kotlinlang.org/docs/unused-return-value-checker.html)
- Go: `go test` runs only "a high-confidence subset of the default go vet checks"; the criteria for a vet check are correctness, frequency and precision. — [cmd/go documentation](https://pkg.go.dev/cmd/go)

### Inferences

- **Is a conventional linter more useful than a compiler plugin for the subset? For the restrictions, yes.** Every restriction I tried ("no `lateinit`", "only `val`s of immutable types in package X", "`@Verified` functions call only allow-listed or annotated functions", banned APIs, size limits) is expressible in detekt with resolved types, in a fraction of the code, against an API that survives Kotlin upgrades with import fixes, and without building and publishing a compiler plugin for each Kotlin release. This matches the precedents: no ecosystem puts "you may not use this language feature" rules in the compiler; they live in a linter that has compiler-grade semantic information (Clippy's restriction group, typescript-eslint's strict configurations, Compose lint).
- **A linter is not sufficient where the restriction is a premise of a proof.** If the verifier assumes "no mutable state reachable from here" or "only verified or trusted callees", a check that is a separate build step and can be switched off with one annotation is too weak. Those few premises should be re-checked by the compiler plugin that does the verification, in the same pass, and treated as part of the proof obligation rather than as lint.
- **The compiler-plugin route has the same suppression problem, and a worse API-stability problem.** A FIR error is silently removed by `@Suppress("NAME")`; the plugin has to defend itself (re-check in the IR phase, or refuse `@Suppress` on verified declarations). And the plugin API is declared unstable by JetBrains, a status the 2.5.0 compiler enforces with error-level opt-ins. Each check moved from detekt to the plugin adds maintenance per Kotlin release, so only move what must be unskippable.
- **Suggested layering** (an inference from the above, to be weighed with the other research notes):
  1. Compiler flags as the baseline (`-Werror`, `-Wextra`, return-value checker, explicit API mode; see the compiler-settings note).
  2. detekt 2.0 with an explicit rule allow-list (not `--all-rules`), tightened size limits, the `Forbidden*` family, and a small custom rule set for the subset's mutable-state and cast rules; always in full mode; wired as a Toolchain check, run in CI and after agent edits.
  3. A guard outside detekt that rejects `@Suppress`/`@file:Suppress` in strict packages and protects `detekt.yml` and any baseline through review.
  4. An architecture test on bytecode (ArchUnit) for "core does not depend on shell".
  5. The compiler plugin for verification, re-checking only the premises its proofs depend on and making those errors non-suppressible.
- **Prototype in the linter, promote sparingly.** The pattern in Rust (Clippy to rustc), Go (vet subset in `go test`) and Kotlin itself (return-value checker) is that a check starts as a lint and is promoted into the compiler only once it is about correctness and has essentially no false positives. The same path fits this project: detekt rules first, promotion into the plugin for the handful that prove both precise and necessary.
- **Unverified boundaries deserve first-class tracking.** NullAway's post-mortem numbers (64% unchecked libraries, 17% deliberate suppressions) suggest that for a "verified core plus trusted specs" design the residual risk will concentrate in `@Trusted` declarations and suppressions. Both are countable with the tools above (a detekt rule or a simple report can list them), and their count is a better health metric than the number of lint findings.

### Gaps

- I did not verify whether a FIR checker can report a diagnostic that `@Suppress` cannot remove (for example through a different reporter API); I only showed that the standard `reportOn` path is suppressible and that the IR-phase message collector is not.
- The existing plugin notes list IDE behaviour as unverified; I did not test in-editor display of either plugin diagnostics or detekt findings.
- No measurement of incremental-build cost for a plugin with real checkers versus detekt on the same module; the performance row compares a whole-module detekt run with qualitative plugin behaviour from the notes.
- For Clippy the sub-researcher's exact sub-page URLs were not retained; the link is to the documentation root. The Compose counts (24 and 16) are the sub-researcher's counts from source listings, not re-checked by me.
- Whether JetBrains plans a stable "checker" API for third parties (separate from the full plugin API) was not found.
