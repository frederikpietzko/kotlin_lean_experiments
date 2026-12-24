# SnaKt hands-on: what it accepts, rejects and assumes today, and what a restricted Kotlin subset would change

Research date: 2026-12-20. Subject: https://github.com/JetBrains/SnaKt, `main` at commit
`5875262a3cd9ca0982b2eb31f2e7df587f557089` (2026-12-01 17:42 +0100, "Clean up fixtures for stricter Kotlin
diagnostics"). This note does not repeat `research_notes/Kotlin formal verification plugin design/kotlin_prior_art.md`
section 1; everything here comes from the repository itself or from runs on this machine.

## How to read this note

**Hard limit of this research: no SMT solver was installed or executed.** SnaKt needs an external `z3` binary to
verify anything. I could therefore build the plugin and run its **Kotlin-to-Viper conversion**, and read the
repository's recorded verification results, but I could **not verify a single function myself**. Wherever this note
says "would verify" or "would fail", that is a reading of the generated Viper text, not an observed verifier verdict.
Key Question 8 lists every such open point.

Evidence labels used on every finding:

| Label | Meaning |
|---|---|
| **[RUN]** | First-hand run on this machine (command and trimmed output are given). All runs are conversion-only unless stated. |
| **[REPO]** | Read from the repository at the commit above. Paths are relative to the repo root; prepend `https://github.com/JetBrains/SnaKt/blob/5875262a3cd9ca0982b2eb31f2e7df587f557089/`. Evidence kind (A) = conversion source code, (B) = test data and golden files. |
| **[WEB]** | Read on a public web page (URL given), used only to explain an observation. |
| **[UNVERIFIED]** | My inference; not confirmed by a run or a source. |

Path abbreviations: `CP/` = `formver.compiler-plugin/`; `core/` = `formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/`;
`TD/` = `formver.compiler-plugin/testData/diagnostics/`.

### Probe harness (reproducible recipe)

All probes were compiled with the Kotlin 2.3.0 command-line compiler class taken from the Gradle cache, the freshly
built plugin jar, and the JVM system property `formver.testRun=true`. That property is the switch the repository's own
test task sets (`CP/build.gradle.kts`: `systemProperty("formver.testRun", "true")`); with it the checker stores the Viper
program and returns before creating the Silicon verifier (`CP/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/ViperPoweredDeclarationChecker.kt`,
`if (!inTestRun) { … SiliconFrontend(emptyList()) … }`). `log_level=short_viper_dump` makes the plugin print the
generated Viper as `info:` diagnostics.

```sh
# run.sh <conv|noflag> <file.kt> [extra kotlinc args]   (conv adds -Dformver.testRun=true)
"$JAVA_HOME/bin/java" -Xss30m -Xmx2g $FLAG \
  -cp "$KOTLINC_JAR:$STDLIB:$SCRIPT_RT:$REFLECT:$COROUTINES:$ANN13:$TROVE" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "$STDLIB:$ANNOT${EXTRA_CP:+:$EXTRA_CP}" \
  -Xplugin="$PLUGIN" \
  -P plugin:org.jetbrains.kotlin.formver:log_level=${LOG:-short_viper_dump} \
  -P plugin:org.jetbrains.kotlin.formver:conversion_targets_selection=${CONV:-all_targets} \
  -d "$OUT" "$@" "$SRC"
# KOTLINC_JAR = kotlin-compiler-2.3.0.jar, STDLIB = kotlin-stdlib-2.3.0.jar (both from the Gradle cache),
# PLUGIN = formver.compiler-plugin/build/libs/formver.compiler-plugin-0.1.0-SNAPSHOT.jar,
# ANNOT  = formver.annotations/build/libs/formver.annotations-0.1.0-SNAPSHOT.jar, JAVA_HOME = Temurin 17.
```

kotlinc prints no `info:` lines for a file that has any error, so a small Python driver (`multi.py`) splits each probe
file on `//// name` markers and compiles every section separately with a shared prelude. One conversion takes about
1.5 s. In the outputs below, `[kotlinc exit=N]` is the real compiler exit code (0 = converted, 1 = error diagnostics,
2 = compiler crashed with a stack trace).

### Two runs that reached the verifier's start-up (disclosure)

- **Accidental.** One batch (probe files p05 to p09) was first started without the conversion-only flag, because my
  driver read an extra compiler argument as its mode argument. Silicon was initialised, looked for a prover and
  stopped: every function reported `error: an internal error has occurred. Details: Cannot run prover at location 'z3': not a file.`
  No solver exists on this machine (`command -v z3` → exit 1, `Z3_EXE` unset, the plugin jar contains no native
  library), so nothing was verified. I then hard-wired the driver to conversion-only and re-ran the batch; all outputs
  quoted below are from the re-run (0 occurrences of "Cannot run prover").
- **Deliberate, once.** Probe p16 (Key Question 4) was compiled in production mode under the same no-solver condition
  to see *which* functions the plugin sends to the verifier. It failed at the same point, as the task brief allowed
  ("let those steps fail"). `pgrep -x z3` afterwards → exit 1.

---

## Key Question 1: Repository facts, build, and how a consumer applies the plugin

### Takeaway

SnaKt `main` is a roughly 20.7k-line K2 compiler plugin pinned to Kotlin 2.3.0 since March 2026; it built from a cold
cache in 1 min 37 s on JDK 17 and its 142 conversion tests pass without a solver. Real use needs a locally published
snapshot plus an external Z3 4.8.7 binary; without that binary every converted function is a compile error.

### Cited Findings

- **[RUN]** Commit and history: `git rev-parse HEAD` → `5875262a3cd9ca0982b2eb31f2e7df587f557089`; 178 commits on
  `main`; first commit 2025-06-18; 16 contributors (`git shortlog -sn HEAD | wc -l`); commits per month in 2026:
  Jan 2, Feb 4, Mar 30, Apr 21, May 21, Jun 18, Jul 15, Aug 10, Sep 0, Oct 13, Nov 0, Dec 1.
- **[WEB]** `https://api.github.com/repos/JetBrains/SnaKt` (fetched 2026-12-20): 61 stars, 7 forks, 129 open issues,
  not archived, last push 2026-12-03.
- **[REPO]** `README.md`: "The plugin is still in early development and large parts of Kotlin syntax are not
  supported." and "At present, we do not distribute any part of the plugin through a central repository. If you would
  like to use the plugin, clone it and use the `publishToMavenLocal` task". `LICENSE.txt`: Apache License 2.0.
- **[REPO]** Pinned versions, `gradle/libs.versions.toml`: `kotlin = "2.3.0"`, `silicon = "2026-04-10_b005beb"`,
  `detekt = "1.23.7"`, `shadow = "9.4.3"`, `kotlinx-collections-immutable = "0.3.7"`, `junit4 = "4.13.2"`. Gradle
  wrapper 8.14.3 (`gradle/wrapper/gradle-wrapper.properties`). No `jvmToolchain`; CI (`.github/workflows/gradle.yml`)
  uses JDK 21 (Corretto) and installs Z3 4.8.7, then runs `detekt`, `apiCheck`, `:formver.compiler-plugin:locality:test`
  and `:formver.compiler-plugin:test`. Extra Maven repositories in `settings.gradle.kts`:
  `maven.pkg.jetbrains.space/kotlin/p/kotlin/bootstrap` and `packages.jetbrains.team/maven/p/kotlin-formver/maven`
  (the Silicon build). `gradle.properties`: `-Xmx2g -XX:MaxMetaspaceSize=512m`, build cache and configuration cache on.
- **[RUN]** Kotlin 2.3.0 has been the pin since commit `249f3f60` (2026-03-18, "Fix classloader leak and upgrade to
  Kotlin 2.3.0 (#65)"): `git log -G'kotlin *= *"2\.'`.
- **[RUN]** Code size, main sources only (`find … -name '*.kt' | xargs wc -l`, files / lines):

  | Module | Files | Lines |
  |---|---:|---:|
  | `formver.annotations` | 2 | 147 |
  | `formver.common` | 11 | 449 |
  | `formver.gradle-plugin` | 5 | 280 |
  | `formver.compiler-plugin/cli` | 2 | 219 |
  | `formver.compiler-plugin/core` (FIR → embedding → Viper) | 121 | 12,187 |
  | `formver.compiler-plugin/locality` | 42 | 2,185 |
  | `formver.compiler-plugin/plugin` (checker, diagnostics) | 10 | 688 |
  | `formver.compiler-plugin/uniqueness` | 26 | 1,957 |
  | `formver.compiler-plugin/viper` (Viper AST, Silicon bridge) | 31 | 2,619 |
  | **Total** | **250** | **about 20,700** |

  Test fixtures: `CP/test-fixtures` 6 files / 605 lines; generated JUnit runner `CP/test-gen` 1 file / 945 lines.
- **[RUN]** Test data: `CP/testData` holds 123 `.kt` files, 120 `.fir.diag.txt` (conversion goldens with the generated
  Viper) and 18 `.viper.diag.txt` (verification goldens, present only where the verifier reported something);
  `CP/locality/testData` holds 27 `.kt` and 26 goldens. Directives in test files: 65 `FULL_JDK`, 22 `UNIQUE_CHECK_ONLY`,
  6 `RENDER_PREDICATES`, 6 `NEVER_VALIDATE`, 5 `WITH_STDLIB`, 4 `REPLACE_STDLIB_EXTENSIONS`, 2 `USE_STDLIB`,
  2 `FULL_VIPER_DUMP`, 1 `ALWAYS_VALIDATE`.
- **[RUN]** A grep over `CP/testData` finds **no test** for: sealed classes, enums, data classes, value classes,
  `lateinit`, `suspend`, `require(`; one `companion object` (in `TD/uniqueness_checker/constructor.kt`); `check(` only as
  `check(true)` in `TD/stdlib/stdlib_replacement_tests.kt`. `List.size` occurs only in function bodies, never inside a
  `preconditions`/`postconditions`/`loopInvariants` block, except `TD/verification/user_invariants/exists_list_get_crash.kt`
  whose golden records an error.
- **[REPO]** How a consumer applies it (`README.md`): `./gradlew publishToMavenLocal`, then in the consumer
  `kotlin("jvm") version "2.3.0"`, `id("org.jetbrains.kotlin.formver") version "0.1.0-SNAPSHOT"`, `mavenLocal()` in
  plugin and dependency repositories, and `kotlinDaemonJvmArgs = listOf("-Xss30m", "-XX:MaxMetaspaceSize=1g")`. The
  Gradle sub-plugin adds `formver.annotations` automatically and uses the `-embeddable` plugin artifact. Command line:
  `kotlinc -language-version 2.0 -Xplugin=path-to-plugin.jar`. Plugin id `org.jetbrains.kotlin.formver`. Options
  (`CP/cli/src/org/jetbrains/kotlin/formver/cli/FormalVerificationCommandLineProcessor.kt`): `log_level`, `error_style`,
  `unsupported_feature_behaviour`, `conversion_targets_selection`, `verification_targets_selection`, and three not in
  the README: `check_uniqueness`, `check_locality`, `dump_uniqueness_cfg` (all default `false`,
  `FormalVerificationPluginComponentRegistrar.kt`).
- **[REPO]** Z3 requirement (`README.md`): Z3 **4.8.7** specifically, found through the `Z3_EXE` environment variable or
  `z3` on the PATH; "The Gradle and Kotlin daemons capture `Z3_EXE` at startup".
- **[RUN]** Build. Command (JDK 17, isolated Gradle home, cold cache):
  `./gradlew --no-daemon :formver.compiler-plugin:shadowJar :formver.compiler-plugin:embeddableJar :formver.annotations:jar`
  → `BUILD SUCCESSFUL in 1m 35s`, 28 tasks executed, wall clock 1:36.79, 0 compiler warnings or errors in the log. The
  build worked on JDK 17 although CI uses JDK 21. Outputs: `formver.compiler-plugin-0.1.0-SNAPSHOT.jar` 41.2 MB
  (18,401 entries), `formver.compiler-plugin-embeddable-0.1.0-SNAPSHOT.jar` 41.2 MB, `formver.annotations-0.1.0-SNAPSHOT.jar`
  11.9 KB. The isolated Gradle home was 1.0 GB after this build (1.4 GB after the Kotlin 2.5.0 experiment of Key
  Question 7).
- **[RUN]** The plugin jar bundles Silicon, Scala, logback, guava, jgrapht and the Z3 **Java API wrapper classes**
  (`com/microsoft/z3/*.class`) and a cvc5 text-interface class, but **no native library** (`unzip -l … | grep -E '\.(dylib|so|dll|jnilib)'`
  → empty). So no solver is bundled; the external binary is mandatory.
- **[RUN]** Conversion-only test suite. `docs/developing.md` documents a task that never verifies. Command:
  `./gradlew --no-daemon :formver.compiler-plugin:untilConversion` → `BUILD SUCCESSFUL in 26s`; JUnit XML totals:
  **142 tests, 0 failures, 0 errors, 0 skipped**, 6.3 s of test time. The full `test` task (verification) was not run.
- **[RUN]** Without Z3, production mode fails per function (not once per build):

  ```
  p16_noflag.kt:9:1: error: an internal error has occurred.
  Details: Cannot run prover at location 'z3': not a file.
  Please report this at https://github.com/jesyspa/kotlin
  fun plain(x: Int): Int = x + 1
  [kotlinc exit=1]
  ```
- **[REPO]** In production mode a new verifier object is created for each function:
  `val verifier = SiliconFrontend(emptyList()); verifier.use { it.verify(viperProgram, onFailure) }` inside
  `ViperPoweredDeclarationChecker.check`. Each converted function is a separate Viper program containing its own body
  plus body-less headers for everything it calls.

### Inferences

- The project is an actively developed research prototype (bursts of work, long quiet months, 129 open issues), not a
  product: no published artifact, snapshot version only, one exact solver version required.
- Since one Silicon instance is created per function, compile-time cost is likely dominated by verifier start-up for
  modules with many small functions. **[UNVERIFIED]**: not measurable without a solver.
- The 41 MB plugin jar and the `-Xss30m` daemon setting are adoption costs independent of the language subset.

### Gaps

- Verification time per function, and the pass/fail state of the full `test` task, are unknown (need Z3).
- `detekt` and `apiCheck` were not run. JDK 21 was not tried (JDK 17 sufficed).
- I did not run `publishToMavenLocal` or apply the Gradle plugin in a consumer project: that writes outside the
  scratch directory. The Gradle path is read from the README only.
- GitHub's licence detection reports "Other"; I read only the first lines of `LICENSE.txt` (Apache 2.0 header).

---
## Key Question 2: Supported subset, feature by feature

### Takeaway

What converts faithfully today is a small value-only core: `Int`/`Boolean`/`Char`/`String`, `val`-only classes, nullable
types with smart casts, `if`/`when`/`while` with invariants, direct calls and `@Pure` helper functions. Everything
beyond it is either rejected, crashes the compiler, becomes an opaque call with a type-only contract, or (the dangerous
class) is accepted with different semantics than Kotlin's: `var` field writes, `finally` blocks, `for`-loop invariants,
misplaced spec blocks and omitted default arguments are silently dropped.

### Cited Findings

Common encoding facts used below:

- **[REPO]** (A) Every Kotlin value is a Viper `Ref`; types are terms of a domain `rt` with `isSubtype(typeOf(x), T())`,
  `nullable(t)`, `nullValue()`, `unitValue()`, and boxing functions `intToRef`/`intFromRef` etc. (visible in any
  `full_viper_dump`; `TD/verification/full_viper_dump.fir.diag.txt`). Type parameters become `nullable(anyType())`
  (`core/conversion/ProgramConverter.kt`, type embedding). `buildProgram` passes `adts = emptyList()`: no Viper ADTs are
  generated.
- **[REPO]** (A) Each converted function is a Viper `method` with body; every callee is emitted as a body-less method
  whose `requires`/`ensures` are the only thing the caller knows (a `@Pure` callee is the exception: it becomes a Viper function that keeps its body)
  (`ProgramConverter.embedAnyFunction` → `embedCompleteSignature`).
- **[REPO]** (A) The statement converter has a default case that rejects any FIR node kind it does not handle:
  `visitElement` → "Not yet implemented for …" (`core/conversion/StmtConversionVisitor.kt`). Handled kinds: return,
  block, literals (Int, Boolean, Char, String, null only), string concatenation of literals, `when`, property access,
  `==`/`!=`/`===`, comparisons, function calls, implicit `invoke`, local properties, `while`, `break`/`continue`,
  assignment, smart cast, `&&`/`||`, `this`, `is`/`as`/`as?`, lambdas (as arguments), `try`, elvis, safe call.

#### a. Pure `Int` functions, loops with invariants, the `Int` model, division by zero

- **[RUN]** Probe `p01_int.kt` (all six functions converted, exit 0):

  ```kotlin
  fun abs(x: Int): Int {
      postconditions<Int> { res -> res >= 0 }
      return if (x >= 0) x else -x
  }
  fun div(a: Int, b: Int): Int = a / b
  fun sumTo(n: Int): Int {
      preconditions { n >= 0 }
      postconditions<Int> { res -> res == n * (n + 1) / 2 }
      var sum = 0
      var i = 0
      while (i < n) {
          loopInvariants {
              0 <= i && i <= n
              sum == i * (i + 1) / 2
          }
          i++
          sum += i
      }
      return sum
  }
  fun big(): Int = 2147483647 + 1
  fun callsAbs(y: Int): Int {
      postconditions<Int> { res -> res >= 0 }
      return abs(y)
  }
  ```

  Trimmed output:

  ```
  method abs(x: Ref) returns (v_ret_0: Ref)
    requires isSubtype(typeOf(x), intType())
    ensures isSubtype(typeOf(v_ret_0), intType())
    ensures intFromRef(v_ret_0) >= 0
  { if (intFromRef(x) >= 0) { v_ret_0 := x } else { v_ret_0 := negInt(x)} … }

  method div(a: Ref, b: Ref) returns (v_ret_0: Ref) … { v_ret_0 := divInts(a, b) … }

  method sumTo(n: Ref) returns (v_ret_0: Ref)
    requires isSubtype(typeOf(n), intType())
    requires intFromRef(n) >= 0
    ensures intFromRef(v_ret_0) == intFromRef(n) * (intFromRef(n) + 1) \ 2
  {
    sum := intToRef(0)
    i := intToRef(0)
    label cont
      invariant isSubtype(typeOf(sum), intType())
      invariant isSubtype(typeOf(i), intType())
      invariant isSubtype(typeOf(n), intType())
      invariant 0 <= intFromRef(i) && intFromRef(i) <= intFromRef(n)
      invariant intFromRef(sum) == intFromRef(i) * (intFromRef(i) + 1) \ 2
    anon_1 := ltInts(i, n)
    if (boolFromRef(anon_1)) { anon_0 := i; i := plusInts(anon_0, intToRef(1)); sum := plusInts(sum, i); goto cont }
    label break
    assert 0 <= intFromRef(i) && intFromRef(i) <= intFromRef(n)
    assert intFromRef(sum) == intFromRef(i) * (intFromRef(i) + 1) \ 2
    v_ret_0 := sum
  }

  method big() returns (v_ret_0: Ref) … { v_ret_0 := plusInts(intToRef(2147483647), intToRef(1)) … }

  method abs(x: Ref) returns (ret_2: Ref)            // callee header inside callsAbs' program
    requires isSubtype(typeOf(x), intType())
    ensures isSubtype(typeOf(ret_2), intType())
    ensures intFromRef(ret_2) >= 0
  method callsAbs(y: Ref) returns (v_ret_0: Ref) … ensures intFromRef(v_ret_0) >= 0 { v_ret_0 := abs(y) … }
  ```
- **[RUN]** `Int` is the unbounded mathematical integer; division carries a non-zero obligation. From
  `LOG=full_viper_dump` on `fun div(a: Int, b: Int): Int = a / b`:

  ```
  function divInts(arg_1: Ref, arg_2: Ref): Ref
    requires intFromRef(arg_2) != 0
    ensures isSubtype(typeOf(result), intType())
    ensures intFromRef(result) == intFromRef(arg_1) \ intFromRef(arg_2)
  function plusInts(arg_1: Ref, arg_2: Ref): Ref
    ensures isSubtype(typeOf(result), intType())
    ensures intFromRef(result) == intFromRef(arg_1) + intFromRef(arg_2)
  function remInts(arg_1: Ref, arg_2: Ref): Ref
    requires intFromRef(arg_2) != 0
    ensures intFromRef(result) == intFromRef(arg_1) % intFromRef(arg_2)
  ```
  There is no overflow obligation and no wrap-around: `2147483647 + 1` is `plusInts(intToRef(2147483647), intToRef(1))`.
- **[WEB]** Silicon renders Viper integer division and modulo as SMT-LIB `div` and `mod`
  (`https://raw.githubusercontent.com/viperproject/silicon/master/src/main/scala/decider/TermToSMTLib2Converter.scala`,
  lines `case bop: Div => renderBinaryOp("div", bop)` and `case bop: Mod => renderBinaryOp("mod", bop)`).
- **[REPO]** (A) The built-in operator table (`core/embeddings/callables/FullySpecialKotlinFunction.kt`) covers only
  `Int` (`plus minus times div rem compareTo inc dec unaryMinus unaryPlus`), `Boolean` (`and or xor not`), `Char`
  (`plus minus`), `String.get`/`String.plus`, and the SnaKt spec functions. Nothing for `Long`, `Double`, `UInt`, bit
  operations, `require`, `check`, `assert`.
- **[RUN]** Other numeric types (probes in `p03`, `p09`, `p17`):

  | Kotlin | Result |
  |---|---|
  | `val l = 1L` | `error: formal verification does not support this Kotlin feature: Constant Expression of type Long is not yet implemented.` |
  | `1.0` | same message for `Double` |
  | `a + 1u` (`UInt`) | same message for `UInt` |
  | `fun dadd(a: Double, b: Double) = a + b` | converts; `plus` is an opaque method `ensures isSubtype(typeOf(ret_1), Double())` |
  | `a.toLong()`, `a shl 1` | convert as opaque methods with type-only contracts |
  | `Long` `a + b` inside `postconditions` | `error: an internal error has occurred. Details: PureLinearizer used to convert non-pure ExpEmbedding; operation freshAnonVar is not supported in a pure context.` |
  | `Int.MAX_VALUE` | `error: … Unsupported resolved qualifier FirRegularClassSymbol` |
  | `Integer.MAX_VALUE` (Java field) | `error: an internal error has occurred. Details: Property access symbol FirFieldSymbol java/lang/Integer.MAX_VALUE has unsupported type.` |
- **[RUN]** Recursion and non-termination (`p17`): a recursive `fact` with pre- and postcondition converts to a method
  that calls its own header; `while (true) { }` followed by `return 0` with the contradictory postcondition
  `res == 1 && res == 2` converts without any diagnostic:

  ```
  method spin() returns (v_ret_0: Ref)
    ensures intFromRef(v_ret_0) == 1 && intFromRef(v_ret_0) == 2
  { label cont  anon := boolToRef(true)  if (boolFromRef(anon)) { goto cont }  label break  v_ret_0 := intToRef(0) … }
  ```
- **[REPO]** (B) Termination is only demanded for pure functions that mention themselves in their postcondition:
  `TD/verification/user_invariants/factorial.viper.diag.txt` records the Viper consistency error "Function fact has a
  self-reference in its postcondition and must be proven to be well-founded. Add a "decreases" clause", and SnaKt has
  no `decreases` syntax (`formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Builtins.kt` lists all spec
  functions: `verify`, `implies`, `loopInvariants`, `preconditions`, `postconditions`, `forAll`, `exists`, `old`, `acc`,
  `read`, `write`, `unfold`, `fold`, `triggers`).
- **[RUN]** Loops other than `while` (`p03`, `p17`): `do … while` → `error: … Not yet implemented for FirDoWhileLoopImpl`.
  `for (i in 0..n)` converts, but through opaque `rangeTo`/`iterator`/`hasNext`/`next` methods with type-only
  contracts, so the loop variable is an arbitrary `Int`; and **a `loopInvariants` block inside a `for` body is silently
  dropped**:

  ```kotlin
  fun sumFor(n: Int): Int {
      preconditions { n >= 0 }
      var s = 0
      for (i in 0..n) {
          loopInvariants { s >= 0 }
          s += i
      }
      return s
  }
  ```
  ```
    anon_1 := rangeTo(intToRef(0), n)
    anon_0 := iterator(anon_1)
    label cont
      invariant isSubtype(typeOf(s), intType())
      invariant isSubtype(typeOf(anon_0), IntIterator())
      invariant isSubtype(typeOf(n), intType())          // no "s >= 0"
    anon_2 := hasNext(anon_0)
    if (boolFromRef(anon_2)) { i := next(anon_0); s := plusInts(s, i); goto cont }
  [kotlinc exit=0]
  ```
- **[RUN]** Spec blocks are positional and a misplaced one is silently ignored (`p17`):

  ```kotlin
  fun late(x: Int): Int {
      val y = x + 1
      postconditions<Int> { res -> res > x }   // not the first statement
      return y
  }
  ```
  ```
  method late(x: Ref) returns (v_ret_0: Ref)
    requires isSubtype(typeOf(x), intType())
    ensures isSubtype(typeOf(v_ret_0), intType())        // postcondition is gone, no diagnostic
  { y := plusInts(x, intToRef(1)); v_ret_0 := y … }
  [kotlinc exit=0]
  ```
  **[REPO]** (A) `core/conversion/FormverFirBlock.kt` only looks at the first statement for `preconditions`, the first
  or second for `postconditions`, and the first statement of a `while` body for `loopInvariants`.
- **[RUN]** Specs may call only `@Pure` functions. `postconditions<Int> { res -> isEven(res) }` with `@Pure fun isEven`
  gives `ensures boolFromRef(isEven(v_ret_0))` and a Viper function with body; the same with a non-`@Pure` helper gives
  the internal error "PureLinearizer used to convert non-pure ExpEmbedding …".

#### b. Immutable data: data classes, sealed hierarchies, nullable types, enums, value classes

- **[RUN]** Probe `p02_immutable_ok.kt`. A `val` of the primary constructor becomes a heap-independent Viper
  **function**, and the constructor header states what each getter returns:

  ```kotlin
  data class Point(val x: Int, val y: Int)
  fun mk(a: Int): Point {
      postconditions<Point> { res -> res.x == a }
      return Point(a, 0)
  }
  ```
  ```
  function g_x(this: Ref): Ref
    requires isSubtype(typeOf(this), Point())
    ensures isSubtype(typeOf(result), intType())
  method con(par_x: Ref, par_y: Ref) returns (ret_2: Ref)
    ensures isSubtype(typeOf(ret_2), Point())
    ensures acc(Point_unique(ret_2), write)
    ensures intFromRef(g_x(ret_2)) == intFromRef(par_x)
    ensures intFromRef(g_y(ret_2)) == intFromRef(par_y)
  method mk(a: Ref) returns (v_ret_0: Ref)
    ensures intFromRef(g_x(v_ret_0)) == intFromRef(a)
  { v_ret_0 := con(a, intToRef(0)) … }
  ```
- **[RUN]** Sealed hierarchy with `is` branches, nullable, elvis, safe call, value class (all exit 0):

  ```
  // when (s) { is Circle -> …; is Rect -> …; else -> 0 }
    if (isSubtype(typeOf(anon), Circle())) { v_ret_0 := timesInts(timesInts(g_r(s), g_r(s)), intToRef(3)) }
    elseif (isSubtype(typeOf(anon), Rect())) { v_ret_0 := timesInts(w(s), h(s)) } else { v_ret_0 := intToRef(0)}
  // fun nullable(x: Int?): Int { postconditions<Int> { res -> res >= 0 || x != null }; if (x == null) return 0; return x }
    requires isSubtype(typeOf(x), nullable(intType()))
    ensures intFromRef(v_ret_0) >= 0 || !(x == nullValue())
    { if (x == nullValue()) { v_ret_0 := intToRef(0); goto lbl_ret_0 }  v_ret_0 := x … }
  // x ?: 0          →  if (x != nullValue()) { v_ret_0 := x } else { v_ret_0 := intToRef(0)}
  // p?.x            →  if (p != nullValue()) { v_ret_0 := x(p) } else { v_ret_0 := nullValue()}
  // @JvmInline value class Meters(val v: Int)  →  ordinary class: function g_v, method con … ensures intFromRef(g_v(ret_1)) == intFromRef(par_v)
  ```
- **[RUN]** Exhaustive `when` over a sealed type **without `else`** gets an extra branch that returns `Unit`
  (`p03`, section `sealedExhaustive`): the generated chain ends in `else { v_ret_0 := unitValue()}`. The converter has
  no exhaustiveness knowledge. **[REPO]** (A) `visitWhenExpression`: when branches are exhausted the result is `UnitLit`.
- **[RUN]** `==` on data classes is Viper reference equality; `equals` is never called, even a user override (`p02`, `p05`, `p17`):

  ```
  // fun dataEq(p: Point, q: Point): Boolean = p == q
    v_ret_0 := boolToRef(p == q)
  // data class P(val x: Int); fun eq(): Boolean { postconditions<Boolean> { res -> res }; return P(1) == P(1) }
    anon_0 := con(intToRef(1))
    anon_1 := con(intToRef(1))
    v_ret_0 := boolToRef(anon_0 == anon_1)
  // class Weird(val a: Int) { override fun equals(other: Any?) = true }; x == y  →  boolToRef(x == y)
  ```
  **[REPO]** (A) `visitEqualityOperatorCall` builds `EqCmp` with the comment `//TODO: replace with call to left.equals()`.
  `String == String` is value equality (`boolToRef(stringFromRef(a) == stringFromRef(b))`, `p08`).
- **[RUN]** `copy` with an omitted argument produces a call with the wrong number of arguments:

  ```
  method copy(this: Ref, par_x: Ref, par_y: Ref) returns (ret_1: Ref) … ensures isSubtype(typeOf(ret_1), Point())
  method dataCopy(p: Ref) … { v_ret_0 := copy(p, intToRef(1)) … }        // 2 arguments for 3 parameters
  ```
  The same happens for any default argument (`p05`): `fun withDefault(a: Int, b: Int = 2)` called as `withDefault(1)`
  gives `v_ret_0 := withDefault(intToRef(1))` against `method withDefault(a: Ref, b: Ref)`. Named arguments are also
  passed in written order, not parameter order: `sub(b = 1, a = 5)` → `sub(intToRef(1), intToRef(5))`.
  **[WEB]** Issue #236 (`https://api.github.com/repos/JetBrains/SnaKt/issues/236`, closed 2026-08-17) describes exactly
  this: "Silicon left the third formal unbound rather than rejecting the call, leaving verification state inconsistent,
  so `verify(false)` after the call succeeded vacuously", and names PR #234 as the fix; `https://api.github.com/repos/JetBrains/SnaKt/pulls/234`
  shows that PR was **closed without merge** (`merged=false`, 2026-08-29), and `resolvedArgumentMapping` is not used
  anywhere in `core/` at this commit (**[RUN]** grep).
- **[RUN]** Rejected or crashing constructs in this area:

  | Kotlin | Result |
  |---|---|
  | `val (a, b) = p` | `error: formal verification does not support this Kotlin feature: Not yet implemented for FirComponentCall (a)` |
  | `data object Empty` used as a `when` branch | `error: … Unsupported resolved qualifier FirRegularClassSymbol` |
  | a file that merely **declares** `enum class Color { RED, GREEN }` (with `all_targets`, or with the default selection plus one `@AlwaysVerify fun f(c: Color)`) | `error: an internal error has occurred. Details: Properties dispatch receiver is not a regular class`, reported at the enum declaration; no function in the file gets a Viper dump |
  | `x!!` | `error: … Not yet implemented for FirCheckNotNullCallImpl (x!!)` |
  | `"x=$x"` | `error: an internal error has occurred. Details: FirPropertyAccessExpressionImpl is not supported as an element of string concatenation.` |
- **[RUN]** Properties that are not plain primary-constructor `val`s lose their value (`p04`, `p05`):

  ```
  // class G(val a: Int) { val twice: Int get() = a * 2 }  — custom getter: opaque method, getter body unused
  method twice(this: Ref) returns (ret_1: Ref)
    requires isSubtype(typeOf(this), anyType())
    ensures isSubtype(typeOf(ret_1), nullable(anyType()))
  // class WithBody(a: Int) { val b: Int = a + 1 }  — constructor says nothing about b
  method con(a: Ref) returns (ret_2: Ref) … ensures acc(WithBody_unique(ret_2), write)
  // class Pos(val v: Int) { init { require(v > 0) } }  — init block contributes nothing; g_v(p) is only typed
  // open class OV { open val p: Int = 1 } / interface HasId { val id: Int }  — each read is a fresh opaque call:
    anon_1 := p(o)  …  anon_3 := p(o)  …  v_ret_0 := boolToRef(intFromRef(anon_0) == intFromRef(anon_2))
  ```
  **[REPO]** (A) Property embedding rules in `ProgramConverter`: final `val` without custom getter → pure function;
  final `var` or `@Manual` → backing field; open, custom-getter or extension property → impure method with an
  `any → nullable any` signature.
- **[RUN]** `as` is an unchecked assumption: `(s as Sq).s` → `inhale isSubtype(typeOf(par_s), Sq())` then `g_s(par_s)`;
  no obligation that the cast succeeds.

#### c. Local mutation

- **[RUN]** Local `val`/`var`, reassignment, `if`/`else`, `while (true)` with `break`/`continue`, labelled `break@outer`
  all convert to assignments and `goto`s (sections `localValVar`, `breakContinue`, `labeledBreak`; exit 0). Local
  variables are plain Viper locals; no permissions are involved.
- **[RUN]** A `var` captured and assigned inside a lambda passed to a source-visible inline function is handled by
  inlining (`p06`, `capturedVar`): `var x = 0; runIt { x = 1 }; return x` → `x := intToRef(0); x := intToRef(1); … v_ret_0 := x`.
- **[RUN]** Local functions are rejected: `error: … Not yet implemented for FirSimpleFunctionImpl (fun helper(x: Int): Int = x + 1)`.

#### d. Read-only collections (`List<Int>`)

- **[REPO]** (A) Lists are modelled as heap objects with one ghost field `size`; hard-coded contracts exist for
  `get` (index ≥ 0 and `< size`), `subList`, `emptyList`, `isEmpty`, `MutableList.add`
  (`core/conversion/StdLibConverter.kt`, lists `StdLibPrecondition.all` / `StdLibPostcondition.all`), matched by
  function name plus the receiver inheriting from `Collection`/`List`/`MutableList`. Element values are not modelled.
- **[RUN]** `l[i]` and list parameters (`p03`, `listGetNoPre`):

  ```
  method get(this: Ref, index: Ref) returns (ret_1: Ref)
    requires isSubtype(typeOf(this), List())
    requires acc(this.size, write)
    requires intFromRef(this.size) >= 0
    requires isSubtype(typeOf(index), intType())
    requires intFromRef(index) >= 0
    requires intFromRef(this.size) > intFromRef(index)
    ensures acc(this.size, write)
    ensures intFromRef(this.size) >= 0
    ensures isSubtype(typeOf(ret_1), intType())
    ensures intFromRef(this.size) == old(intFromRef(this.size))
  method listGetNoPre(l: Ref, i: Ref) returns (v_ret_0: Ref)
    requires isSubtype(typeOf(l), List())
    requires acc(l.size, write)
    requires intFromRef(l.size) >= 0
    …
  { v_ret_0 := get(l, i) … }
  ```
  Every list parameter demands **full write permission** to its `size` field, for read-only `List` too.
- **[RUN]** `l.size` cannot be mentioned in any spec block. All three of the following fail with
  `error: an internal error has occurred. Details: PureLinearizer used to convert non-pure ExpEmbedding; operation freshAnonVar is not supported in a pure context. Embedding debug view: (InhaleInvariants(Var(par$l).Field(p$size), type = Int), Int(0))`:

  ```kotlin
  fun listSizeGet(l: List<Int>): Int { preconditions { l.size > 0 }; return l[0] }
  fun sum(l: List<Int>): Int { var s = 0; var i = 0
      while (i < l.size) { loopInvariants { 0 <= i && i <= l.size }; s += l[i]; i++ }; return s }
  fun addOne(l: MutableList<Int>) { postconditions<Unit> { l.size == old(l.size) + 1 }; l.add(1) }
  ```
- **[RUN]** Quantifying over list elements is rejected:
  `forAll<Int> { j -> (0 <= j && j < n) implies (l[j] >= 0) }` →
  `error: forAll body contains impure expressions; method calls are not supported in quantifier bodies` plus
  `error: function 'allNonNeg' was not verified because of errors in its declaration`.
  **[REPO]** (B) Same recorded in `TD/verification/user_invariants/exists_list_get_crash.fir.diag.txt`. The repository's
  quantifier tests range over `Int` and over `String` indexing only (`TD/verification/user_invariants/simple_forall.kt`).
- **[REPO]** (B) How the repository's own list tests establish bounds: by runtime guards in the body, never by
  contracts, e.g. `TD/stdlib/list/binary_search.kt`: `if (left > right || left < 0 || right >= arr.size) { return false }`.
  Recorded verifier results exist for the failing variants (`TD/expensive_verification/algorithms/binary_search.viper.diag.txt`:
  "possible index out of bound" and invalid `subList` range warnings).
- **[RUN]** Other collection operations:

  | Kotlin | Result |
  |---|---|
  | `listOf(1, 2, 3)` | ``error: an internal error has occurred. Details: Vararg arguments are currently supported for `verify` function only.`` |
  | `emptyList<Int>()` | converts; `ensures intFromRef(ret_1.size) == 0` |
  | `l.isEmpty()` | converts with size postconditions |
  | `for (x in l)` | converts through opaque `iterator`/`hasNext`/`next` (no relation to `size` or elements) |
  | `l.first()`, `x in l`, `l.sum()`, `Map.get` | opaque methods, type-only contracts |
  | `IntArray`: `a.size`, `a[0]` | `size` is a pure function; `get` is opaque **without** a bounds precondition |
  | `val l = mutableListOf<Int>(); l.add(1); l[0]` | converts; `add` ensures `size == old(size) + 1`, `get` requires the bounds |
  | `java.util.ArrayList<Int>()` then `add`, `size` | converts with the same `size` contracts (matched through the `MutableList` supertype) |
- **[RUN]** Passing the same list twice (`p10`, `sameListTwice`): the callee header requires `acc(a.size, write)` **and**
  `acc(b.size, write)`, and the call is `twoLists(a, a)`. In Viper's permission model two full permissions to one
  location cannot be held together.

#### e. Classes with `var` properties, with and without `@Unique`/`@Borrowed`; aliasing; `old()`

- **[REPO]** (A) Default policy for `var` fields: reads are replaced by a fresh arbitrary value and writes are not
  emitted. `core/linearization/Linearizer.kt` `addFieldAccessStoringIn`: for `AccessPolicy.BY_RECEIVER_UNIQUENESS`
  (unless the access is `@Manual`) it stores `havoc(field.type)`, with the comment "TODO: Handling a unique field on a
  shared receiver must be added here."; `core/linearization/LinearizationVisitor.kt` `visitFieldModification`: under the
  same policy only the receiver and the new value are evaluated; a `Stmt.FieldAssign` is emitted only otherwise.
- **[RUN]** Probe `p04_heap.kt`, class `Counter(var n: Int)`, shared (un-annotated) parameter:

  ```kotlin
  fun readTwice(c: Counter): Boolean { postconditions<Boolean> { res -> res }; val a = c.n; val b = c.n; return a == b }
  fun writeRead(c: Counter): Int { postconditions<Int> { res -> res == 5 }; c.n = 5; return c.n }
  ```
  ```
  // readTwice
    a := havoc(intType())
    b := havoc(intType())
    v_ret_0 := boolToRef(intFromRef(a) == intFromRef(b))
  // writeRead — the assignment c.n = 5 is absent
    v_ret_0 := havoc(intType())
  ```
- **[RUN]** With `@Unique @Borrowed` on the parameter the contract gains a class predicate, but the body is still empty
  (probe `p20_pred.kt`, `LOG=short_viper_dump_with_predicates`):

  ```kotlin
  class Counter(var n: Int, val k: Int, val inner: Inner)
  fun incUnique(@Unique @Borrowed c: Counter) {
      postconditions<Unit> { c.n == old(c.n) }     // deliberately WRONG: the body increments
      c.n = c.n + 1
  }
  ```
  ```
  predicate Counter_unique(this: Ref) {
    isSubtype(typeOf(this), Counter()) && acc(this.n, write) && isSubtype(typeOf(this.n), intType())
  }
  method incUnique(c: Ref) returns (v_ret_0: Ref)
    requires isSubtype(typeOf(c), Counter())
    requires acc(Counter_unique(c), write)
    ensures acc(Counter_unique(c), write)
    ensures intFromRef((unfolding acc(Counter_unique(c), write) in c.n)) ==
      old(intFromRef((unfolding acc(Counter_unique(c), write) in c.n)))
  {
    label lbl_ret_0
    inhale isSubtype(typeOf(v_ret_0), unitType())
  }
  [kotlinc exit=0]
  ```
  The correct spec `c.n == old(c.n) + 1` produces the same empty body (`p04`, `varUniqueParam`). The same holds for a
  local object (`val c = Counter(1); c.n = 3; return c.n` → `c := con(intToRef(1)); v_ret_0 := havoc(intType())`), for
  `@Unique` locals, for write-then-read on a unique parameter, and for member functions (`class Acc(var total: Int) { fun add(x: Int) { postconditions<Unit> { total == old(total) + x }; total += x } }`
  → empty body).
- **[RUN]** A precondition over a `var` field of a **shared** parameter refers to a predicate the method never holds:
  `preconditions { c.n == 1 }` → `requires intFromRef((unfolding acc(Counter_unique(c), write) in c.n)) == 1` with no
  `requires acc(Counter_unique(c), write)`.
- **[RUN]** Aliasing (`p04`): `fun alias(a: Counter, b: Counter): Int { postconditions<Int> { res -> res == 1 }; a.n = 1; b.n = 2; return a.n }`
  → body is only `v_ret_0 := havoc(intType())`; with `@Unique @Borrowed` on both parameters the body is identical and
  the contract requires both `acc(Counter_unique(a), write)` and `acc(Counter_unique(b), write)`.
- **[RUN]** Framing through predicates (`p14`, `frameUnrelated`): calling `touch(a)` (which requires and returns
  `Counter_unique(a)`) inside a function that also holds `Counter_unique(b)` leaves the postcondition
  `b.n == old(b.n)` expressed purely over `Counter_unique(b)`, which the call does not touch.
- **[RUN]** `@Manual` is the only mode in which field reads and writes are real (`p04`):

  ```kotlin
  @Manual class MCounter(var n: Int)
  fun aliasManual(a: MCounter, b: MCounter): Int {
      preconditions { acc(a.n, write()) && acc(b.n, write()) }
      postconditions<Int> { res -> res == 1 }
      a.n = 1
      b.n = 2
      return a.n
  }
  ```
  ```
    requires acc(a.n, write) && acc(b.n, write)
    ensures intFromRef(v_ret_0) == 1
  { a.n := intToRef(1)  b.n := intToRef(2)  v_ret_0 := a.n … }
  ```
  But a field read inside a postcondition of a `@Manual` class is still wrapped in the class predicate
  (`incManual`: `ensures acc(c.n, write) && intFromRef((unfolding acc(MCounter_unique(c), write) in c.n)) == old(…) + 1`).
  **[REPO]** (B) The repository's working examples use explicit `unfold(UniquePred(p))` / `fold(UniquePred(p))`
  statements (`TD/verification/manualFolding.kt`); `TD/verification/classes/manual_permissions.kt` carries the comment
  "Manual fold+unfold is not implemented yet" and its `.viper.diag.txt` records "insufficient permission" warnings.
- **[REPO]** (B) `old()`: `TD/verification/old.kt` proves `c.field == 43` after `inc(c)` only because `inc` is annotated
  `@NeverConvert`, with the comment "TODO: Remove the @NeverConvert once we have uniqueness information." Its
  postcondition `c.field == old(c.field) + 1` is taken on trust (see Key Question 4). No test proves a functional
  property of a `var` field against a converted mutating body outside `@Manual` code.
- **[RUN]** There are **two unconnected uniqueness mechanisms**, keyed on different annotation positions:
  1. The converter reads **parameter-position** annotations (`@Unique @Borrowed c: Counter`) and adds
     `acc(Counter_unique(c), write)` to the contract (outputs above).
  2. The opt-in checker (`-P plugin:org.jetbrains.kotlin.formver:check_uniqueness=true`) reads **type-position**
     annotations (`c: @Unique Counter`), as all tests in `TD/uniqueness_checker/` do. Probe `p15_uniqtype.kt`:

     ```kotlin
     fun consume(c: @Unique Counter) {}
     fun useAfterMove(c: @Unique Counter): Int { consume(c); return c.n }   // error: invalid access to moved reference.
     fun leak(c: Counter) { consume2(c) }                                   // error: argument uniqueness mismatch: expected 'unique', actual 'shared'.
     fun store(h: Holder, c: @Borrowed Counter) { h.c = c }                 // error: assignment locality mismatch: expected 'global', actual 'local'.
     ```
     With type-position annotations the generated Viper contract contains **no** predicate
     (`method inc(c: Ref) … requires isSubtype(typeOf(c), Counter())` only). With parameter-position annotations the
     checker reports nothing: the first two mistakes written as `@Unique c: Counter` compile with exit 0 under
     `check_uniqueness=true` (`p14`, sections `consumeUnique`, `passSharedToUnique`).
- **[RUN]** `class UCounter(@Unique var n: Int)` triggers Kotlin's warning that the annotation "is currently applied
  to the value parameter only" (KT-73255) under plain kotlinc 2.3.0; the repository's tests set the language feature
  `+PropertyParamAnnotationDefaultTargetMode` (`CP/test-fixtures/…/runners/PluginPrototypeTests.kt`), which a consumer
  would also need (`-Xannotation-default-target=param-property`).

#### f. Interfaces, open classes, dynamic dispatch, contracts on interface methods, overriding

- **[RUN]** Probe `p05_oo.kt`. A call through an interface or open class is a call to a body-less method typed on the
  **static** receiver type, with whatever contract that declaration carries:

  ```kotlin
  interface Shape { fun area(): Int }
  open class Animal { open fun legs(): Int = 4 }
  class Bird : Animal() { override fun legs(): Int = 2 }
  fun legsOf(a: Animal): Int { postconditions<Int> { res -> res == 4 }; return a.legs() }
  ```
  ```
  method legs(this: Ref) returns (ret_2: Ref)
    requires isSubtype(typeOf(this), Animal())
    ensures isSubtype(typeOf(ret_2), intType())          // body of Animal.legs is NOT used
  method legsOf(a: Ref) … ensures intFromRef(v_ret_0) == 4 { v_ret_0 := legs(a) … }
  ```
  The same opacity applies to a call on a **final** class: `fun sqArea(q: Sq): Int { postconditions<Int> { res -> res == q.s * q.s }; return q.area() }`
  sees `method area(this: Ref) … ensures isSubtype(typeOf(ret_2), intType())` only. Nothing is inlined or unfolded
  automatically; every callee needs its own postcondition.
- **[RUN]** A spec on an interface method with a default body is used by callers, and an override is converted as an
  independent method that neither inherits nor is checked against it:

  ```kotlin
  interface Pos {
      fun value(): Int {
          postconditions<Int> { res -> res > 0 }
          return 1
      }
  }
  class Bad : Pos { override fun value(): Int = -1 }
  fun usePos(p: Pos): Int {
      postconditions<Int> { res -> res > 0 }
      return p.value()
  }
  ```
  ```
  method value(this: Ref) returns (v_ret_0: Ref)          // Pos.value
    requires isSubtype(typeOf(this), Pos())
    ensures intFromRef(v_ret_0) > 0
  { v_ret_0 := intToRef(1) … }
  method value(this: Ref) returns (v_ret_0: Ref)          // Bad.value: no inherited postcondition
    requires isSubtype(typeOf(this), Bad())
    ensures isSubtype(typeOf(v_ret_0), intType())
  { v_ret_0 := intToRef(-1) … }
  method usePos(p: Ref) … ensures intFromRef(v_ret_0) > 0 { v_ret_0 := value(p) … }
  method value(this: Ref) returns (ret_2: Ref)            // header seen by usePos
    requires isSubtype(typeOf(this), Pos())
    ensures intFromRef(ret_2) > 0
  [kotlinc exit=0]
  ```
- **[RUN]** An abstract method cannot carry a spec at all (spec blocks live in bodies): `abstract fun f(x: Int): Int`
  is seen by callers as `method f(this: Ref, x: Ref) … ensures isSubtype(typeOf(ret_2), intType())`.
  **[REPO]** (A) `ProgramConverter.embedFormverContract` returns an empty contract when `declaration !is FirSimpleFunction || body == null`.
- **[RUN]** Other object-oriented constructs:

  | Kotlin | Result |
  |---|---|
  | `if (s is Sq) s.s else 0` | converts (`isSubtype` test, smart cast is a no-op) |
  | `s.toString()`, `s.hashCode()` | opaque methods, type-only contracts |
  | secondary constructor `Two(1)` | callee `con(par_a)` with no postcondition about either property |
  | inner class `o.In().get()` | converts; constructor takes the outer instance |
  | operator overload `a + b` on a user class | opaque call to `plus` |
  | `object : Shape { … }` | **compiler crash**, exit 2: `kotlin.NotImplementedError: The embedding for type <anonymous> is not yet implemented.` |
  | `WithComp.make()` (companion), `Util.one()` (object) | `error: … Unsupported resolved qualifier FirRegularClassSymbol` |
  | `fun va(vararg xs: Int)`; `va(1, 2)` | ``error: an internal error has occurred. Details: Vararg arguments are currently supported for `verify` function only.`` |

#### g. Higher-order functions and lambdas

- **[RUN]** Probe `p06_hof.kt`. A **source-visible `inline`** function called with a lambda literal is inlined into the
  caller, so properties flow through it:

  ```kotlin
  inline fun twice(f: (Int) -> Int, x: Int): Int = f(f(x))
  fun useTwice(a: Int): Int { postconditions<Int> { res -> res == a + 2 }; return twice({ it + 1 }, a) }
  ```
  ```
    v_ret_5 := plusInts(a, intToRef(1))
    anon := v_ret_5
    v_ret_6 := plusInts(anon, intToRef(1))
    v_ret_4 := v_ret_6
    v_ret_0 := v_ret_4
  ```
- **[RUN]** A lambda passed to a **non-inline** function crashes the compiler (exit 2, stack trace):

  ```kotlin
  fun apply1(f: (Int) -> Int, x: Int): Int = f(x)
  fun useApply(a: Int): Int = apply1({ it + 1 }, a)
  ```
  ```
  exception: org.jetbrains.kotlin.util.FileAnalysisException: While analysing …/userNonInline.kt:4:1:
  kotlin.NotImplementedError: An operation is not implemented: create new function object with counter, duplicable (requires toViper restructuring)
  [kotlinc exit=2]
  ```
  **[REPO]** (A) `core/linearization/LinearizationVisitor.kt` line 629: `TODO("create new function object with counter, duplicable (requires toViper restructuring)")`.
  `TODO()` throws a `java.lang.Error`; the checker catches only `Exception` subclasses, so the compiler dies.
- **[RUN]** **Every standard-library scope and collection function hits the same crash**, because inline functions
  loaded from a compiled jar have no FIR body and are therefore treated as non-inline. Exit 2 with the message above
  for each of: `a?.let { it + 1 }`, `a.run { this + 1 }`, `a.also { println(it) }`, `Cfg(0).apply { n = 1 }`,
  `with(a) { this + 1 }`, `l.map { it + 1 }`, `l.filter { it > 0 }`, `l.fold(0) { acc, x -> acc + x }`,
  `l.forEach { s += it }`, `repeat(n) { s += 1 }`, and `require(x >= 0) { "must be non-negative" }`.
  **[REPO]** (A) `core/FirUtils.kt`: `shouldBeInlined = isInline && fir.body != null`.
- **[REPO]** (B) The test suite works around this by compiling source re-declarations of the scope functions into each
  test that asks for them: directive `REPLACE_STDLIB_EXTENSIONS` appends `CP/testData/stdlibReplacements.kt`
  (`@NeverConvert inline fun <T, R> T.let(block: (T) -> R): R = block(this)`, likewise `run`, `also`, `apply`, `with`,
  `repeat`, and an empty-bodied `check`); `docs/developing.md`: "substitutes stdlib functions such as `run` with
  versions whose bodies the plugin can see".
- **[RUN]** The same workaround works for a user (probe `p18_shadow.kt`): declaring
  `@NeverConvert inline fun <T, R> T.let(block: (T) -> R): R = block(this)` in the module makes `a?.let { it + 1 } ?: 0`
  convert, fully inlined (`v_ret_5 := plusInts(anon_0, intToRef(1))`), exit 0.
- **[RUN]** Inside a non-inline higher-order function, calling the function parameter yields an unconstrained value:
  `fun apply2(f: (Int) -> Int, x: Int): Int { postconditions<Int> { res -> res == x }; return f(x) }` →
  `var anon: Ref; inhale isSubtype(typeOf(anon), intType()); v_ret_0 := anon`.
- **[RUN]** Remaining cases: a lambda stored in a local (`val f = { x: Int -> x + 1 }; f(a)`) and a lambda returned from
  a function → `error: an internal error has occurred. Details: No message provided`; `l.map(::inc)` →
  `error: … Function references are not supported (::inc)`; `l.sum()` → opaque method `sum`, type-only contract.

#### h. Exceptions: `throw`, `require`, `check`, `try`/`catch`, `!!`

- **[RUN]** Probe `p07_exc.kt`. `throw` is rejected:
  `error: formal verification does not support this Kotlin feature: Throw expressions are not supported.` (so is any
  function whose body is a `throw`, including `fun fail(): Nothing { throw … }`). `x!!` is rejected (see b).
- **[RUN]** `require(cond)` and `check(cond)` are **assumptions, not obligations and not preconditions**. They are
  opaque library calls whose Kotlin `contract { returns() implies value }` becomes a postcondition:

  ```kotlin
  fun req(x: Int): Int {
      postconditions<Int> { res -> res >= 0 }
      require(x >= 0)
      return x
  }
  ```
  ```
  method req(x: Ref) returns (v_ret_0: Ref)
    requires isSubtype(typeOf(x), intType())               // no "x >= 0" precondition for callers
    ensures intFromRef(v_ret_0) >= 0
  { anon := require(geInts(x, intToRef(0)))  v_ret_0 := x … }
  method require(value: Ref) returns (ret_2: Ref)
    requires isSubtype(typeOf(value), boolType())
    ensures isSubtype(typeOf(ret_2), unitType())
    ensures true ==> boolFromRef(value)
  ```
  `check(x >= 0)` gives the identical shape; `requireNotNull(x)` gives `ensures true ==> value != nullValue()`.
  `assert(x >= 0)` has no Kotlin contract and becomes an opaque `f_assert` with a type-only contract: neither checked
  nor assumed. The static-assertion primitive is SnaKt's own `verify(…)`: `verify(x == x, x + 0 == x)` →
  `assert intFromRef(x) == intFromRef(x)` / `assert intFromRef(x) + 0 == intFromRef(x)`.
- **[RUN]** Any callee with return type `Nothing` gets the postcondition `false`:

  ```
  // fun err(x: Int): Int = if (x >= 0) x else error("neg")
  method error(message: Ref) returns (ret_1: Ref)
    requires isSubtype(typeOf(message), anyType())
    ensures false
    ensures isSubtype(typeOf(ret_1), nothingType())
  ```
  The same for `TODO()` and for a user function `fun failing(): Nothing = TODO()`.
- **[RUN]** `try`/`catch` (probe `p19_try.kt`): the only exceptional edges are one nondeterministic jump **before** the
  whole `try` body and one **after** it; nothing between statements, and the `finally` block is not converted.

  ```kotlin
  fun partial(x: Int): Int {
      postconditions<Int> { res -> res == 0 || res == 2 }
      var a = 0
      try { a = 1; mayThrow(x); a = 2 } catch (e: Exception) { }
      return a
  }
  fun withFinally(x: Int): Int {
      postconditions<Int> { res -> res == x }
      var r = 0
      try { r = x } finally { r = r + 1 }
      return r
  }
  ```
  ```
  method partial(x: Ref) … ensures intFromRef(v_ret_0) == 0 || intFromRef(v_ret_0) == 2
  {
    a := intToRef(0)
    if (boolFromRef(anon_0)) { goto catch }
    a := intToRef(1)
    anon_1 := mayThrow(x)
    a := intToRef(2)
    if (boolFromRef(anon_2)) { goto catch }
    goto tryExit
    label catch
    goto tryExit
    label tryExit
    v_ret_0 := a
  }
  method withFinally(x: Ref) … ensures intFromRef(v_ret_0) == intFromRef(x)
  {
    l0_r := intToRef(0)
    l0_r := x
    goto tryExit
    label tryExit
    v_ret_0 := l0_r                                   // "r = r + 1" from finally is absent
  }
  [kotlinc exit=0]
  ```
  **[REPO]** (A) `StmtConversionVisitor.visitTryExpression` builds `jumps + body + jumps` and the catch blocks and never
  reads `tryExpression.finallyBlock`; the caught exception variable is declared uninitialised ("The value is the thrown
  exception, which we do not know"). **[REPO]** (B) `TD/verification/negative/try_catch.viper.diag.txt` records a failing
  precondition that stems from that uninitialised variable.
- **[RUN]** `try` used as an expression loses its value: `return try { x / x } catch (e: ArithmeticException) { 0 }`
  ends in `v_ret_0 := anon_0` where `anon_0` is never assigned, and no `divInts` call (hence no division-by-zero
  obligation) is emitted.

#### i. Calls into the Kotlin standard library and into Java

- **[RUN]** Probe `p08_lib.kt`. A library or Java function is a body-less method whose contract is the parameter and
  return types, nothing else:

  ```kotlin
  fun jabs(x: Int): Int { postconditions<Int> { res -> res >= 0 }; return java.lang.Math.abs(x) }
  ```
  ```
  method abs(p0: Ref) returns (ret_2: Ref)
    requires isSubtype(typeOf(p0), intType())
    ensures isSubtype(typeOf(ret_2), intType())
  method jabs(x: Ref) … ensures intFromRef(v_ret_0) >= 0 { v_ret_0 := abs(unitValue(), x) … }
  ```
  Note the emitted call passes **two** arguments (`unitValue()` for the static receiver) to a one-parameter header; the
  same shape appears for `Integer.parseInt(s)` and `System.currentTimeMillis()`.
- **[RUN]** Further library calls: `maxOf(a, b)`, `kotlin.math.abs(x)`, `x.coerceAtLeast(0)`, `println(x)`,
  `Pair(a, 1).first`, `(a to 1).first`, `StringBuilder().append("a")` all convert as opaque calls (exit 0). Java
  platform types appear as nullable (`parseInt(p0)` requires `nullable(stringType())`; `append` returns
  `nullable(StringBuilder())`). `sb.length` on a Java class is an opaque method returning `nullable(anyType())`.
  `Pair` getters are pure functions returning `nullable(anyType())`, but the library constructor has no
  postcondition linking them to the arguments.
- **[RUN]** Kotlin contracts of library functions are imported: `s.isNullOrEmpty()` →
  `ensures boolFromRef(ret_2) == false ==> v_this_extension != nullValue()`.
  **[REPO]** (A) `core/conversion/ContractDescriptionConversionVisitor.kt` converts `returns(...) implies …` effects;
  `callsInPlace` becomes `true`.
- **[REPO]** (A) Special cases are two hard-coded tables inside the plugin: operators in
  `core/embeddings/callables/FullySpecialKotlinFunction.kt`, collection contracts in `core/conversion/StdLibConverter.kt`,
  plus special properties `String.length` and `Collection.size`. There is no option, annotation or file format through
  which a user can add an entry.

#### j. Generics, extension functions, `object` with state, top-level `var`, `lateinit`, `suspend`

- **[RUN]** Probe `p09_misc.kt`:

  | Kotlin | Result |
  |---|---|
  | `fun <T> id(x: T): T { postconditions<T> { res -> res == x }; return x }` | converts; `T` is `nullable(anyType())`; `ensures v_ret_0 == x` |
  | `class Wrap<T>(val v: T)`; `w.v` with `w: Wrap<Int>` | `v_ret_0 := g_v(w); inhale isSubtype(typeOf(v_ret_0), intType())` (the element type is **assumed**) |
  | `fun <T : Comparable<T>> mx(a: T, b: T)` | converts; `compareTo` opaque |
  | extension function `fun Int.double(): Int` with a postcondition over `this` | converts; callers see `ensures intFromRef(ret_2) == intFromRef(this) * 2` |
  | extension property `val Int.half: Int get() = this / 2` | opaque method, getter body unused |
  | `object Registry { var count = 0 }`; `Registry.count = Registry.count + 1` | `error: … Unsupported resolved qualifier FirRegularClassSymbol` |
  | `object Util { fun one() = 1 }`; `Util.one()` | same error |
  | top-level `var global`, top-level `val K = 42`, `const val C = 42` (read or write) | `error: an internal error has occurred. Details: Property global not found in scope.` (same for `K`, `C`) |
  | `class Late { lateinit var s: String }`; `l.s.length` | converts; `anon := havoc(stringType())` (no initialisation check) |
  | `suspend fun susp(x: Int): Int = x + 1`; suspend calling suspend | converts exactly like a non-suspend function |
  | `tailrec`, type alias, `when (x) { in 0..9 -> …; 10 -> …; else -> … }` | convert (`in 0..9` through opaque `rangeTo`/`contains`) |
  | `context(k: Int) fun withCtx(a: Int)` | `error: an internal error has occurred. Details: Parameter k not found in scope.` |

### Inferences

- The faithful fragment is "values only": integers, booleans, strings, immutable objects seen through pure getter
  functions, and local variables. It needs no permission reasoning, which is why it works with zero annotations.
- The moment the heap matters (`var` fields, collections, objects with identity), the converter falls back to "forget
  everything" (havoc on read, drop on write). For reads this is a safe over-approximation. Dropping writes is **not**
  safe once a spec can talk about the field through `unfolding … in c.f`: the Viper method `incUnique` above has an
  empty body and a postcondition that says the field is unchanged, so by Viper's semantics it holds, while the Kotlin
  body increments the field. **[UNVERIFIED]** by a solver run.
- Several behaviours accept Kotlin code but model something else. Reading the Viper text, each of the following
  wrong claims would be accepted (**[UNVERIFIED]** without a solver):
  `withFinally` returning `x` (Kotlin returns `x + 1`); `partial` returning only 0 or 2 (Kotlin can return 1);
  `2147483647 + 1 > 0` (Kotlin gives a negative number); any claim after a call that omits a default argument
  (per issue #236); a `Bad : Pos` instance passed to `usePos` although `Bad.value()` returns -1.
- Division: Kotlin truncates toward zero (`-7 / 2 == -3`, `-7 % 2 == -1`), SMT-LIB `div`/`mod` are Euclidean
  (`-4` and `1`). Because `divInts`/`remInts` are specified with Viper's `\` and `%`, which Silicon maps to `div`/`mod`,
  results for negative operands probably differ from Kotlin's. **[UNVERIFIED]**: I read the Silicon mapping but did not
  run it.
- `require`/`check` acting as assumptions is consistent with partial correctness ("if the function returns normally")
  but means SnaKt gives no help in proving that a `require` cannot fail, and a `require` in a callee creates no
  obligation for callers. Only `preconditions { }` does.
- Failure modes for unsupported code come in four grades: a clean `UNSUPPORTED_FEATURE` error; an "internal error"
  error; a compiler crash (exit 2) from uncaught `NotImplementedError`; and silent acceptance with weaker or different
  meaning. The fourth grade is the one a restricted subset has to rule out by other means (a linter), because the
  plugin gives no signal.

### Gaps

- No verifier verdict exists for any probe. In particular not confirmed: that the faithful fragment's examples
  (`abs`, `sumTo`, `mk`, `nullable`, `useTwice`) actually verify; that exhaustive `when` without `else` causes a spurious
  failure; that `twoLists(a, a)` is rejected for insufficient permission; that `P(1) == P(1)` is unprovable either way.
- Enum failure: the cause ("Properties dispatch receiver is not a regular class") was not traced in the source; my
  guess that the synthesized `entries` property is the trigger is **[UNVERIFIED]**.
- Not probed: interface delegation (`by`), property delegates other than `lazy`, nested/local classes, `Sequence`,
  `Map`/`Set` beyond one opaque call, string functions beyond `length`/`get`/`+`, coroutine builders, Java fields and
  Java generics, platform-type nullability obligations.
- The emitted call `abs(unitValue(), x)` against a one-parameter header looks like the arity problem of issue #236
  for Java static methods; whether Silicon rejects it or silently accepts it is unknown.

---

## Key Question 3: "Verified core plus unverified shell" as the encoding actually behaves

### Takeaway

The encoding is modular in one direction only: a verified function knows nothing about an unspecified callee except
its types, but nothing protects a verified function from its unverified callers, because preconditions are checked
only inside functions that are themselves converted and spec blocks leave no runtime trace. Across module boundaries
SnaKt specs disappear entirely (only Kotlin `contract { }` effects survive), and by default a function that has only
SnaKt spec blocks is not even selected for conversion.

### Cited Findings

**(i) What a verified function assumes about a callee with no spec**

- **[RUN]** Probe `p10_trust.kt`, section `unspecCallee`. The callee is a body-less method with type-only contract; two
  calls with equal arguments are unrelated; no purity or determinism is assumed:

  ```kotlin
  class Box(val v: Int)
  fun opaque(b: Box, n: Int): Int = b.v + n
  fun callsOpaque(b: Box): Boolean {
      postconditions<Boolean> { res -> res }
      val x = opaque(b, 1)
      val y = opaque(b, 1)
      return x == y
  }
  ```
  ```
  method opaque(b: Ref, n: Ref) returns (ret_2: Ref)
    requires isSubtype(typeOf(b), Box())
    requires isSubtype(typeOf(n), intType())
    ensures isSubtype(typeOf(ret_2), intType())
  method callsOpaque(b: Ref) … ensures boolFromRef(v_ret_0)
  { x := opaque(b, intToRef(1))  y := opaque(b, intToRef(1))  v_ret_0 := boolToRef(intFromRef(x) == intFromRef(y)) … }
  ```
  The callee's body (same file, visible) is not consulted. The same shape is produced for Java methods, `external fun`,
  abstract methods and library functions (Key Question 2 f, i).
- **[RUN]** Heap across such a call (probe `p21_frame.kt`). Immutable state survives for free, because a `val` read is
  an application of a pure function before and after the call; list size is forgotten, because the callee header takes
  and returns the permission without relating old and new value:

  ```
  // class Box(val v: Int); fun unknown(b: Box) {}
    before := g_v(b)
    anon := unknown(b)
    v_ret_0 := boolToRef(intFromRef(before) == intFromRef(g_v(b)))
  // fun unknownList(l: List<Int>) {}
  method unknownList(l: Ref) returns (ret_2: Ref)
    requires acc(l.size, write)   requires intFromRef(l.size) >= 0
    ensures acc(l.size, write)    ensures intFromRef(l.size) >= 0           // no "size == old(size)"
    before := l.size  …  anon_0 := unknownList(l)  anon_1 := l.size  …
  ```
  `var` fields are havoc'd on every read regardless of calls (Key Question 2 e), so a call adds nothing.
- **[RUN]** Generic and platform returns are typed by assumption: after an opaque call returning `nullable(anyType())`
  the converter emits `inhale isSubtype(typeOf(v_ret_0), intType())` (e.g. `l.first()`, `g.twice`, `w.v`).
- **[RUN]** The callee is assumed to return normally. There is no exceptional postcondition and no obligation or
  assumption about termination; the only modelling of failure is `ensures false` for `Nothing`-returning callees
  (Key Question 2 h).

**(ii) Are preconditions of verified functions checked at call sites in functions that are not selected?**

- **[RUN]** No. Probe `p12_selection.kt`:

  ```kotlin
  fun pos(x: Int): Int {                 // (1) only SnaKt spec blocks
      preconditions { x > 0 }
      postconditions<Int> { res -> res > 0 }
      return x
  }
  fun badCaller(): Int = pos(-1)         // (2) no spec, violates (1)
  fun isNotNull(x: Int?): Boolean {      // (3) Kotlin contract
      contract { returns(true) implies (x != null) }
      return x != null
  }
  @AlwaysVerify
  fun forced(x: Int): Int = pos(x)       // (4)
  ```
  ```
  === default selection (targets_with_contract) ===
  p12_selection.kt:14:5: info: generated Viper text for isNotNull:
  p12_selection.kt:20:5: info: generated Viper text for forced:
  [kotlinc exit=0]
  === all_targets ===
  … generated Viper text for pos:  … badCaller:  … isNotNull:  … forced:
  [kotlinc exit=0]
  === no_targets ===
  p12_selection.kt:20:5: info: generated Viper text for forced:
  ```
  Under the default, `badCaller` is not converted, so `pos(-1)` produces no diagnostic of any kind. Only when the
  caller is converted does the call appear against the callee's `requires`:
  `method pos(x: Ref) … requires intFromRef(x) > 0` and `v_ret_0 := pos(intToRef(-1))` in `badCaller`'s program
  (`p10`, section `preCalleeViolated`).
- **[RUN]** The same run shows that under the default selection **`pos` itself is not converted** although it has
  `preconditions`/`postconditions`: "contract" in `targets_with_contract` means a Kotlin `contract { }`.
  **[REPO]** (A) `ViperPoweredDeclarationChecker.kt`: `hasContract` tests `contractDescription is FirResolvedContractDescription && effects.isNotEmpty()`;
  `SPECIFICATIONS.md`: "By default, SnaKt only verifies functions with Kotlin `contract { }` blocks. To verify
  functions with SnaKt specifications: … `@AlwaysVerify`". Yet `forced` (4) still receives `pos`'s unverified contract
  in its header.
  **[WEB]** PR #230 "Treat a SnaKt spec block as a contract for target selection" was closed without merge
  (`https://api.github.com/repos/JetBrains/SnaKt/pulls/230`: `merged=false`, closed 2026-08-29).
- **[REPO]** (A) Spec blocks do nothing at run time: `formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Builtins.kt`
  defines `fun preconditions(body: () -> Unit) = Unit` and `fun <T> postconditions(body: (T) -> Unit) = Unit`; the lambda is
  never invoked. `forAll`, `exists`, `old`, `acc` throw `FormverFunctionCalledInRuntimeException` if actually called.

**(iii) Calls across module boundaries (issue #291)**

- **[RUN]** Probe `p13_xmod.kt`: a library file compiled to classes first, then a client compiled against those
  classes (`EXTRA_CP`), each call in its own compilation.

  ```kotlin
  // library
  fun libPos(x: Int): Int { preconditions { x > 0 }; postconditions<Int> { res -> res > 0 }; return x }
  @Pure fun libSq(x: Int): Int = x * x
  fun libNotNull(x: Int?): Boolean { contract { returns(true) implies (x != null) }; return x != null }
  inline fun libInline(x: Int): Int { postconditions<Int> { res -> res == x + 1 }; return x + 1 }
  class LibPoint(val x: Int, var y: Int)
  ```

  | Client code | Same module (reference) | Against compiled library |
  |---|---|---|
  | `libPos(-1)` | header has `requires intFromRef(par_x) > 0`, `ensures intFromRef(ret_6) > 0` | `method libPos(x: Ref) … requires isSubtype(typeOf(x), intType())  ensures isSubtype(typeOf(ret_2), intType())`: **both spec clauses gone**, exit 0 |
  | `libSq(a)` (`@Pure`) | Viper function with body `timesInts(par_x, par_x)` | **compiler crash**, exit 2: `java.lang.IllegalArgumentException: source must not be null` at `ViperPoweredDeclarationChecker.check(ViperPoweredDeclarationChecker.kt:120)` |
  | `libNotNull(n)` | `ensures boolFromRef(ret_5) == true ==> par_x != nullValue()` | same postcondition (Kotlin contracts are in the metadata) |
  | `libInline(a)` | inlined: `v_ret_3 := plusInts(a, intToRef(1))` | not inlined, opaque, no postcondition |
  | `LibPoint(1, 2).x` | `con` ensures `g_x(ret) == par_x` | `con` has no such postcondition; `p.x` is still a pure function, `p.y` still havoc |
- **[REPO]** (A) `ProgramConverter.embedFormverContract`, comment: "We are also unable to retrieve them when body is not
  visible, although ideally we should be able to see preconditions and postconditions from other modules."
- **[WEB]** Issue #291 "Carry verified contracts across module boundaries" is open, 0 comments
  (`https://api.github.com/repos/JetBrains/SnaKt/issues/291`, created 2026-09-09): "modular verification stops at the
  compilation boundary".

### Inferences

- For a "verified core + easy shell" design SnaKt's behaviour implies: (1) the core's preconditions are *trusted
  assumptions about the shell* unless the shell is also converted or the core re-checks them at run time; SnaKt offers
  neither automatically. (2) The core must live in one module (one compilation), or its contracts vanish for other
  modules. (3) With the default selection a team can write spec blocks that are never checked and get a green build;
  `conversion_targets_selection=all_targets` or `@AlwaysVerify` on every specified function is required.
- Treating unknown callees as "arbitrary value of the right type, no effect on immutable state" is exactly the frame
  an immutable subset provides: in the value-only fragment an unknown call cannot invalidate anything the caller knows.
  For mutable state SnaKt has no frame at all outside `@Manual` permissions.
- `all_targets` plus one unsupported construct anywhere means a compile **error** (or a crash) for that function, so
  in practice the verified core must be syntactically separated (own module or source set) from the shell.

### Gaps

- Whether a violated precondition in a converted caller is reported as a warning (`VIPER_VERIFICATION_ERROR` is declared
  as a *warning* in `PluginErrors.kt`) and therefore does not fail the build was not observed first-hand.
- Whether the missing run-time check could be generated (e.g. turning `preconditions` into `require`) is a design
  question; nothing in the repository does it.
- Multi-module Gradle builds and incremental compilation were not exercised; the cross-module probe is a two-step
  kotlinc compilation.

---

## Key Question 4: Stating a contract without verifying the body (trusted specifications)

### Takeaway

SnaKt has one working "trust me" mechanism for code in the same module, `@NeverConvert` on a function that carries spec
blocks, and it is unguarded: a false postcondition is handed to every caller with no diagnostic and no record of the
trust base. There is no way to attach a contract to a Java or library function you do not own; the only routes are a
trusted wrapper function or a source re-declaration that shadows the library function.

### Cited Findings

- **[RUN]** `@NeverConvert` + spec = trusted contract (probe `p10`, section `neverConvertLie`):

  ```kotlin
  @NeverConvert
  fun lie(x: Int): Int {
      postconditions<Int> { res -> res > x && res < x }      // unsatisfiable
      return x
  }
  fun usesLie(x: Int): Int {
      postconditions<Int> { res -> res == 42 && res == 43 }  // absurd
      val y = lie(x)
      return y
  }
  ```
  ```
  method lie(x: Ref) returns (ret_2: Ref)
    requires isSubtype(typeOf(x), intType())
    ensures isSubtype(typeOf(ret_2), intType())
    ensures intFromRef(ret_2) > intFromRef(x) && intFromRef(ret_2) < intFromRef(x)
  method usesLie(x: Ref) returns (v_ret_0: Ref)
    ensures intFromRef(v_ret_0) == 42 && intFromRef(v_ret_0) == 43
  { y := lie(x)  v_ret_0 := y … }
  [kotlinc exit=0]            // no warning about the unverified contract; `lie` itself produces no Viper program
  ```
- **[RUN]** `@NeverVerify` does nothing outside the test harness, and neither does `verification_targets_selection`.
  Probe `p16_noflag.kt`, compiled in production mode with `verification_targets_selection=no_targets` and no solver
  installed:

  ```kotlin
  @NeverVerify fun neverVerified(x: Int): Int { postconditions<Int> { res -> res > x && res < x }; return x }
  fun plain(x: Int): Int = x + 1
  @NeverConvert fun neverConverted(x: Int): Int = x
  ```
  ```
  p16_noflag.kt:3:1: error: an internal error has occurred.
  Details: Cannot run prover at location 'z3': not a file.
  @NeverVerify
  p16_noflag.kt:9:1: error: an internal error has occurred.
  Details: Cannot run prover at location 'z3': not a file.
  fun plain(x: Int): Int = x + 1
  [kotlinc exit=1]
  ```
  Both the `@NeverVerify` function and `plain` reached the verifier start-up; only `@NeverConvert` did not.
  **[REPO]** (A) In `ViperPoweredDeclarationChecker.check`, `config.shouldVerify(declaration)` is evaluated only inside
  `if (inTestRun) { … }`; the production branch verifies every converted function. In the test harness
  (`CP/test-fixtures/…/services/VerificationFacade.kt`) a `@NeverVerify` function is converted, not verified, and its
  contract is still given to callers (my conversion run of section `neverVerifyLie` shows the same caller-side header
  as for `lie`).
- **[WEB]** The maintainers know: issue #235 "Assuming a callee's spec and verifying that callee are decided
  independently" (`https://api.github.com/repos/JetBrains/SnaKt/issues/235`, closed as completed 2026-08-17) says
  "`@NeverConvert` is a live hole … A `@NeverConvert` function with a false postcondition still hands that
  postcondition to its callers, unchecked" and "`@NeverVerify` has no effect in production". My runs show both
  statements still hold at the December commit.
- **[RUN]** `@Pure` (section `pureFun`, `pureWithPost`, `pureNeverConvert`, `pureImpureBody`):
  - `@Pure fun sq(x: Int): Int = x * x` becomes a Viper **function with body**, usable in specs
    (`ensures intFromRef(v_ret_0) == intFromRef(sq(a))`); callers see the body, not just a contract.
  - A pure function may carry pre- and postconditions; they appear on the Viper function (`requires intFromRef(x) > -100`,
    `ensures intFromRef(result) >= 0`).
  - `@Pure @NeverConvert` gives a **body-less Viper function with the stated postcondition**: an axiom.

    ```
    function trustedPure(x: Ref): Ref
      requires isSubtype(typeOf(x), intType())
      ensures isSubtype(typeOf(result), intType())
      ensures intFromRef(result) > intFromRef(x)
    ```
  - Purity is checked syntactically: a `@Pure` body that calls `println`, a non-pure user function or
    `java.lang.Math.abs` → `error: impure function body detected in pure function` plus
    `error: function '…' was not verified because of errors in its declaration`. So a Java call can never be `@Pure`
    directly, only behind `@Pure @NeverConvert`.
- **[RUN]** Kotlin `contract { }` (sections `kotlinContractTrusted`, `kotlinContractBody`, `kotlinContractWrong`,
  `callsInPlace`): the effect becomes a postcondition of the function. If the function is converted, its body is
  checked against it (`wrongContract` returns `true` unconditionally under `ensures boolFromRef(v_ret_0) == true ==> x != nullValue()`);
  if it is `@NeverConvert` or comes from a library, the effect is trusted by callers. `callsInPlace` contributes
  `ensures true`. **[REPO]** (A) A dedicated warning `CONDITIONAL_EFFECT_ERROR` exists for violated effects
  (`PluginErrors.kt`); (B) `TD/verification/contracts/negative/*.viper.diag.txt` record such reports.
- **[RUN]** Declarations without a body cannot carry a SnaKt contract: abstract method (`specOnAbstract`), `external fun`
  (`specOnExternal`), Java methods (Key Question 2 i) all show type-only headers. An interface method needs a default
  body to hold spec blocks (Key Question 2 f).
- **[RUN]** Attaching a contract to a function you do not own, the two workarounds that convert today:
  1. Trusted wrapper (section `wrapperTrust`):

     ```kotlin
     @NeverConvert
     fun trustedAbs(x: Int): Int {
         postconditions<Int> { res -> res >= 0 && (res == x || res == -x) }
         return java.lang.Math.abs(x)
     }
     ```
     Callers see `ensures intFromRef(ret_2) >= 0 && (intFromRef(ret_2) == intFromRef(x) || intFromRef(ret_2) == -intFromRef(x))`.
     (The stated contract is false for `Int.MIN_VALUE` on the JVM; SnaKt's unbounded `Int` cannot see that.)
  2. Shadowing re-declaration of a library inline function in the module (`p18_shadow.kt`, Key Question 2 g).
- **[REPO]** (A) Standard-library special-casing is not extensible: operators are entries of the Kotlin object
  `SpecialKotlinFunctions` (`core/embeddings/callables/FullySpecialKotlinFunction.kt`), collection contracts are the
  lists `StdLibPrecondition.all`/`StdLibPostcondition.all` in `core/conversion/StdLibConverter.kt`, both compiled into
  the plugin; the plugin options (Key Question 1) contain nothing for external specifications.
- **[RUN]** The collection contracts match by name and supertype, so they also attach to Java classes:
  `java.util.ArrayList<Int>().add(1)` gets `ensures intFromRef(this.size) == old(intFromRef(this.size)) + 1`
  (`p08`, section `javaArrayList`). **[REPO]** (B) `TD/stdlib/list/custom_list.kt` shows the same for a user class
  implementing `List`.

### Inferences

- A skipped function with a false postcondition lets callers prove false things: after `y := lie(x)` the state
  satisfies `y > x && y < x`, which is contradictory, so every later assertion and the caller's postcondition follow.
  This is how any assume-style contract behaves; what is missing in SnaKt is the bookkeeping: no "trusted" marker
  distinct from "do not convert", no warning, no list of trusted contracts, no check that a trusted contract is at
  least satisfiable. **[UNVERIFIED]** by a solver run, but stated independently in issue #235.
- For the "claim it is correct, skip verification, needed for Java interop" idea the working SnaKt pattern is the
  trusted wrapper. Its cost is one wrapper per foreign function and a rule that the verified core calls only wrappers.
  A cleaner design would attach contracts to foreign symbols from outside (a specification file or stub declarations
  keyed by callable id); SnaKt's `StdLibConverter` is a hard-coded instance of exactly that table.
- Because spec blocks must sit inside a body, interfaces and abstract classes cannot state contracts for their
  implementors. Combined with unchecked overrides (Key Question 2 f), contract-carrying polymorphism is not available.

### Gaps

- Not run: whether a contradictory trusted postcondition is noticed by any consistency check in Silicon (I expect
  not; Viper does not check method specifications for satisfiability).
- I did not test whether a trusted wrapper around a **higher-order** Java or library API can be written (lambdas to
  non-inline functions crash, so probably not).
- Whether the maintainers plan a dedicated trusted-spec annotation is not stated in the repository; issue #235 was
  closed, and the referenced fix PR #230 was not merged.

---

## Key Question 5: What `throw_exception` and `assume_unreachable` do in code (issue #301)

### Takeaway

`throw_exception` (the default) turns unsupported code into a compile error for that function, or into a compiler
crash for a few paths. `assume_unreachable` still exists in the source with the `inhale false` lowering that issue #301
warns about, but at this commit it cannot produce a program: the first unsupported element raises an internal error
("source must not be null") because of a bug in the error reporting path, so the vacuous-proof hazard is currently
masked rather than fixed.

### Cited Findings

- **[REPO]** (A) `StmtConversionVisitor.handleUnimplementedElement`: `THROW_EXCEPTION` → `throw SnaktUnsupportedFeatureException(source, msg)`;
  `ASSUME_UNREACHABLE` → `data.reportMinorInternalError(msg)` and return `ErrorExp`. `ProgramConverter.unimplementedTypeEmbedding`:
  `THROW_EXCEPTION` → `throw NotImplementedError("The embedding for type $type is not yet implemented.")`;
  `ASSUME_UNREACHABLE` → `reportMinorInternalError(…)` and use the `Unit` type.
- **[REPO]** (A) `LinearizationVisitor.visitErrorExp` still emits `Stmt.Inhale(Exp.BoolLit(false, …))`, i.e. `inhale false`.
- **[REPO]** (A) Since commit `46985d4a` (2026-05-20, "Eliminate ErrorCollector, report diagnostics directly (#166)")
  `reportMinorInternalError` emits the error diagnostic `MINOR_INTERNAL_ERROR` and sets `hadConversionError = true`;
  `validateAll()` then adds `VERIFICATION_SKIPPED` errors and the checker returns before linearization
  (`if (programConversionContext.hadConversionError) return`). The source passed to the diagnostic is the field
  `currentDeclarationSource`, which is declared `= null` and **never assigned** (**[RUN]** `grep -rn currentDeclarationSource`
  finds only the declaration and this one use).
- **[RUN]** Probe `p11_unreach.kt`:

  ```kotlin
  fun thrower(x: Int): Int {
      postconditions<Int> { res -> res == 12345 }
      if (x < 0) throw IllegalArgumentException("neg")
      return x
  }
  ```
  ```
  === throw_exception (default) ===
  p11_unreach.kt:5:16: error: formal verification does not support this Kotlin feature: Throw expressions are not supported.
      if (x < 0) throw IllegalArgumentException("neg")
  [kotlinc exit=1]
  === -P plugin:org.jetbrains.kotlin.formver:unsupported_feature_behaviour=assume_unreachable ===
  p11_unreach.kt:3:1: error: an internal error has occurred.
  Details: source must not be null
  Please report this at https://github.com/jesyspa/kotlin
  fun thrower(x: Int): Int {
  [kotlinc exit=1]
  ```
  The same "source must not be null" result for an unsupported type (`val l = 1L`, probe `p11b`). No Viper text is
  produced in either mode.
- **[RUN]** No test covers the option: `grep -rn -i assume_unreachable` over the repository finds only the enum, the
  two `when` branches, `README.md` and `SPECIFICATIONS.md`.
- **[WEB]** Issue #301 "Make unsupported Kotlin handling proof-sound by construction" is open, 0 comments
  (`https://api.github.com/repos/JetBrains/SnaKt/issues/301`, created 2026-09-09); it describes the `inhale false`
  lowering and the replacement of unsupported types by `Unit`.
- **[RUN]** Observed behaviours of the default mode across all probes (Key Question 2):
  1. `error: formal verification does not support this Kotlin feature: …` (diagnostic `UNSUPPORTED_FEATURE`), e.g.
     `throw`, destructuring, `!!`, `do-while`, local functions, function references, `Long`/`Double`/`UInt` literals,
     `object` access.
  2. `error: an internal error has occurred. Details: …` (diagnostic `INTERNAL_ERROR`), e.g. enum declarations,
     `listOf(...)`, top-level properties, string templates, context parameters, lambdas in locals, `l.size` in a spec.
  3. Compiler crash, exit 2, stack trace: uncaught `kotlin.NotImplementedError` (lambda to a non-inline function,
     which includes all standard-library scope and collection functions; anonymous objects) and
     `IllegalArgumentException: source must not be null` (`@Pure` function from another module).
  4. Silent acceptance with weaker or different semantics (dropped `var` writes, `finally`, `for` invariants,
     misplaced specs, default arguments).
- **[REPO]** (A) All of 1 and 2 are declared as **errors** (`PluginErrors.kt`: `INTERNAL_ERROR`, `UNSUPPORTED_FEATURE`,
  `UNIQUENESS_VIOLATION`, `ADT_VIOLATION`, `CONSISTENCY`; `core/diagnostics/ConversionErrors.kt`: `PURITY_VIOLATION`,
  `MINOR_INTERNAL_ERROR`, `VERIFICATION_SKIPPED`), whereas verification failures are **warnings**
  (`VIPER_VERIFICATION_ERROR`, `CONDITIONAL_EFFECT_ERROR`, `POSSIBLE_INDEX_OUT_OF_BOUND`, `UNEXPECTED_RETURNED_VALUE`,
  `INVALID_SUBLIST_RANGE`).

### Inferences

- In this build a function is either converted completely or not at all; there is no partially converted function
  with unreachable holes. That is the behaviour issue #301 asks for, reached by accident. If the null-source bug were
  fixed without touching the rest, the `MINOR_INTERNAL_ERROR` path would still stop before linearization, so `inhale false`
  would remain dead code for this entry point.
- The severity split matters for a build gate: using an unsupported feature breaks the build, while a failed proof is
  only a warning unless the consumer adds `-Werror` (which would also promote unrelated Kotlin warnings).
  **[UNVERIFIED]** whether SnaKt offers a way to make verification failures errors; I saw no option for it.

### Gaps

- I did not search for other producers of `ErrorExp` that bypass `reportMinorInternalError`.
- The behaviour of `assume_unreachable` before commit `46985d4a` was not reproduced.

---

## Key Question 6: Does verification get easier inside a restricted subset? (synthesis)

### Takeaway

Yes, and SnaKt's own state shows where the line is: the immutable, final, first-order fragment converts faithfully
with **zero annotations beyond pre/postconditions and loop invariants**, while everything that needs ownership
reasoning is either non-functional today (`@Unique`/`@Borrowed`) or needs hand-written separation logic (`@Manual`).
The larger effect of a subset is on soundness rather than on proof effort: most constructs a strict subset would ban
are ones SnaKt accepts silently with the wrong meaning, so the subset has to be enforced by a separate checker in front
of the verifier.

### Cited Findings

Restriction levels, ordered from most to least restricted. "Annotations" means anything beyond `preconditions`,
`postconditions`, `loopInvariants`. Each row cites the Key Question 2 section holding the run or source evidence.

| Level | Kotlin features admitted | Annotations needed | State at commit 5875262a | Evidence |
|---|---|---|---|---|
| L0 value kernel | `Int`, `Boolean`, `Char`, `String`; top-level and final member functions; local `val`/`var`; `if`, `when` with `else`, `while`, `break`/`continue`; recursion; calls to specified functions | none (`@Pure` on helper functions used inside specs) | converts faithfully; `Int` is unbounded; division semantics unconfirmed | **[RUN]** 2a, 2c |
| L1 immutable data | final classes whose state is primary-constructor `val`s (data, value, sealed + `is`), nullable types, smart casts, elvis, safe call, generics | none | converts: getters are pure functions, constructors state getter values; gaps: `==` is reference equality, `copy`/default arguments malformed, no destructuring, no enum/`object`, exhaustive `when` needs `else`, body-declared `val`s and `init` blocks ignored | **[RUN]** 2b |
| L2 inline higher-order | source-visible `inline` functions called with lambda literals | none (`@NeverConvert` on the inline helper) | works by inlining; standard-library scope functions need source re-declarations | **[RUN]** 2g |
| L3 read-only lists | `List<Int>`: `size`, `get`, `isEmpty`, `subList`, `emptyList` | none for index safety via guards | index bounds become obligations; **no** functional reasoning: `size` cannot appear in specs, elements are unmodelled, quantifiers over `l[i]` rejected, `listOf`/`map`/`filter`/`for` unusable | **[RUN]** 2d, **[REPO]** (B) |
| L4 owned mutable objects | classes with `var` fields passed as `@Unique`/`@Borrowed` | uniqueness annotations on parameters, fields, locals | predicates are threaded through contracts, but reads are havoc'd and writes dropped; the flow checker reads a different annotation position and does not feed the encoding | **[RUN]** 2e |
| L5 explicit permissions | `@Manual` classes | `acc(…)` in pre/postconditions of every function touching the field, `unfold`/`fold` statements | real field reads and writes; repository tests exist; one test file says "Manual fold+unfold is not implemented yet" | **[RUN]** 2e, **[REPO]** (B) |
| L6 shared mutable or global state | un-annotated `var` fields, `object` state, top-level properties, `lateinit` | n/a | `var`: havoc/drop; `object` and top-level properties: rejected | **[RUN]** 2e, 2j |
| L7 open dispatch | interfaces, open/abstract classes, overriding | n/a | accepted; overrides are not checked against the overridden contract; abstract members cannot carry contracts | **[RUN]** 2f |
| L8 exceptions | `throw`, `try`/`catch`/`finally`, `!!` | n/a | `throw`, `!!` rejected; `try` accepted with missing exceptional paths, `finally` dropped; `require`/`check` are assumptions | **[RUN]** 2h |
| L9 function values | lambdas to non-inline functions, stored lambdas, function references, anonymous objects, local functions | n/a | compiler crash or rejection | **[RUN]** 2g, 2f |
| L10 other numerics and text | `Long`, `Double`, unsigned, bit operations, string templates | n/a | literals rejected; operations opaque | **[RUN]** 2a |

Supporting facts:

- **[RUN]** Share of the code base devoted to ownership checking: `locality` 2,185 + `uniqueness` 1,957 = 4,142 of about
  20,700 main-source lines (20 %), not counting the permission and predicate machinery inside `core`. These two modules
  are off by default (`check_uniqueness`, `check_locality` default `false`) and, per the probes in 2e, their result is
  not used by the Viper encoding.
- **[REPO]** (B) The only recorded proof about a mutated `var` field outside `@Manual` code relies on a trusted
  `@NeverConvert` callee (`TD/verification/old.kt`, "TODO: Remove the @NeverConvert once we have uniqueness information.").
- **[RUN]** In L0/L1 an unspecified call cannot disturb what the caller knows about immutable objects
  (`g_v(b)` before and after `unknown(b)`, probe `p21`), whereas for the list `size` field the same call forgets the
  value: the frame problem is absent exactly where there is no mutable heap.
- **[RUN]** Constructs that SnaKt accepts without a diagnostic while modelling something else (each shown in Key
  Question 2): `var` field writes; `finally`; exceptions inside a multi-statement `try` body; `loopInvariants` in `for`
  loops; spec blocks not in first position; omitted default arguments and reordered named arguments; overriding a
  method that has a contract; `==` on classes with structural `equals`; `as` casts; `Int` overflow; `require`/`check`
  as assumptions; calls to non-terminating code; default target selection skipping spec-only functions.

### Inferences

- **What a restricted subset changes for the encoding.** If the verified core is limited to L0 to L2 (no `var`
  properties, no `open`, no exceptions as control flow, no function values), SnaKt's translation needs no permissions,
  no predicates and no uniqueness system: fields are mathematical functions of the object, calls are contract
  applications, and unknown callees have no frame condition to violate. The annotation burden is then the irreducible
  one: a postcondition on every function whose result a caller needs (nothing is inlined except `@Pure` and `inline`
  functions) and an invariant on every loop.
- **What it does not change.** (1) Integer semantics: bounded 32-bit arithmetic has to be modelled or overflow turned
  into an obligation, independent of the subset. (2) Collections: a read-only `List` in an immutable subset could be a
  mathematical sequence (Viper has `Seq`, which SnaKt already uses for `String`: `stringToRef(Seq(104, 105, 32))`),
  but SnaKt models `List` as a heap object with a permission-guarded `size`, so the subset alone gives no list
  reasoning; a different encoding is needed. (3) Termination and exceptions remain outside (partial correctness).
  (4) Cross-module contracts.
- **Where restriction buys soundness instead of effort.** L7, L8 and most of the silently mis-modelled constructs
  disappear by prohibition. But SnaKt will not reject them itself, so the subset must be enforced before the verifier
  runs (a lint rule set or a FIR checker listing forbidden node kinds). The converter's default-deny `visitElement`
  covers unknown *node kinds* only; it does not cover known nodes with unmodelled parts (`finallyBlock`, default
  argument mapping, `for` desugaring, annotation position).
- **Which restriction level needs uniqueness annotations.** Only L4, and at this commit the annotations do not yet pay
  off: a correct mutation contract cannot be proven and a wrong "unchanged" contract is not refuted (empty Viper body).
  A design that wants mutable state inside the verified core today has to choose between explicit permissions (L5,
  high annotation cost, expert-only) and keeping mutation outside the core.
- **Practical reading for an "AI-friendly strict Kotlin" core.** The subset that is cheap to verify coincides with
  rules that are easy to lint: `val`-only final classes; sealed hierarchies with `when` plus `else` (or real
  exhaustiveness support); no `var` properties; no `throw`/`try` in the core (errors as values); `while` loops or
  recursion; no default arguments; no function values except through inline helpers; `Int`/`Boolean`/`String` data;
  explicit contracts on every function; calls to foreign code only through trusted wrappers.

Conclusions above that still need a real verification run: that L0 to L2 examples verify automatically without extra
hints (triggers, intermediate `verify` calls); that the unsound-looking cases really pass; that L5 examples verify; the
practical proof time. See Key Question 8.

### Gaps

- No measurement of annotation overhead (spec lines per code line) on a realistic L0 to L2 code base; the repository
  has only small test functions (largest: binary search and linked-list examples in `TD/expensive_verification/`).
- I did not evaluate SnaKt's planned direction for lists or ADTs (`buildProgram` has `adts = emptyList()`, and an
  `ADT_VIOLATION` diagnostic exists, which suggests work in progress); the roadmap is not in the repository.
- Whether `Seq`-based list modelling would compose with Kotlin's `List` interface (which mutable lists implement) was
  not explored.

---

## Key Question 7: Effort to adopt (distance to Kotlin 2.5.0, contributing versus forking versus building separately)

### Takeaway

SnaKt is eight stable Kotlin releases behind 2.5.0 and does not compile against it: a time-boxed bump produced
compiler-API breakages in three modules (`common`, `core`, `locality`) before `uniqueness`, `plugin`, `cli` and the test
fixtures could even be compiled. The largest group of errors is a mechanical class rename; the rest are internal
compiler APIs that were removed or reshaped between 2.3.0 and 2.5.0, so any adoption path includes a standing cost of
chasing compiler internals.

### Cited Findings

- **[WEB]** Kotlin compiler versions on Maven Central (`https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml`,
  `lastUpdated` 2026-12-02): stable releases after the pinned 2.3.0 are 2.3.10, 2.3.20, 2.3.21, 2.4.0, 2.4.10, 2.4.20,
  2.4.21 and **2.5.0** (`<latest>2.5.0</latest>`).
- **[RUN]** Version-bump experiment, in a separate copy of the clone, changing only `kotlin = "2.5.0"` in
  `gradle/libs.versions.toml`; command
  `./gradlew --no-daemon --continue --no-configuration-cache :formver.compiler-plugin:shadowJar :formver.annotations:jar :formver.gradle-plugin:compileKotlin :formver.compiler-plugin:compileTestFixturesKotlin`:

  | Step | Result |
  |---|---|
  | 1. Version only | `BUILD FAILED in 42s`; `:formver.common:compileKotlin FAILED` with 3 errors, all in `formver.common/src/org/jetbrains/kotlin/formver/common/services/DiagnosticsCollector.kt`: "This declaration is part of K1 API, which is planned to be deprecated and reworked." and "Unresolved reference 'convertSeverity'" (line 45), "Unresolved reference 'mainFirFiles' on receiver of type 'FirOutputArtifact'" (line 63). Everything downstream is blocked. Gradle 8.14.3 and the Kotlin 2.5.0 Gradle plugin worked together. Three warnings: "The argument '-Xcontext-parameters' is redundant for the current language version 2.5." |
  | 2. Those two lines stubbed out (test-support code) | `BUILD FAILED in 13s`; **33 errors**: 26 in `core`, 7 in `locality`. By message: 11 × "Unresolved reference 'FirSimpleFunction'" and 10 follow-on unresolved members (`source`, `body`, `symbol`, `name`, …); 2 × `VariableDeclarationNode`; 2 × `resolvedControlFlowGraphReference`; `isLocal`, `isNonLocal`; `FirResolvedQualifier.symbol` ("The type of the qualifier to a class depends on whether the class has a companion object, …"); one "Check for instance is always 'false'". |
  | 3. Mechanical rename `FirSimpleFunction` → `FirNamedFunction`, `visitSimpleFunction` → `visitNamedFunction` (7 files) | `BUILD FAILED in 8s`; **12 errors** left: 7 in `locality` (control-flow-graph node and reference APIs, locality helpers), 5 in `core` (`StmtConversionVisitor.kt` lines 108 to 111 and 481). |

  I stopped there (about 15 minutes). Per module on 2.5.0 after step 3 (task lines of the Gradle log):
  `formver.annotations`, `formver.compiler-plugin:viper`, `formver.gradle-plugin` and `buildSrc` compile unchanged;
  `formver.common` compiles with the two stubbed lines; `core` and `locality` fail; `uniqueness`, `plugin`, `cli` and the
  test fixtures were **never reached** because they depend on `core`/`locality`, so their error count is unknown.
- **[RUN]** Class-level confirmation from the compiler jars in the Gradle cache (`unzip -l`): 
  `org/jetbrains/kotlin/fir/declarations/FirSimpleFunction.class` exists in `kotlin-compiler-2.3.0.jar` and not in
  2.5.0; `FirNamedFunction.class` only in 2.5.0; `fir/resolve/dfa/cfg/VariableDeclarationNode.class` only in 2.3.0,
  replaced by `VariableDeclarationEnterNode`/`VariableDeclarationExitNode` in 2.5.0.
- **[REPO]** The main (non-test) module `formver.common` depends on the compiler's internal test framework:
  `formver.common/build.gradle.kts` has `api(kotlin("compiler-internal-test-framework"))`; that is the module that
  broke first.
- **[REPO]** The previous bump took a dedicated commit: `249f3f60` (2026-03-18) "Fix classloader leak and upgrade to
  Kotlin 2.3.0 (#65)"; no bump since, across 2.3.10 to 2.5.0.
- **[REPO]** The README's command-line example still says `kotlinc -language-version 2.0 -Xplugin=…`.
- **[REPO]** Contribution mechanics: golden-file tests with a fast conversion-only loop (`AGENTS.md`:
  `./agent-scripts/test.sh [pattern]`; "Verification is slow. Stay on the fast loop while developing."); a caution that
  regenerating goldens records failures as expected output ("a function that fails verification passes from then on
  once that failure is in the golden"); `./agent-scripts/check-all.sh` before pushing; pre-commit workflow; `detekt` and
  `apiCheck` in CI. The repository ships `AGENTS.md`/`CLAUDE.md` and `docs/agents-dev.md`, i.e. agent-driven
  contributions are anticipated.
- **[WEB]** Two soundness fixes referenced by closed issues were themselves closed unmerged: PR #230 (spec blocks as
  verification targets) and PR #234 (pass an argument for every parameter), both closed 2026-08-29 with `merged=false`
  from branches inside the JetBrains repository. 129 issues are open.
- **[RUN]** Apache 2.0 licence header in `LICENSE.txt`; copyright "2026 JetBrains s.r.o."

### Inferences

- **Contributing upstream** means first carrying the plugin across two Kotlin feature releases (API-level work in at
  least `common`, `core`, `locality`, likely more), then fixing known-open soundness gaps whose earlier fixes were not
  merged. The unmerged-PR history is a signal that upstream acceptance is not guaranteed; I have no information on why
  they were closed. **[UNVERIFIED]**
- **Forking** gives a working Kotlin 2.3.0 base and the reusable parts: the `rt` type-domain encoding, the
  `ExpEmbedding` → Viper pipeline, the Silicon bridge (`CP/viper`, 2,619 lines), the diagnostics mapping and the
  golden-test harness. It inherits the heap model that a value-only subset does not need (about 4.1k lines of
  locality/uniqueness plus predicate handling in `core`) and the open gaps listed in this note.
- **Building separately for a restricted subset** is plausible in size terms: the part of SnaKt that the L0 to L2
  fragment exercises is the statement/expression converter, the type domain, contracts and the Viper AST, without
  permissions. The same compiler-API churn applies to any K2 plugin on 2.5.0, so the difference is whether one chases
  it for 20k lines or for a smaller converter. Reusing SnaKt's `viper` module (Viper AST + Silicon bridge) as a library
  is the most separable piece. **[UNVERIFIED]**: I did not try to depend on it from another project.
- Independent of the path: Z3 4.8.7 as an external binary, a 41 MB plugin jar with Scala/Silicon, and one verifier
  instance per function are deployment facts for anything built on Silicon the way SnaKt does it.

### Gaps

- Total number of compile errors on 2.5.0 (four modules never compiled) and whether the 142 conversion goldens still
  match afterwards (FIR shape changes can alter generated Viper) are unknown.
- I did not try the intermediate versions (2.3.20, 2.4.0) to see where each break was introduced.
- Reasons for closing PRs #230/#234 were not looked up (would need the PR discussion pages).
- Whether Silicon `2026-04-10_b005beb` runs with a newer Z3 than 4.8.7 is unknown (no solver available).

---

## Key Question 8: What could not be answered without running the solver

### Takeaway

Everything about verdicts and cost is open: this note establishes what Viper program SnaKt produces for each construct,
not whether any of those programs is accepted, rejected or how long that takes. The suspected unsoundness cases are
strong readings of the generated text, and two are corroborated by the project's own issues, but none was observed.

### Cited Findings

- **[RUN]** No solver was available or used: `command -v z3` → exit 1; `Z3_EXE` unset; plugin jar without native
  libraries; production-mode runs end in "Cannot run prover at location 'z3': not a file."
- **[REPO]** (B) The only verification verdicts in this note are the repository's 18 recorded `.viper.diag.txt`
  goldens (index-out-of-bound and `subList` warnings, "insufficient permission" for manual-permission tests, contract
  violations in `contracts/negative`, `Assert might fail` in several tests, the try/catch precondition failure, two
  `exists` failures, and the `decreases` consistency error). They were produced by the maintainers with Z3 4.8.7.

Open questions, each needing one or more verification runs:

1. **Positive baseline.** Do the faithful-fragment probes verify as written, without triggers or helper assertions:
   `abs`, `sumTo` (non-linear invariant `sum == i * (i + 1) / 2`), `callsAbs`, `mk`, `nullable`, `useTwice`, `usesSq`,
   `usesClamp`, `doubleIt`?
2. **Integer model.** Is `2147483647 + 1 > 0` accepted? Is `-7 / 2 == -4` (Euclidean) accepted and `-7 / 2 == -3`
   (Kotlin) rejected?
3. **Division by zero.** Is `fun div(a: Int, b: Int) = a / b` reported, and with which diagnostic and severity?
4. **Exhaustive `when` without `else`.** Does the synthetic `else → Unit` branch cause a spurious failure?
5. **Equality.** Is `P(1) == P(1)` unprovable both ways, or can `false` be proven (two fresh objects)?
6. **`var` fields.** (a) Is the wrong contract `c.n == old(c.n)` on an incrementing body accepted (empty Viper body)?
   (b) Is the correct `c.n == old(c.n) + 1` rejected? (c) Does a precondition over a `var` field of a shared parameter
   (`unfolding` a predicate that is not held) raise a well-formedness error? (d) Does the framing example
   (`touch(a)` leaves `b.n` unchanged) verify?
7. **List permissions.** Is `twoLists(a, a)` rejected for insufficient permission? Does `sizeStable` fail as expected?
8. **Exceptions.** Are the wrong claims about `partial` (result only 0 or 2) and `withFinally` (result `x`) accepted?
   Does `req` verify with `require` as assumption?
9. **Malformed calls.** What does Silicon do with `withDefault(intToRef(1))` against a two-parameter header and with
   `abs(unitValue(), x)` against a one-parameter header: consistency error, or silent acceptance with an inconsistent
   state as issue #236 reports?
10. **Overriding.** Do `Pos.value`, `Bad.value` and `usePos` all verify, leaving the `Bad` counterexample undetected?
11. **Trusted contracts.** Is `usesLie`'s absurd postcondition accepted after the call to the `@NeverConvert` `lie`?
    Is the `@Pure @NeverConvert` axiom usable to prove falsehoods the same way?
12. **Kotlin contracts.** Is `wrongContract` reported as `CONDITIONAL_EFFECT_ERROR`?
13. **Termination.** Is `spin` (`while (true) { }` with a contradictory postcondition) accepted? Is the recursive
    `fact` accepted without a termination measure?
14. **`@Manual` code.** Do `incManual` and `aliasManual` verify as written, or do they need explicit `unfold`/`fold`?
15. **Cross-module.** Confirm that `cPos` (calls `libPos(-1)`, postcondition `res > 0`) is reported as failing only
    because the postcondition is unknown, and that no precondition failure is reported.
16. **Severity and build behaviour.** Does a failed proof leave the compiler exit code at 0 (warnings only)?
17. **Cost.** Time per function and per module; cost of creating a Silicon instance per function; memory needs behind
    the README's `-Xss30m` / `MaxMetaspaceSize=1g` advice; behaviour with `SILICON_PARALLEL_VERIFIERS`.
18. **Reproducibility.** Do the 18 recorded verification goldens reproduce on macOS arm64, and with a Z3 other than
    4.8.7?
19. **After a Kotlin 2.5.0 port.** Do conversion goldens and verification results stay the same?

### Inferences

- Items 6(a), 8, 9, 10, 11 and 13 are the ones where I expect acceptance of a false claim. For 9 and 11 the
  maintainers' issues #236 and #235 state the unsound outcome explicitly; for the others the expectation follows from
  the generated Viper containing no statement or obligation that could refute the claim.
- A single afternoon with Z3 4.8.7 and the probe files of this note would settle items 1 to 16. The probe sources are
  reproduced inline above so they survive the temporary scratch directory.

### Gaps

- Everything in the numbered list.
- Approval to run an external Z3 binary was not given for this session; the list is written so that it can be handed
  to a follow-up run unchanged.

---

## Appendix: probe inventory

All probe files were small Kotlin sources compiled one section at a time with the recipe at the top. Sources are quoted
in the sections named below.

| Probe | Topic | Quoted in |
|---|---|---|
| `p01_int.kt`, `p01b_div.kt` | `Int` functions, loop invariants, division, full Viper dump | KQ2 a |
| `p02_immutable_ok.kt`, `p02_immutable.kt`, `p02c/d/e_enum.kt` | data classes, sealed, nullable, value class, enum failures | KQ2 b |
| `p03_local_list.kt` | loops, local mutation, lists, arrays, numeric types | KQ2 a, c, d |
| `p04_heap.kt`, `p14_uniq.kt`, `p15_uniqtype.kt`, `p20_pred.kt` | `var` fields, `@Unique`/`@Borrowed`, `@Manual`, predicates, uniqueness checker | KQ2 e |
| `p05_oo.kt` | interfaces, open classes, overriding, default and named arguments, objects | KQ2 b, f |
| `p06_hof.kt`, `p18_shadow.kt` | lambdas, inline and non-inline, standard-library scope functions | KQ2 g |
| `p07_exc.kt`, `p19_try.kt` | `throw`, `require`, `check`, `try`/`catch`/`finally`, `Nothing` | KQ2 h |
| `p08_lib.kt` | Java and standard-library calls | KQ2 i |
| `p09_misc.kt`, `p17_extra.kt` | generics, extensions, objects, top-level properties, `lateinit`, `suspend`, purity, misplaced specs, recursion | KQ2 a, j; KQ4 |
| `p10_trust.kt`, `p16_noflag.kt` | unspecified callees, trusted contracts, `@Pure`, Kotlin contracts, production mode | KQ3, KQ4 |
| `p11_unreach.kt`, `p11b_unreach_type.kt` | `unsupported_feature_behaviour` | KQ5 |
| `p12_selection.kt` | target selection | KQ3 |
| `p13_xmod.kt` with `xmod/lib.kt` | cross-module calls | KQ3 |
| `p21_frame.kt` | state across unspecified calls | KQ3 |

Nothing under the project directory was modified except this file. The SnaKt clone was left unmodified (build outputs
only); the Kotlin 2.5.0 experiment was done in a separate copy.
