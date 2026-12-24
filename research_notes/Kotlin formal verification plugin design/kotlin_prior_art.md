# Kotlin prior art: formal verification, static contract checking and refinement types for Kotlin, and the Kotlin semantics a verifier must model

Status date: 2026-12-19. Blocks labelled "verbatim" are copied from the linked source. "(secondhand)" marks text known only from a search-engine snippet because the page itself refused automated access (the Kotlin Slack archive and the Padova thesis server). Repository dates come from commit and release feeds read on the status date.

## 1. SnaKt (JetBrains' Kotlin-to-Viper plugin): current status, architecture, specification syntax, supported subset, uniqueness/ownership design, theses and talks, how to use it today, and productisation statements

### Takeaway
SnaKt is an active JetBrains research plugin that already has the shape under consideration: no-op library calls at the start of a function (`preconditions { }`, `postconditions<T> { }`, `loopInvariants { }`, `verify(...)`) that a K2 FIR checker translates to Viper and proves with Silicon and Z3 during compilation. It is explicitly "early development" (178 commits on `main` from 2025-06-18 to 2026-12-01, no release, build from source), covers a small Kotlin subset, treats `Int` as an unbounded integer, reports failed proofs as warnings, and I found no JetBrains statement about turning it into a product.

### Cited Findings

#### Status and history
- `JetBrains/SnaKt` is described as "Formal verification support for Kotlin"; it is not archived, has 61 stars, default branch `main`, last push 2026-12-03, and has 0 releases and 0 tags. — [GitHub repository](https://github.com/JetBrains/SnaKt), [GitHub API record](https://api.github.com/repos/JetBrains/SnaKt)
- Latest commit on `main`: 2026-12-01 "Clean up fixtures for stricter Kotlin diagnostics" (Kameliya Golova). Preceding commits: 2026-10-23 "Publish compiler plugin variants for kotlinc and Gradle", "Report unsupported conversions with a dedicated diagnostic", "Register locality extensions when uniqueness checking is enabled"; 2026-10-22 "Report throw expressions with a stable unsupported diagnostic"; 2026-10-01 "Consolidate build versions into a version catalog and convention plugin (#203)"; 2026-08-31 "Implement existential quantifier (#207)". — [commit history](https://github.com/JetBrains/SnaKt/commits/main)
- The standalone repository starts with "Initial commit" on 2025-06-18; `main` holds 178 commits (43 in 2025, 135 in 2026) from about 15 contributors. Milestones: 2025-07-07 "Add README"; 2025-08-12 "feat(uniqueness): add basic borrowing support"; 2025-11-03 "@Pure annotation (#28)"; 2025-11-14 "Introduce conversion into Viper functions (#29)"; 2025-11-18 "Add support for triggers in `forall` (#30)"; 2025-12-27 "added internal support for programmer specified access predicates". — [commit history](https://github.com/JetBrains/SnaKt/commits/main)
- Before June 2025 the plugin lived in a fork of the Kotlin compiler, branch `formal-verification` of `jesyspa/kotlin`, directory `plugins/formal-verification` (last commits there 2025-06-18 "Quick Sort, Z-function samples (#263)" and 2025-06-15 "Validity error reporting (#262)"). Its README says: "This plugin performs formal verification of Kotlin Contracts by translating them to Viper." — [old plugin directory](https://github.com/jesyspa/kotlin/tree/formal-verification/plugins/formal-verification), [old README](https://raw.githubusercontent.com/jesyspa/kotlin/formal-verification/plugins/formal-verification/README.md)
- Source files still carry the header "Copyright 2010-2023 JetBrains s.r.o. and Kotlin Programming Language contributors" and reference the Apache 2.0 licence. — [Builtins.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Builtins.kt)
- A thesis description dated October 2025 cites the repository as `github.com/jesyspa/SnaKt` and says "we will contribute to the large SnaKt code base maintained by JetBrains"; one dated March 2026 cites `github.com/JetBrains/SnaKt`. — [Falter description, Oct 2025](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Alexander_Falter_BS_Description.pdf), [Winkler description, Mar 2026](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Paul_Winkler_PW_Description.pdf)
- The README's own first link still points to `github.com/jesyspa/SnaKt`, and issue #290 notes that the Gradle plugin metadata still points there too. — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md), [issue #290](https://github.com/JetBrains/SnaKt/issues/290)
- On 2026-12-19 the tracker showed 33 open issues, 96 open pull requests and 312 closed pull requests. The newest open pull requests include #633 "Allow locality on both a function type and its arguments" (2026-11-18), #632 "Recommend and test with Z3 4.16.0" (2026-10-28), #630 "Verify calls across FILE: blocks modularly", #619 "Allow field reads in specifications" and #618 "Count SnaKt specification blocks as contracts for target selection" (all 2026-10-22). — [issues](https://github.com/JetBrains/SnaKt/issues), [pull requests](https://github.com/JetBrains/SnaKt/pulls)
- Part of the 2026 activity is agent-driven. The repository ships `AGENTS.md`, `docs/agents-dev.md` and `agent-scripts/`; issues such as #296 were opened by a bot account (`jetbrains-air`) and carry labels such as `sloppyPlans` ("Future-direction proposals generated by planning automation") or, for #382, `swarmTestingBug`. `AGENTS.md` warns: "Regenerating records whatever the run produced, so a function that fails verification passes from then on once that failure is in the golden" and "Verification is slow. Stay on the fast loop while developing." — [AGENTS.md](https://github.com/JetBrains/SnaKt/blob/main/AGENTS.md), [issue #296](https://github.com/JetBrains/SnaKt/issues/296)
- README self-assessment: "The plugin is still in early development and large parts of Kotlin syntax are not supported." — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md)

#### Architecture
- README summary: SnaKt "is a plugin for `kotlinc` that performs formal verification of Kotlin code by translating it to Viper". Modules: `formver.compiler-plugin` ("a K2 compiler plugin that performs formal verification. It is published twice: the plain artifact runs against `kotlinc`, while `formver.compiler-plugin-embeddable` runs against `kotlin-compiler-embeddable`, the compiler Gradle builds with"), `formver.gradle-plugin` ("a Gradle plugin that loads the compiler plugin") and `formver.annotations` ("definitions that are used for adding specifications to your code"). — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md)
- The plugin is frontend-only. Its `CompilerPluginRegistrar` (`supportsK2 = true`) registers nothing but FIR extension registrars: the verification registrar always, and the locality and uniqueness registrars only when the `CHECK_LOCALITY` or `CHECK_UNIQUENESS` options are set (both default to `false`). There is no backend (IR) extension. — [FormalVerificationPluginComponentRegistrar.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/cli/src/org/jetbrains/kotlin/formver/cli/FormalVerificationPluginComponentRegistrar.kt)
- `FormalVerificationPluginExtensionRegistrar : FirExtensionRegistrar` registers three diagnostic containers and `PluginAdditionalCheckers`, a `FirAdditionalCheckersExtension` whose function checkers are `ViperPoweredDeclarationChecker` and `FunctionUniquenessStateRenderingChecker`. — [registrar](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/FormalVerificationPluginExtensionRegistrar.kt), [PluginAdditionalCheckers.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/PluginAdditionalCheckers.kt)
- Target selection in code: a function is converted only if its origin is Kotlin source ("Prevent compiler-derived or library functions from being verified"), `@NeverConvert` wins over everything, `@AlwaysVerify` overrides the configured selection, and otherwise the `targets_with_contract` default applies. — [ViperPoweredDeclarationChecker.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/ViperPoweredDeclarationChecker.kt)
- `ViperPoweredDeclarationChecker : FirSimpleFunctionChecker(MppCheckerKind.Common)` runs once per function declaration: `shouldConvert(declaration)` → convert the function and its dependencies → `validateAll()` → `linearizeAll()` → `buildProgram()` → `program.toSilver()` → `SiliconFrontend(emptyList())` verifies the Silver program and failures are mapped back to Kotlin source positions. — [ViperPoweredDeclarationChecker.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/ViperPoweredDeclarationChecker.kt)
- The old README describes the same four stages: FIR tree → "embeddings" (`ExpEmbedding`, SnaKt's own intermediate representation) → Kotlin wrappers for Silver → Silver AST, and states "We translate Kotlin programs function-by-function into Viper, mapping a single function and all its dependencies into a Viper method and accompanying method signatures." — [old README](https://raw.githubusercontent.com/jesyspa/kotlin/formal-verification/plugins/formal-verification/README.md)
- Developer documentation: "The pipeline splits into conversion (uniqueness checking, conversion, purity checking) and verification (Viper consistency checking and verification)". Tests compare golden files (`.fir.diag.txt` with the generated Viper, `.viper.diag.txt` with verification diagnostics). — [docs/developing.md](https://github.com/JetBrains/SnaKt/blob/main/docs/developing.md)
- Silicon (Viper's symbolic-execution verifier) runs in-process through `viper.silicon.SiliconFrontendAPI`; the build pins `silicon = "2026-04-10_b005beb"` and `kotlin = "2.3.0"`. — [SiliconFrontend.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/viper/src/org/jetbrains/kotlin/formver/viper/SiliconFrontend.kt), [gradle/libs.versions.toml](https://github.com/JetBrains/SnaKt/blob/main/gradle/libs.versions.toml)
- Z3 is an external binary: "The plugin relies on the SMT solver Z3 which needs to be installed manually. To do so, download v4.8.7" and "At the moment we use the text-based interface", which needs `z3` on the path and the `Z3_EXE` environment variable. — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md)
- Every Kotlin value is encoded as a Viper `Ref`. A Viper domain `RuntimeType` supplies `intType()`, `boolType()`, `unitType()`, `nothingType()`, `anyType()`, `functionType()`, `nullable(t)`, `isSubtype`, `typeOf(r: Ref)`, injections such as `intToRef`/`intFromRef`, and subtyping and nullability axioms. — [RuntimeTypeDomain.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/domains/RuntimeTypeDomain.kt)
- A thesis description confirms and criticises this: "In its current state, SnaKt encodes primitive Kotlin values as Viper references. This means that we are first boxing primitive values into references, to unbox them again during verification." — [Falter description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Alexander_Falter_BS_Description.pdf)
- A specified recursive function from the test suite (verbatim; `<!VIPER_TEXT!>…<!>` is a test-framework marker for the informational Viper dump). — [sum_of_1_to_n.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/testData/diagnostics/verification/user_invariants/sum_of_1_to_n.kt)

```kotlin
@AlwaysVerify
fun <!VIPER_TEXT!>recursiveSumOfIntegersUpToN<!>(n: Int): Int {
    preconditions { n >= 0 }
    postconditions<Int> { res -> res == n * (n + 1) / 2 }

    if (n == 0) return 0
    else return n + recursiveSumOfIntegersUpToN(n - 1)
}
```

- The Viper method SnaKt generates for it (verbatim golden output). Note the boxing of `Int` as `Ref`, the type obligations, and the use of Viper's unbounded integers and integer division `\`. — [sum_of_1_to_n.fir.diag.txt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/testData/diagnostics/verification/user_invariants/sum_of_1_to_n.fir.diag.txt)

```
method recursiveSumOfIntegersUpToN(n: Ref) returns (v_ret_0: Ref)
  requires isSubtype(typeOf(n), intType())
  requires intFromRef(n) >= 0
  ensures isSubtype(typeOf(v_ret_0), intType())
  ensures intFromRef(v_ret_0) == intFromRef(n) * (intFromRef(n) + 1) \ 2
{
  if (intFromRef(n) == 0) {
    v_ret_0 := intToRef(0)
    goto lbl_ret_0
  } else {
    var anon: Ref
    anon := recursiveSumOfIntegersUpToN(minusInts(n, intToRef(1)))
    v_ret_0 := plusInts(n, anon)
    goto lbl_ret_0
  }
  label lbl_ret_0
}
```

- Diagnostics: `INTERNAL_ERROR`, `UNSUPPORTED_FEATURE`, `UNIQUENESS_VIOLATION`, `ADT_VIOLATION` and `CONSISTENCY` are errors; the verification results `VIPER_VERIFICATION_ERROR`, `CONDITIONAL_EFFECT_ERROR`, `POSSIBLE_INDEX_OUT_OF_BOUND`, `UNEXPECTED_RETURNED_VALUE` and `INVALID_SUBLIST_RANGE` are declared as warnings. — [PluginErrors.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/PluginErrors.kt)
- Plugin options (`-P plugin:org.jetbrains.kotlin.formver:OPTION=SETTING`): `log_level` (`only_warnings`, `short_viper_dump`, `full_viper_dump`), `error_style` (`user_friendly`, `original_viper`, `both`), conversion and verification target selection (`no_targets`, `targets_with_contract`, `all_targets`; default `targets_with_contract`), `unsupported_feature_behaviour` (`throw_exception`, `assume_unreachable`; default `throw_exception`). — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md)
- Packaging and resource cost: "The compiler plugin is packaged as a shaded jar: a single jar containing the plugin and its runtime dependencies, including Silicon and Scala (~40 MB)." The README tells users to raise the Kotlin daemon limits (`kotlinDaemonJvmArgs = listOf("-Xss30m", "-XX:MaxMetaspaceSize=1g")`) because "without a larger metaspace the daemon dies with `OutOfMemoryError: Metaspace` after roughly a dozen compiles." — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md)
- Related open issues: #54 "OutOfMemoryError: Metaspace when compiling multiple functions with Viper verification enabled" (2026-03-04), #76 "Classloader leak not fully resolved after PR #65", #283 "No verification timeout: a stall is indistinguishable from a hard query" (2026-09-02). — [issue list](https://github.com/JetBrains/SnaKt/issues)

#### Specification syntax
- SnaKt does both: it verifies `kotlin.contracts` declarations and has its own DSL. "By default, SnaKt only verifies functions with Kotlin `contract { }` blocks." Functions with only SnaKt specifications need `@AlwaysVerify` or the `all_targets` setting. — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)
- Precondition (verbatim). — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)

```kotlin
import org.jetbrains.kotlin.formver.plugin.*

@AlwaysVerify  // Enables verification for this function
fun divide(numerator: Int, denominator: Int): Int {
    preconditions { denominator != 0 }
    return numerator / denominator
}
```

- Postcondition (verbatim), with the rule "Multiple conditions are implicitly conjoined. The postconditions block receives the return value as its parameter." — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)

```kotlin
@AlwaysVerify
fun abs(x: Int): Int {
    postconditions<Int> { result ->
        result >= 0
        result == x || result == -x
    }
    return if (x >= 0) x else -x
}
```

- Loop invariant (verbatim). — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)

```kotlin
@AlwaysVerify
fun sumUpTo(n: Int): Int {
    preconditions { n >= 0 }
    var sum = 0
    var i = 0
    while (i <= n) {
        loopInvariants {
            i >= 0
            sum == i * (i - 1) / 2
        }
        sum += i
        i++
    }
    return sum
}
```

- Universal quantification (verbatim), with the note "The `implies` infix operator is provided for convenience (`a implies b` ≡ `!a || b`)." — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)

```kotlin
@AlwaysVerify
fun example(arr: IntArray): Unit {
    preconditions {
        forAll<Int> { j ->
            (0 <= j && j < arr.size()) implies (arr[j] > 0)
        }
    }
    // ...
}
```

- Quantifier triggers (verbatim): "By default, Viper infers triggers automatically. You can specify them explicitly", and "currently SnaKt only supports simple (single-expression) triggers." — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)

```kotlin
forAll<Int> { x ->
    triggers(x * x)  // Single trigger
    x * x >= 0
}

forAll<Int> { x ->
    triggers(x * x, x + 1)  // Multiple triggers
    x != 0 implies (x * x > 0)
}
```

- How the DSL is declared (verbatim excerpts). The block functions are ordinary, non-inline functions with empty behaviour; the expression-level helpers throw `FormverFunctionCalledInRuntimeException("Function `$offendingFunction` should never be called in runtime.")`. — [Builtins.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Builtins.kt)

```kotlin
fun verify(@Suppress("UNUSED_PARAMETER") vararg predicates: Boolean) = Unit
infix fun Boolean.implies(other: Boolean) = !this || other
fun loopInvariants(@Suppress("UNUSED_PARAMETER") body: () -> Unit) = Unit
fun preconditions(@Suppress("UNUSED_PARAMETER") body: () -> Unit) = Unit
fun <T> postconditions(@Suppress("UNUSED_PARAMETER") body: (T) -> Unit) = Unit
fun <T> forAll(@Suppress("UNUSED_PARAMETER") body: InvariantBuilder.(T) -> Unit): Boolean =
    throw FormverFunctionCalledInRuntimeException("forAll")
fun <T> exists(@Suppress("UNUSED_PARAMETER") body: InvariantBuilder.(T) -> Unit): Boolean =
    throw FormverFunctionCalledInRuntimeException("exists")
fun <T> old(@Suppress("UNUSED_PARAMETER") body: T): T =
    throw FormverFunctionCalledInRuntimeException("old")
```

- The same file declares separation-logic helpers: `acc(path: Any?, permission: Permission? = null): Boolean`, `read()`, `write()`, `data class UniquePred(val data: Any) : Predicate(data)`, `unfold(exp: Predicate, …)` and `fold(exp: Predicate, …)`. — [Builtins.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Builtins.kt)
- Annotations: `@AlwaysVerify` ("verify this function regardless of plugin settings"), `@NeverVerify` ("skip verification even with contracts"), `@NeverConvert` ("skip Viper conversion entirely"), `@Pure` (functions), `@Unique`, `@Borrowed`, `@Manual` ("Disables automatic permission management for the annotated element"), `@DumpExpEmbeddings`. — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md), [Annotations.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Annotations.kt)
- Kotlin contracts are checked against the body. Test (verbatim; `<!NAME!>…<!>` markers are the test framework's expected diagnostics, and `VIPER_TEXT` is the informational dump of the generated Viper). — [returns_booleans.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/testData/diagnostics/verification/contracts/negative/returns_booleans.kt)

```kotlin
@OptIn(ExperimentalContracts::class)
fun <!VIPER_TEXT!>incorrectly_returns_false<!>(): Boolean {
    contract {
        <!UNEXPECTED_RETURNED_VALUE!>returns(true)<!>
    }
    return false
}
```

- Contract effects become Viper postconditions: `returns()` → true, `returns(true/false)` → equality with the return value, `returns(null)`/`returnsNotNull()` → null comparison, conditional effects → implication, `is` predicates → type tests. `callsInPlace` is translated to the constant `true`, so it is not verified. — [ContractDescriptionConversionVisitor.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/ContractDescriptionConversionVisitor.kt)
- Heap specifications with `old` and uniqueness annotations (verbatim test). — [old.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/testData/diagnostics/verification/old.kt)

```kotlin
class C(
    @Unique var field: Int
)

fun <!VIPER_TEXT!>test<!>(@Unique @Borrowed c: C) {
    preconditions {
        c.field == 42
    }
    postconditions<Unit> {
        c.field == 43
    }
    inc(c)
    verify(c == old(c))
}

// TODO: Remove the @NeverConvert once we have uniqueness information.
@NeverConvert
fun inc(@Unique @Borrowed c: C) {
    postconditions<Unit> {
        c.field == old(c.field) + 1
    }
    c.field = c.field + 1
}
```

- Explicit permissions: `class X(@property:Manual var a: Any)` with `preconditions { acc(x.a) }`, `preconditions { acc(x.a, write()) }` and `preconditions { acc(x.a, read()) }`. — [acc_precondition.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/testData/diagnostics/verification/classes/acc_precondition.kt)
- Pure functions usable inside specifications are marked `@Pure`, for example `@Pure fun average(x: Int, y: Int): Int = (x + y) / 2`; before this work SnaKt "currently converts all Kotlin functions to methods, which makes them unusable in specifications". — [Pätzold description, Apr 2025](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Henrik_P%C3%A4tzold_BS_Description.pdf)

#### Supported subset and known soundness holes
- The statement converter handles returns, blocks, `when`, property access, `==` and `===`, comparisons, function calls, local variables, `while`, `break`/`continue`, assignments, smart casts, Boolean operators, `this`, `is`/`as`, anonymous functions, `try`, elvis and safe calls. Literals are limited to `Int`, `Boolean`, `Char`, `String` and `null`; anything else yields "Constant Expression of type … is not yet implemented." Explicitly unsupported: "Throw expressions are not supported.", "Function references are not supported", destructuring (`FirComponentCall` "Not yet implemented"). — [StmtConversionVisitor.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StmtConversionVisitor.kt)
- `==` is translated to a plain equality comparison with the comment `//TODO: replace with call to left.equals()`. — [StmtConversionVisitor.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StmtConversionVisitor.kt)
- Operators exist for `Int` arithmetic and comparison, Boolean logic, `Char` arithmetic, and strings modelled as sequences (`StringLength`, `StringGet`, concatenation). `Int` addition, multiplication and negation map directly to Viper `Add`, `Mul` and `Minus` on Viper's mathematical integers; division and remainder map to Viper `Div` and `Mod` with the added precondition that the divisor is not zero. — [OperatorExpEmbeddings.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/embeddings/expression/OperatorExpEmbeddings.kt)
- Standard-library knowledge is hard-coded for a handful of functions: `List.get` (index within bounds), `List.subList`, `emptyList` (size 0), `Collection.isEmpty`, `MutableList.add` (size + 1). — [StdLibConverter.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StdLibConverter.kt)
- Inline functions and the lambdas passed to them are verified by inlining bodies the plugin can see (test directory `verification/inlining`; issue #583 "Inline calls don't copy plain-variable arguments"). For the standard library, the test directive `REPLACE_STDLIB_EXTENSIONS` "substitutes stdlib functions such as `run` with versions whose bodies the plugin can see". — [docs/developing.md](https://github.com/JetBrains/SnaKt/blob/main/docs/developing.md), [issue list](https://github.com/JetBrains/SnaKt/issues)
- Test inputs cover classes, inheritance, interfaces, property accessors, secondary constructors, non-local returns, recursion, `when`, generics, nullable types, casts, lambdas, safe calls, elvis, `List` and `String` operations, and algorithm examples (binary search, merge sort and quick sort of strings, Z-function). — [test data](https://github.com/JetBrains/SnaKt/tree/main/formver.compiler-plugin/testData/diagnostics)
- Integer overflow is not modelled. Issue #296 "Define sound Kotlin integral arithmetic and overflow semantics" (open, 2026-09-09) states: "A function can therefore verify under SnaKt even though its compiled Kotlin implementation overflows." — [issue #296](https://github.com/JetBrains/SnaKt/issues/296)
- Remainder differs from Kotlin for negative dividends: issue #382 (opened 2026-09-14, closed 2026-09-18) reports that a postcondition `-2 % 3 == -2` fails because `remInts` uses Viper's `Mod`. The `main` branch still maps `RemIntInt` to `Exp.Mod` on the status date. — [issue #382](https://github.com/JetBrains/SnaKt/issues/382), [OperatorExpEmbeddings.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/embeddings/expression/OperatorExpEmbeddings.kt)
- The `assume_unreachable` mode is unsound by construction: issue #301 (open, 2026-09-09) explains that unsupported code is lowered to `inhale false`, so "every later assertion and postcondition succeeds vacuously". — [issue #301](https://github.com/JetBrains/SnaKt/issues/301)
- Exceptions: `try` is modelled by a non-deterministic jump to the catch block, and the thrown value is unknown ("The value is the thrown exception, which we do not know, hence we do not initialise the exception variable."). Issue #306 "Model exceptions with typed control flow and exceptional contracts" is open. — [StmtConversionVisitor.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StmtConversionVisitor.kt), [issue list](https://github.com/JetBrains/SnaKt/issues)
- Termination is not checked: "Viper does not verify (but rather assumes), that functions terminate." Issue #194 "Support `decreases`" (2026-06-26) is open. — [Falter description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Alexander_Falter_BS_Description.pdf), [issue list](https://github.com/JetBrains/SnaKt/issues)
- Other open gaps by issue title: #316 "Model enums and sealed hierarchies as sound finite proof domains", #291 "Carry verified contracts across module boundaries", #288 "`List.get` inside `forAll`/`exists` quantifier bodies is rejected as a purity violation", #211 "Integrate uniqueness / locality checking with specification DSL" (2026-07-20), #496 "Malformed implication produces phase-dependent internal diagnostics", #583 "Inline calls don't copy plain-variable arguments" (2026-10-01). — [issue list](https://github.com/JetBrains/SnaKt/issues)

#### Uniqueness, borrowing and locality
- Motivation in the design note: "Without some way to constrain aliasing, few programs can be verified." and "Kotlin is also a concurrent language, making our job even harder." The note uses Kotlin's own smart-cast rule as the illustration (`class X(var n: Int?)` yields "Smart cast to 'Int' is impossible, because 'x.n' is a mutable property that could have been changed by this time"). — [Uniqueness.md](https://raw.githubusercontent.com/jesyspa/kotlin/formal-verification/plugins/formal-verification/Uniqueness.md)
- Design: "we introduce a system based on the Alias Burying system by Boyland"; "An object reference marked *borrowed* may only be copied to other object references marked borrowed."; borrowing "is a weaker, more generally applicable, form of the `callsInPlace` contract already present in Kotlin." Self-assessment: "Our system outlined above is an MVP that we think will allow some amount of verification, but is not a production-level system." Proposed syntax includes `class Node(var value: @Unique Any?, var next: @Unique Node?)` and `@Borrowed @Unique fun push(value: @Unique Any?)`. — [Uniqueness.md](https://raw.githubusercontent.com/jesyspa/kotlin/formal-verification/plugins/formal-verification/Uniqueness.md)
- Current checker: `@Unique` is read as a FIR type attribute; states form the lattice "`Unique < Unknown < Shared < Moved`"; a control-flow-graph fixpoint tracks access paths; diagnostics cover mismatches, use after move, leaking moved sub-paths and colliding unique arguments. "`@Borrowed` behavior is provided by the locality module". Stated limits: "the parameters of higher-order functions cannot be specified as `@Unique`", and lambdas are visited "as if they were part of the local control flows, which can result in unexpected behavior". — [uniqueness module README](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/uniqueness/README.md)
- How uniqueness feeds the Viper encoding: "Permissions for immutable (val) fields are propagated through "shared" predicates for all variables, while permissions for mutable (var) fields are propagated through separate "unique" predicates which are only available if the variable is unique." The same text says the permission model "is hard to fit with Kotlin, where aliasing is commonplace and guaranteeing objects are not modified by other functions or even threads is usually not possible." — [Pätzold description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Henrik_P%C3%A4tzold_BS_Description.pdf)
- The project lead's research page says the Padova annotation system "is now the basis of how SnaKt handles mutation", and that a formal model of it is in progress. — [uniqueness research page](https://jesyspa.dev/research/uniqueness/)

#### Theses, papers, talks
- Francesco Protopapa, *Verifying Kotlin Code with Viper by Controlling Aliasing*, MSc thesis, University of Padova, academic year 2023–2024 (secondhand: the server returned HTTP 403; the snippet describes "an annotation system for a significant subset of the Kotlin language, designed to provide some formal guarantees on the uniqueness of references" and an encoding of Kotlin into Viper). — [thesis record](https://thesis.unipd.it/handle/20.500.12608/70919)
- Henrik Pätzold, *Advancing Functional Specifications in a Kotlin Verifier*, BSc thesis description, ETH Zürich Programming Methodology group, April 2025: "While Kotlin does not natively provide support for formal verification, JetBrains is developing the SnaKt compiler plugin, which adds such support by implementing a translation from Kotlin to Viper." and "The current implementation of SnaKt performs a naive source-to-target translation, operating on AST nodes in isolation where possible and encoding all runtime values as Viper Refs." — [Pätzold description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Henrik_P%C3%A4tzold_BS_Description.pdf)
- Alexander Falter, *Adding specification functions to a Kotlin verifier*, BSc thesis description, ETH Zürich, October 2025; extension goals are loops in pure functions, scope-local objects as algebraic data types, and termination checks. — [Falter description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Alexander_Falter_BS_Description.pdf)
- Paul Winkler, *Introduction of Algebraic Data Types to a Kotlin Verifier*, ETH Zürich project description, March 2026: plans an `@ADT` annotation for data objects, data classes and sealed interfaces, to "support verifying programs that use data class equality"; notes "Kotlin includes features like sealed hierarchies and immutable classes, but they do not fully correspond to ADTs." It also states the current limit for immutable data structures in specifications: an insert on a persistent tree "cannot be expressed as a pure function, as constructing a new Node requires heap allocation. Consequently, we cannot use PBSTs to represent abstract state in pre- and postconditions." Its first example (verbatim) follows. — [Winkler description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Paul_Winkler_PW_Description.pdf)

```kotlin
fun nonNegProduct(x: Int, y: Int): Int {
    preconditions { (x >= 0 && y >= 0) || (x <= 0 && y <= 0) }
    postconditions<Int> { result -> result >= 0 }

    return x * y
}
```

- Talk: Marco Paganoni (PhD student at USI who interned with the Kotlin team), "Checking Locality and Uniqueness Properties in Kotlin with SnaKt", USI Software Institute, 2026-10-15. The abstract presents a locality checker (a reference does not leak into global state) and a uniqueness checker, and says they could support sound reasoning about heap updates in SnaKt and compiler optimisations. — [USI event page](https://www.usi.ch/it/feeds/36652)
- Project lead's pages: SnaKt is "a Kotlin compiler plugin that we're building to verify Kotlin code"; related work includes a uniqueness type system and formal semantics for Kotlin in Lean. — [research overview](https://jesyspa.dev/research/), [SnaKt page](https://jesyspa.dev/research/snakt/)

#### Using it today
- "At present, we do not distribute any part of the plugin through a central repository. If you would like to use the plugin, clone it and use the `publishToMavenLocal` task to put it in your local repository." Gradle users then apply `kotlin("jvm") version "2.3.0"` and `id("org.jetbrains.kotlin.formver") version "0.1.0-SNAPSHOT"` with `mavenLocal()` as a repository; command-line users run `kotlinc -language-version 2.0 -Xplugin=path-to-plugin.jar myfile.kt`. — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md)
- Gradle configuration goes in a `formver { }` block with the calls `verificationTargetsSelection("all_targets")` ("or "targets_with_contract" (default) — only Kotlin contract { } blocks"), `errorStyle("user_friendly")`, `logLevel("only_warnings")` and `unsupportedFeatureBehaviour("throw_exception")`. — [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)
- A minimal consumer project exists (one commit, 2025-07-08, "Test repository to see that SnaKt can actually be used."). — [snakt-usage-example](https://github.com/jesyspa/snakt-usage-example)
- Issue #290 "Publish versioned, installable SnaKt releases" (open, 2026-09-09): "there is no release workflow, release version source, or published installation path documented for users." — [issue #290](https://github.com/JetBrains/SnaKt/issues/290)

#### Productisation
- The only outward-facing invitation is in the README, which asks interested users and contributors to contact the maintainer and adds: "We are open to supervising bachelor and master theses about this work." — [README](https://github.com/JetBrains/SnaKt/blob/main/README.md)
- Kotlin's public list of language features and proposals has no entry for formal verification, ownership or uniqueness, refinement types or pure functions; the nearest entries are "Support immutability" (exploration, KT-77734) and Rich Errors (exploration, KEEP-0441). — [Kotlin language features and proposals](https://kotlinlang.org/docs/kotlin-language-features-and-proposals.html)

### Inferences
- SnaKt is the closest existing implementation of the intended design, and it is a research vehicle: students and interns add features, the lead owns the architecture, and nothing is published to a repository. A new tool would not be competing with a shipped product, but it would be repeating work unless it deliberately differs (for example sound machine integers, executable debug checks, or a pure-functional subset).
- The repository moved from the lead's personal account to the JetBrains organisation between 2025-09-30 (access date in the Falter description) and March 2026 (Winkler description). That is a signal of continued sponsorship, not of a product plan.
- Running the prover inside a FIR declaration checker means every compilation (and potentially every IDE analysis pass) pays for symbolic execution. The Metaspace failures, the 40 MB shaded jar, the missing timeout and the `AGENTS.md` remark that "Verification is slow" are the practical costs of that choice.
- Because failed proofs are warnings and the default target selection only covers functions that have a `contract { }` block, a default SnaKt build does not fail when a `preconditions`/`postconditions` proof fails. A tool that promises "mathematical truths" needs the opposite defaults.
- The DSL functions are regular functions with lambda parameters and the repository contains no backend (IR) extension, so calls such as `preconditions { … }` stay in the compiled code as no-op calls. The stripping requirement in the intended design is therefore not solved by SnaKt; `kotlin.contracts.contract` shows the zero-cost alternative (an inline function with an empty body, see section 3).
- `postconditions<Int> { result -> … }` needs an explicit type argument because a free-standing no-op function cannot infer the enclosing function's return type. Arrow Analysis avoids this by attaching `post` to the returned expression. A plugin could also supply the result type itself; that is a design decision to make early.
- The three permission-level helpers (`acc`, `fold`, `unfold`) show how quickly a heap-manipulating subset drags separation-logic vocabulary into user code. Restricting a first version to pure functions over immutable values avoids all of it.
- Unbounded `Int`, Viper `Mod` for `%`, structural `==` without `equals()`, ignored `callsInPlace` and `assume_unreachable` are each places where a SnaKt proof can disagree with the running program. They form a ready-made checklist of soundness decisions.

### Gaps
- The Padova thesis PDF and record page returned HTTP 403, so its contents (annotation rules, encoding, evaluation) are known only from snippets and from the ETH descriptions.
- I found no KotlinConf talk, Kotlin blog post, roadmap item or other JetBrains statement about productising SnaKt. Absence of evidence only: internal plans may exist.
- The JetBrains internship listing for SnaKt (higher-order function verification, uniqueness type system) did not render; its text is unverified.
- I did not build or run the plugin, so verification times, error-message quality and the real behaviour on unsupported code are unmeasured. The guide's snippets were not compiled either; two of them (`arr.size()` on an `IntArray`, and `x != 0 implies (…)` without parentheses) look illustrative rather than tested.
- I could not establish what share of the 96 open pull requests is agent-authored, or why issue #382 was closed while `main` still uses `Exp.Mod`.
- No peer-reviewed paper describing SnaKt itself was found; the uniqueness system's formal model is described as in progress.

## 2. Arrow Analysis: how it worked, what it could check, why and when it stopped, and what its authors learned

### Takeaway
Arrow Analysis was a Kotlin 1.x (K1) compiler plugin built on Arrow Meta that checked `pre`, `post`, `invariant` and `require`-in-`init` conditions with an SMT solver through JavaSMT, over basic integer arithmetic and object "fields" only. Its last stable release is 2.0.2 (2022-05-13) and the last commit on `main` is 2023-05-01 at Kotlin 1.8.21; it was never ported to K2, and there is no official discontinuation notice, so it is stalled rather than declared dead.

### Cited Findings

#### Status
- Repository `arrow-kt/arrow-analysis` ("Arrow Analysis Plugin") is not archived; 30 stars, 687 commits, 12 open issues, 5 open pull requests. Last commit on `main`: 2023-05-01 "Fix implicit dependencies for docsJar (#61)"; before that 2023-04-30 "Update Kotlin and Arrow versions (#60)", 2023-03-21 "Updates for Kotlin 1.8 (#56)", then 2022-05-26. — [repository](https://github.com/arrow-kt/arrow-analysis), [commit history](https://github.com/arrow-kt/arrow-analysis/commits/main)
- Releases: last stable `2.0.2` on 2022-05-13; last pre-release `2.0.3-alpha.5` on 2023-05-01. — [releases](https://github.com/arrow-kt/arrow-analysis/releases)
- Build versions on `main`: `kotlin = "1.8.21"`, `arrowMeta = "1.6.2"`, `javaSmt = "3.14.3"`. — [version catalog](https://github.com/arrow-kt/arrow-analysis/blob/main/gradle/projects.libs.versions.toml)
- The documentation is still published on the Arrow site without a deprecation notice; Java support and SARIF output are marked alpha. — [Arrow Analysis documentation](https://arrow-kt.io/ecosystem/analysis/)
- Its foundation, Arrow Meta, last changed on 2024-03-29 ("Upgrade to Kotlin 1.9.21 (#1077)", release 1.6.3-alpha.2). — [arrow-meta repository](https://github.com/arrow-kt/arrow-meta)

#### How it worked
- It was "built on top of the Arrow Meta meta-programming library for the Kotlin compiler" and, per its quick start, "extends the contract mechanism provided by Kotlin". — [old documentation](https://old.arrow-kt.io/docs/analysis/), [quick start](https://arrow-kt.io/ecosystem/analysis/quickstart/)
- Solver: the code creates the solver with `SolverContextFactory.createSolverContext(SolverContextFactory.Solvers.SMTINTERPOL)`; a block that loaded a "z3-turnkey" distribution is commented out in the same file. This contradicts the common description of Arrow Analysis as Z3-based: on `main` the configured solver is SMTInterpol through JavaSMT. — [Solver.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/common/src/main/kotlin/arrow/meta/plugins/analysis/smt/Solver.kt)
- Encoding: every Kotlin object is an SMT integer (`val ObjectFormulaType = FormulaType.IntegerType`), and uninterpreted functions extract its meaning: `int` (object → mathematical integer), `bool`, `dec` (object → rational), `field` (field name × object → object) and `null` (object → Boolean). — [Solver.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/common/src/main/kotlin/arrow/meta/plugins/analysis/smt/Solver.kt)
- Modules: types (the DSL), common, kotlin-plugin, java-plugin, Gradle plugins for both, laws, examples. — [repository](https://github.com/arrow-kt/arrow-analysis)
- Installation was a single Gradle plugin: `id("io.arrow-kt.analysis.kotlin") version "2.0.2"`, shown next to `kotlin("multiplatform") version "1.8.10"`. — [quick start](https://arrow-kt.io/ecosystem/analysis/quickstart/)

#### Specification syntax
- Basic pre- and postcondition (verbatim). — [quick start](https://arrow-kt.io/ecosystem/analysis/quickstart/)

```kotlin
import arrow.analysis.pre
import arrow.analysis.post

fun increment(x: Int): Int {
  pre(x > 0) { "value must be positive" }
  return (x + 1).post({ it > 0 }) { "result is positive" }
}
```

- DSL declarations (verbatim excerpt). The functions are inline and executable: `pre` delegates to the standard library's `require`. — [RefinementDSL.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/types/src/commonMain/kotlin/arrow/analysis/RefinementDSL.kt)

```kotlin
public inline fun pre(predicate: Boolean, msg: Messager): Unit = require(predicate) { msg() }
public inline fun <A> A.post(predicate: Predicate<A>, msg: Messager): A {
  require(predicate(this)) { msg() }
  return this
}
public inline fun <A> post(predicate: Predicate<A>, msg: Messager): Unit {}
public inline fun <A> A.invariant(predicate: Predicate<A>, msg: Messager): A {
  require(predicate(this)) { msg() }
  return this
}
```

- The same file declares `@Pre` and `@Post` annotations with `messages`, `formulae` and `dependencies` string arrays, `@Law`, `@Laws`, `@DoNotLookAtArguments`, and the escape hatches `unsafeCall(call)` and `unsafeBlock { }`. — [RefinementDSL.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/types/src/commonMain/kotlin/arrow/analysis/RefinementDSL.kt)
- Class invariants reuse the standard library: `class Positive(val value: Int) { init { require(value > 0) } }`. — [quick start](https://arrow-kt.io/ecosystem/analysis/quickstart/)
- Mutable variables carry invariants: `var z = 2.invariant({ it > 0 }) { "invariant it > 0" }`, and a loop counter is written `var count = 0.invariant({ it >= 0 }) { "z >= 0" }`. — [mutability documentation](https://arrow-kt.io/ecosystem/analysis/mutability/)
- Specifications for code you do not own are attached as "laws" (verbatim; blank lines may differ from the page). A law body "must follow a very restrictive form: it should only contain `pre` and `post`, and a **single** call to the 3rd-party function." — [laws documentation](https://arrow-kt.io/ecosystem/analysis/laws/)

```kotlin
import arrow.analysis.Law
import arrow.analysis.Laws

@Laws object ListLaws {
  @Law inline fun <T> emptyListLaw(): List<T> =
    emptyList<T>().post({ it.size == 0 }) { "empty list has size 0" }
  @Law inline fun <T> getLaw(index: Int): T {
    pre(index >= 0 && index < this.size) { "index within bounds" }
    return get(index)
  }
  // ... and many more!
}
```

- Abstract members get specifications through a law function in the interface: `@Law fun f_Law(): Int = f().post({ it > 0 }) { "greater than 0" }`. — [types documentation](https://arrow-kt.io/ecosystem/analysis/types/)

#### What it could check
- Call-site precondition failures with concrete counterexamples: "e: pre-condition `value must be positive` is not satisfied in `increment(-1)` -> unsatisfiable constraint: `(-1 > 0)`"; postcondition failures: "e: declaration `increment` fails to satisfy the post-condition: ($result < 0)"; standard-library bounds: `emptyList<Int>().get(2)` yields "pre-condition `index within bounds` is not satisfied in `get(2)`". — [quick start](https://arrow-kt.io/ecosystem/analysis/quickstart/)
- Inconsistent preconditions are reported ("`wat` has inconsistent pre-conditions: (x < 0), (x > 0)"). — [conditions documentation](https://arrow-kt.io/ecosystem/analysis/conditions/)
- Behavioural subtyping: overrides inherit pre- and postconditions and are checked against them ("post-condition `greater than 0` from overridden member is not satisfied"). — [types documentation](https://arrow-kt.io/ecosystem/analysis/types/)
- Reports could be exported as SARIF. — [SARIF documentation](https://arrow-kt.io/ecosystem/analysis/sarif/)

#### Documented limits
- Conditions may use only parameters (including `this`), basic arithmetic, comparisons and Boolean connectives; Boolean functions cannot be called inside conditions; `when` is supported only without a subject; messages must be constant strings. — [conditions documentation](https://arrow-kt.io/ecosystem/analysis/conditions/)
- Only "fields" (properties and zero-argument methods such as `size` and `isNotEmpty()`) are understood on objects; there are no quantifiers, so `filter` and similar collection operations are opaque. The documentation recommends value-class wrappers such as `Positive` and `NonEmptyList` and cites LiquidHaskell-style refinement types as the model for a planned feature. — [wrappers documentation](https://arrow-kt.io/ecosystem/analysis/wrappers/)
- Mutability is supported inside functions only, not for class state, and the analysis cannot express that a `for` loop runs `size` times. — [mutability documentation](https://arrow-kt.io/ecosystem/analysis/mutability/)
- A maintainer said in the Kotlin Slack that "there is currently no "Higher Order Support"" (secondhand). — [Kotlin Slack archive](https://slack-chats.kotlinlang.org/t/13864841/)
- Open defects left behind: #52 "OutOfMemoryError at …SolverState.addConstraint" (2022-11-04), #65 ClassCastException (2023-09-20), #67 "NoSuchMethod error during compileKotlin" (2024-02-01). — [issue tracker](https://github.com/arrow-kt/arrow-analysis/issues)

#### Why it stalled
- Issue #55 "update to K2 compiler" was opened on 2023-01-06 by a maintainer and is still open with no comments. It says the migration to the new frontend is difficult because the plugin's technique of rewinding the analysis phase is not available there, and names errors-as-you-type in the IDE as the benefit. — [issue #55](https://github.com/arrow-kt/arrow-analysis/issues/55)
- Maintainer statements in the Kotlin Slack (secondhand): in 2023, "We have pending updating Arrow Analysis to the new K2 compiler frontend. Also heads up Arrow Analysis is highly experimental." and "our current plan with analysis is wait for K2 FIR to come stable because it's supposed to work directly with the IDE". — [Kotlin Slack archive, 2023](https://slack-chats.kotlinlang.org/t/9067485/)
- Later statement, reported as May 2025 (secondhand): "As for Arrow Analysis it needs to be ported to FIR last I checked and still relies on rewinding the entire analysis phase in its current implementation." and "Meta is kinda dead because it's near-impossible to provide some of the same APIs". — [Kotlin Slack archive, 2025](https://slack-chats.kotlinlang.org/t/28523695/)
- Early announcements called it an "experimental plugin to bring SMT analysis capabilities to Kotlin", confirmed "pre() is just calling require", and mentioned being "blocked by one of our dependencies, java-smt" in November 2021 (secondhand). — [release announcement thread](https://slack-chats.kotlinlang.org/t/497733/), [follow-up thread](https://slack-chats.kotlinlang.org/t/497693/)

#### Talks
- "Super-charge your build with Arrow Analysis", Alejandro Serrano Mena, Kotlin Dev Day, published 2022-05-30. — [Arrow blog post with video](https://arrow-kt.io/community/blog/2022/05/30/super-charge-build-arrow-analysis/)
- Talking Kotlin episode "Turbocharging Kotlin: Arrow Analysis, Optics & Meta", June 2022. — [Talking Kotlin](https://talkingkotlin.com/turbocharging-kotlin-arrow-analysis-optics-meta)

### Inferences
- The cause of the stall is architectural, not conceptual: the plugin depended on K1 internals through Arrow Meta, and K2 became the default compiler in Kotlin 2.0. Kotlin 1.8.21 is the last compiler it was built against, so it cannot be used in a current project.
- The executable DSL is the notable design difference from SnaKt. `pre(cond) { msg }` mirrors `require(cond) { msg }` exactly, so the same call is a runtime check and a proof obligation. That matches the "a debug build could assert these things" idea, at the cost of always executing unless stripped.
- The `@Pre`/`@Post` annotations with string `formulae` look like the mechanism for carrying checked conditions across module boundaries in compiled metadata. SnaKt has the same problem open as issue #291, so any new design needs an answer for libraries.
- The `@Law` mechanism is a cheap, user-extensible way to specify the standard library and third-party code, in contrast to SnaKt's hard-coded `StdLibConverter`.
- Like SnaKt, Arrow Analysis modelled `Int` as a mathematical integer and decimals as rationals, so neither tool proved facts about 32-bit wrap-around or IEEE floating point.
- Staying within quantifier-free arithmetic plus uninterpreted field functions made the tool fully automatic, and also made it unable to say anything useful about collections. This is the trade-off a first version has to choose deliberately.

### Gaps
- No write-up by the authors on lessons learned was found; the statements above are short chat messages known only through snippets (the Slack archive blocked direct access).
- There is no official end-of-life notice, so "discontinued" is an inference from three and a half years without commits on `main` and the open K2 issue.
- I did not confirm how `@Pre`/`@Post` formula annotations are produced and consumed, or which Kotlin targets (JVM only, or multiplatform) were actually checked.
- I did not verify whether earlier releases shipped Z3; only the current `main` source was read.

## 3. Kotlin contracts (`kotlin.contracts.contract { ... }`): implementation of the DSL, expressiveness, trust model, stabilisation status and 2025–2026 evolution

### Takeaway
`contract { }` is an empty inline standard-library function whose lambda is never executed; the compiler recognises it as the first statement of a function, turns it into "effects" stored in metadata, and uses them at call sites for smart casts and initialisation analysis. Contracts have been experimental for user code since Kotlin 1.3 (2018) and still are in Kotlin 2.5.0 (2026-12-02); they gained new experimental effect forms in 2.2.20 and 2.4.0; and the compiler does not prove `returns … implies` contracts (a warning-level prototype check existed in 2.0–2.2 and is absent from 2.3.0 onward), while `callsInPlace` gets a warning-level body check.

### Cited Findings

#### How the DSL is implemented
- Declaration (verbatim). — [ContractBuilder.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)

```kotlin
@ContractsDsl
@ExperimentalContracts
@InlineOnly
@SinceKotlin("1.3")
@Suppress("UNUSED_PARAMETER")
public inline fun contract(builder: ContractBuilder.() -> Unit) { }
```

- Its documentation comment states: "The contract description must be at the beginning of a function and have at least one effect. Only the top-level functions can have a contract for now." — [ContractBuilder.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)
- The design proposal (KEEP, author Dmitry Savvinov) explains that the `contract` call is never evaluated and is processed specially by the compiler, that it must be the first statement (so expression-bodied functions cannot have one), that the binary metadata format is stable while the source syntax is not, and that formal verification is an explicit non-goal. Open questions listed there include inheritance, verification of contracts, inference, and user-defined effects. — [KEEP: Kotlin Contracts](https://github.com/Kotlin/KEEP/blob/3490e847fe51aa6deb869654029a5a514638700e/proposals/kotlin-contracts.md)
- The standard library uses the mechanism itself, for example in `require` (verbatim). — [Preconditions.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/util/Preconditions.kt)

```kotlin
@kotlin.internal.InlineOnly
public inline fun require(value: Boolean, lazyMessage: () -> Any): Unit {
    contract {
        returns() implies value
    }
    if (!value) {
        val message = lazyMessage()
        throw IllegalArgumentException(message.toString())
    }
}
```

#### What it can express
- `ContractBuilder` members: `returns()`, `returns(value: Any?)` ("The possible values of [value] are limited to `true`, `false` or `null`."), `returnsNotNull()`, and `callsInPlace(lambda, kind: InvocationKind = InvocationKind.UNKNOWN)` with kinds `AT_MOST_ONCE`, `AT_LEAST_ONCE`, `EXACTLY_ONCE`, `UNKNOWN`. — [ContractBuilder.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)
- The two supported uses when the feature was introduced: "Improving smartcasts analysis by declaring the relation between a function's call outcome and the passed arguments values" and "Improving the variable initialization analysis in the presence of higher-order functions". Example: `contract { returns(false) implies (this@isNullOrEmpty != null) }`. — [What's new in Kotlin 1.3](https://kotlinlang.org/docs/whatsnew13.html)
- The KEEP restricts the condition after `implies` to null checks, type checks and Boolean combinations of them. — [KEEP: Kotlin Contracts](https://github.com/Kotlin/KEEP/blob/3490e847fe51aa6deb869654029a5a514638700e/proposals/kotlin-contracts.md)
- Newer experimental members in the same file: `infix fun Boolean.implies(value: ReturnsNotNull)` and `infix fun <R> Boolean.holdsIn(lambda: Function<R>)` (`@ExperimentalExtendedContracts`, marked `@SinceKotlin("2.2")` with the comment "Technically 2.2.20"), `returnsResultOf(lambda)` (`@SinceKotlin("2.4")`), and `returnsParameter(value)` (`@SinceKotlin("2.5")`, "currently used by the Kotlin's return value checker"). — [ContractBuilder.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)

#### Trusted, mostly not verified
- "Also please note that currently the Kotlin compiler does not verify contracts, so it's the responsibility of the programmer to write correct and sound contracts." — [What's new in Kotlin 1.3](https://kotlinlang.org/docs/whatsnew13.html)
- The K2 diagnostics list on `master` contains two contract-related body checks as warnings, `WRONG_INVOCATION_KIND` (parameters `declaration`, `requiredRange`, `actualRange`) and `LEAKED_IN_PLACE_LAMBDA`, plus the errors `ERROR_IN_CONTRACT_DESCRIPTION` and `CONTRACT_NOT_ALLOWED` for malformed or misplaced contracts. — [FirDiagnosticsList.kt on master](https://github.com/JetBrains/kotlin/blob/master/compiler/fir/checkers/checkers-component-generator/src/org/jetbrains/kotlin/fir/checkers/generator/diagnostics/FirDiagnosticsList.kt)
- A JetBrains paper describes the `callsInPlace` implementation as two passes: "a simple dataflow analysis on function bodies checks that they respect the contract declared in their signature", and a call-site pass that uses the contract. — [Chartreux preprint, VSTTE 2026](https://fmcad.org/FMCAD26/vstte/preprints/paper-27.pdf)
- A warning `WRONG_IMPLIES_CONDITION` is declared in the diagnostics list at tags `v2.0.0` and `v2.2.0` and is absent at `v2.3.0`, `v2.4.0`, `v2.5.0` and `master`. — [v2.2.0 list](https://github.com/JetBrains/kotlin/blob/v2.2.0/compiler/fir/checkers/checkers-component-generator/src/org/jetbrains/kotlin/fir/checkers/generator/diagnostics/FirDiagnosticsList.kt), [v2.3.0 list](https://github.com/JetBrains/kotlin/blob/v2.3.0/compiler/fir/checkers/checkers-component-generator/src/org/jetbrains/kotlin/fir/checkers/generator/diagnostics/FirDiagnosticsList.kt)
- A Kotlin team member wrote in 2023 that "Contracts verification was added to K2 as a prototype and wasn't properly tested, so such reports will be quite valuable" (secondhand). — [Kotlin Slack archive](https://slack-chats.kotlinlang.org/t/15510944/tried-again-k2-and-i-m-getting-the-following-warnings-what-d)
- The same paper warns that these compiler analyses carry no guarantee: "the implementation of these analyses carries no guarantees, and the soundness of their behavior is not immediately obvious", and "under conditions of mutability or potential aliasing, the analysis can be rendered unsound". — [Chartreux preprint](https://fmcad.org/FMCAD26/vstte/preprints/paper-27.pdf)
- SnaKt fills the gap from outside the compiler: it proves `returns`-style contracts against the body and reports `UNEXPECTED_RETURNED_VALUE` or `CONDITIONAL_EFFECT_ERROR`. — [returns_booleans.kt test](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/testData/diagnostics/verification/contracts/negative/returns_booleans.kt)

#### Stabilisation status
- Contracts in the standard library have been stable to consume since 1.3: "This part of contracts is stable, meaning that you can benefit from the improved analysis right now without any additional opt-ins". Declaring your own was experimental: "this feature is experimental, as the current syntax is in a state of early prototype and will most probably be changed." — [What's new in Kotlin 1.3](https://kotlinlang.org/docs/whatsnew13.html)
- Still experimental in 2026: "Kotlin contracts are Experimental. To opt in, add the `@OptIn(ExperimentalContracts::class)` annotation when declaring a function with a contract." A 2026 JetBrains paper puts it as "Function contracts have been an experimental Kotlin feature since 2018". — [What's new in Kotlin 2.4.0](https://kotlinlang.org/docs/whatsnew24.html), [Chartreux preprint](https://fmcad.org/FMCAD26/vstte/preprints/paper-27.pdf)
- The public feature list has no entry for stabilising contracts. — [Kotlin language features and proposals](https://kotlinlang.org/docs/kotlin-language-features-and-proposals.html)
- A Kotlin team member's summary (secondhand, undated): "some contracts are being slowly moved toward stable, but we don't have any established roadmap for all of the contracts". — [Kotlin Slack archive](https://slack-chats.kotlinlang.org/t/34471978/)

#### Evolution in 2025–2026
- Kotlin 2.2.20 (2025-09-10), all experimental and flag-gated: generics in contract type assertions; contracts inside property accessors and specific operator functions (`invoke`, `contains`, `rangeTo`, `rangeUntil`, `componentN`, `iterator`, `unaryPlus`, `unaryMinus`, `not`, `inc`, `dec`) with `-Xallow-contracts-on-more-functions`; `(encoded != null) implies (returnsNotNull())` with `-Xallow-condition-implies-returns-contracts`; `condition holdsIn block` with `-Xallow-holdsin-contract`. — [What's new in Kotlin 2.2.20](https://kotlinlang.org/docs/whatsnew2220.html)
- Kotlin 2.4.0 (2026-07-14): experimental `returnsResultOf()` with `-Xallow-returns-result-of`. — [What's new in Kotlin 2.4.0](https://kotlinlang.org/docs/whatsnew24.html)
- Kotlin 2.5.0 (2026-12-02): no contracts section. The unused return value checker became stable, and the experimental "full value classes" feature shows `init { require(start <= end) }` as the idiom for value-class invariants. — [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)
- Data-flow-based exhaustiveness checking is listed as stable since 2.3.0. — [Kotlin language features and proposals](https://kotlinlang.org/docs/kotlin-language-features-and-proposals.html)

### Inferences
- Contracts prove that the "special first statement, never executed, read by the compiler" pattern is accepted Kotlin style and costs nothing at run time. A `requires { }`/`ensures { }` library can copy the mechanics: an inline function with an empty body leaves no bytecode, and a plugin reads the lambda from the frontend tree.
- Contracts are a facts-for-the-type-checker language, not a specification language. They cannot state arithmetic relations, relate the result to the arguments beyond true, false, null and not-null, or mention old state. A verifier needs its own condition language and can treat contracts as extra postconditions, as SnaKt does.
- The appearance and removal of `WRONG_IMPLIES_CONDITION` suggests that JetBrains tried a lightweight data-flow check of `implies` conditions inside the compiler and withdrew it. I found no stated reason; the natural reading is that a sound and complete check needs more than the compiler's data-flow framework.
- A verifying plugin could offer a concrete benefit to today's Kotlin users without any new syntax: proving that hand-written contracts are true, which the compiler does not do.
- Eight years of experimental status mean that a tool should not rely on the contract source syntax remaining unchanged, and should not expect official extension points for user-defined effects.
- The documentation comment "Only the top-level functions can have a contract for now" conflicts with the 2.2.20 notes that extend contracts to accessors and operators; the comment is probably stale.

### Gaps
- I could not find the commit or issue that removed `WRONG_IMPLIES_CONDITION`, so the reason is unknown.
- Whether compiler plugins can contribute their own effects to the compiler's data-flow analysis (so that a proved `ensures` could drive smart casts) was not investigated; it belongs to the K2 plugin API research.
- The Slack statements on stabilisation are snippets without dates or full context.
- The KEEP facts are from a summarised reading of the proposal, not verbatim quotes.

## 4. Other efforts: refinement types, KSMT, USVM/UnitTestBot, bytecode-level verifiers, KeY/OpenJML, formal semantics, and 2026 newcomers

### Takeaway
Outside SnaKt there is no maintained source-level deductive verifier or refinement-type checker for Kotlin. What exists is infrastructure (KSMT, USVM), bytecode-level tools that accept Kotlin because it compiles to JVM bytecode (ESBMC-Jimple, the 2026 newcomer bmc4j on JBMC, ByteBack), runtime "refined type" libraries, and early formal-semantics work in Lean at JetBrains (Chartreux).

### Cited Findings

#### Refinement or liquid types
- No K2 plugin implementing refinement types was found. The long-running request is a 2018 forum thread ("Has the Kotlin team thought about introducing Refinement Types?", proposing types like `Int :: { it >= 0 }`); the replies on its first page are community workarounds with runtime validation, and none is from the Kotlin team. — [Kotlin forum thread, 2018-10-09](https://discuss.kotlinlang.org/t/refinement-types/9753)
- `krefty` is a runtime library pairing a value with a predicate; last release 0.5.0 on 2023-05-28 and last commit 2023-12-24. — [krefty repository](https://github.com/ustitc/krefty)
- An earlier Arrow Meta "refined types" plugin for K1 existed and is the predecessor of Arrow Analysis. — [design gist](https://gist.github.com/raulraja/a40b9a9fb3c381ec3281afac77f326d3)
- Arrow Analysis recommended value-class wrappers with `init { require(...) }` as its substitute for refinement types. — [Arrow Analysis wrappers documentation](https://arrow-kt.io/ecosystem/analysis/wrappers/)
- `Kondition` is a work-in-progress K2 compiler plugin that turns range annotations such as `@Ranged(0, 10) value: Int` into generated runtime `require` checks; last commit 2025-10-08, 19 stars. It checks at run time, not statically. — [Kondition repository](https://github.com/kitakkun/Kondition)

#### KSMT (solver API in Kotlin)
- "Meet the unified Kotlin/Java API for various SMT solvers." Supports Z3, Bitwuzla, Yices2 and cvc5; theories include bit-vectors, arrays, IEEE floating point, uninterpreted functions and arithmetic; offers a portfolio mode, solvers running in a separate process, and a simplifier that "implements more than 200 rules". Apache-2.0. Release 0.6.7 on 2026-08-11, after commits "Upgrade Z3 to 5.0.0 (#178)" and "Upgrade cvc to 1.3.4 (#179)" on 2026-08-07. Coordinates: `io.ksmt:ksmt-core:0.6.7`, `io.ksmt:ksmt-z3:0.6.7`. — [KSMT repository](https://github.com/UnitTestBot/ksmt)

#### USVM and UnitTestBot (symbolic execution)
- USVM is "a powerful symbolic execution core designed for analysis of programs in multiple programming languages"; the JVM-bytecode engine is the mature one, built on KSMT; "In future, USVM will be the default code analysis engine in UnitTestBot for Java". Last commit on `main` 2026-11-01. Its README does not name Kotlin. — [USVM repository](https://github.com/UnitTestBot/usvm)
- UnitTestBot for Java describes itself as automated unit test generation that combines a symbolic execution engine with fuzzing; its README describes Java only. — [UTBotJava repository](https://github.com/UnitTestBot/UTBotJava)

#### Bytecode-level verifiers applied to Kotlin
- ESBMC-Jimple (ISSTA 2022) calls itself "the first model checker for verifying Kotlin programs through the Jimple intermediate representation": Kotlin is compiled to bytecode, Soot produces Jimple, and the ESBMC bounded model checker verifies safety properties using a model of the Kotlin standard library. — [arXiv 2206.04397](https://arxiv.org/abs/2206.04397)
- bmc4j (new in 2026) describes itself as "a easy to use formal verification tool set for Kotlin (and Java)" and, in its README, "Prove your Kotlin (or Java) code correct for *every* input — as easily as writing a JUnit test." It is "Powered by JBMC" (a bounded model checker) and "targets the **JVM**: **Kotlin** (2.0–2.4) and **Java** (17–25) are the verified, first-class languages — it analyses the bytecode, so your build doesn't change beyond the one plugin." Releases v0.5.0 (2026-06-10) to v0.7.0 (2026-06-17); last commit 2026-06-21; 16 stars; Apache-2.0; "bmc4j is pre-1.0 (`0.x`) and under active development". — [bmc4j repository](https://github.com/bmc4j/bmc4j), [bmc4j README](https://github.com/bmc4j/bmc4j/blob/main/README.md)
- bmc4j proofs are JUnit-style test methods over symbolic values, and they reuse `require` in constructors as the definition of the input domain (verbatim excerpt from the README). — [bmc4j README](https://github.com/bmc4j/bmc4j/blob/main/README.md)

```kotlin
@JvmInline
value class Score(val value: Int) { init { require(value in 1..100) } }  // the domain, once

class GradeBandProofs {

    @BmcProof
    fun `Score invariant holds`() {
        val s = assumeValid { Score(anyInt()) } // run the constructor over ALL ints
        check(s.value in 1..100)                 // checks the invariant is never violated
    }

    @BmcProof
    fun `gradeBand never throws for any Score`() {
        val score = assumeValid { Score(anyInt()) } // require(...) folded into the domain —
        gradeBand(score.value)                       // no duplicated assume, proven for every Score
    }
```

- bmc4j's stated limits: "Bounded, not unbounded. Loops unwind to `unwind`; proofs hold *within* the bound"; a proof is "verified", "refuted" or "UNKNOWN"; "Solver time can blow up on specific shapes — symbolic multiply/divide/modulo and long symbolic strings are the classic ones"; not recommended for I/O and frameworks, "float-heavy numerics (IEEE-754 is slow in a SAT solver — prefer integer models)" and unbounded structures; "Concurrency: out of scope, by design", with coroutine concurrency "not modeled" and Lincheck named as the complementary tool. — [bmc4j README](https://github.com/bmc4j/bmc4j/blob/main/README.md)
- ByteBack (Paganoni and Furia, USI) is a deductive verifier that works on JVM bytecode and translates it, through an intermediate representation called Vimp, to the Boogie verification language; specifications are written at source level with a library. Its second paper states that it can verify exceptional behaviour in Java, Scala and Kotlin programs. One author later worked on SnaKt's locality and uniqueness checkers. — [arXiv 2409.20071](https://arxiv.org/abs/2409.20071), [arXiv 2409.20056](https://arxiv.org/abs/2409.20056), [USI talk page](https://www.usi.ch/it/feeds/36652)

#### KeY and OpenJML
- Both are Java tools driven by JML specifications: KeY is a framework for specifying and verifying Java programs with JML, and OpenJML implements JML on top of OpenJDK. A search for a Kotlin frontend for either returned nothing. — [KeY experience report, arXiv 1811.10818](https://arxiv.org/abs/1811.10818), [OpenJML paper, arXiv 1404.6608](https://arxiv.org/abs/1404.6608)

#### Formal semantics and type-system research
- The Kotlin language specification (Kotlin/Core, by Marat Akhin and Mikhail Belyaev) is a prose document, not a mechanised semantics. — [Kotlin language specification](https://kotlinlang.org/spec/)
- "Chartreux: Towards Verified Dataflow Analyses for Kotlin" (Jacopo Moretti and Marcin Wojnarowski, JetBrains; VSTTE 2026 preprint) is a Lean framework with mechanised soundness proofs for "nullability with consequents (modelling Kotlin's flow-sensitive typing with implications) and calls-in-place lambda contracts" on small model languages. It lists as future work "formalizing part of Kotlin, and showing correspondence between regular small-step semantics and the CFG execution", and observes that "In a real-world compiler, aliasing, exceptions, and other runtime dangers are real sources of hidden unsoundness". — [Chartreux preprint](https://fmcad.org/FMCAD26/vstte/preprints/paper-27.pdf)
- "Kotlin's Type System is (Also) Unsound" (Kinsbruner, Peleg, Itzhaky; 2024-08-20) gives a counterexample to type soundness that uses declaration-site variance. — [arXiv 2408.10804](https://arxiv.org/abs/2408.10804)
- A JetBrains Research author publishes a set of proposals ("A Blueprint") for Kotlin extensions meant to "enable enforcing correctness-by-construction and verifiable contract programming", including a paper on controlling purity. These are proposals without a tool or timeline. — [author's site](https://akuklev.github.io)

#### Newcomers and non-findings in 2026
- New in 2026: bmc4j (first releases June 2026), the Chartreux preprint, and SnaKt's quantifier, locality and packaging work. — [bmc4j repository](https://github.com/bmc4j/bmc4j), [Chartreux preprint](https://fmcad.org/FMCAD26/vstte/preprints/paper-27.pdf), [SnaKt commits](https://github.com/JetBrains/SnaKt/commits/main)
- A search for tools that translate Kotlin to Dafny, Lean or Coq, or for Kotlin verification pipelines driven by language models, found none; the nearest hit was a TypeScript tool, which is out of scope here. — [search result example: Quint guide to formal verification tools](https://quint.sh/guides/formal-verification-tools)
- A public repository holds an applicant's solution to a JetBrains task titled "Formal verification framework for Kotlin" (a symbolic execution tree, built with Kotlin 1.7.10). — [repository](https://github.com/gabryon99/jb-kotlin-verification-framework)

### Inferences
- The bytecode route (JBMC, ESBMC, ByteBack) gets precise machine arithmetic and exception control flow for free, and loses the source-level view: inlined lambdas, default arguments, null checks and `when` are already lowered, and specifications must survive compilation. The source route (SnaKt, Arrow Analysis) is the reverse. The intended compiler plugin is on the source route, where only SnaKt is alive.
- KSMT is the obvious solver layer for a plugin written in Kotlin: it is maintained, Apache-licensed, runs solvers out of process (which sidesteps the class-loading and memory problems SnaKt reports with an in-process Scala verifier), and supports bit-vectors for exact `Int` semantics.
- bmc4j's use of `require` in value-class constructors as the single definition of a domain is a pattern worth aligning with: one source of truth for runtime validation and for the prover.
- With no mechanised Kotlin semantics available, any Kotlin verifier's soundness claim is relative to its own informal reading of the specification and of platform behaviour.
- Nobody has shipped refinement types for Kotlin; value classes with checked constructors are the community's stand-in, and Kotlin 2.5's experimental "full value classes" strengthens that idiom.

### Gaps
- KeY and OpenJML applicability was checked only by search; I did not test whether either can be pointed at decompiled or compiled Kotlin.
- The current state of ESBMC's Kotlin/Jimple frontend and of ByteBack's repository was not checked; the dates given are publication dates.
- USVM's and UnitTestBot's actual behaviour on Kotlin bytecode is undocumented in their READMEs and was not tested.
- The Chartreux artifact repository named in the paper was not opened.
- The Kotlin forum thread on refinement types has later pages that were not read.

## 5. Design-by-contract conventions in Kotlin: standard-library functions, third-party libraries, what to align with, and which names clash

### Takeaway
Kotlin's established vocabulary is `require` (arguments, `IllegalArgumentException`), `check` (state, `IllegalStateException`), `requireNotNull`/`checkNotNull`, `error`, and JVM-only `assert`; all take the condition as a Boolean first argument and an optional trailing lambda that produces the failure message, and the first four carry compiler contracts. A block-style `require { … }` would reuse the best-known name with the lambda in the opposite role, so prior tools chose other names: `pre`/`post`/`invariant` (Arrow Analysis) and `preconditions`/`postconditions`/`loopInvariants`/`verify` (SnaKt).

### Cited Findings

#### Standard library
- `require(value: Boolean)` and `require(value: Boolean, lazyMessage: () -> Any)` throw `IllegalArgumentException` (default message "Failed requirement."); `check(value: Boolean[, lazyMessage])` throws `IllegalStateException` ("Check failed."); `requireNotNull(value: T?[, lazyMessage]): T` and `checkNotNull` return the non-null value and declare `returns() implies (value != null)`; `error(message: Any): Nothing` throws `IllegalStateException`. All are `inline`. — [Preconditions.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/util/Preconditions.kt)
- Official guidance on when to use which: `require()` "Checks user input validity", `check()` "Checks object or variable state validity", `error()` "Indicates an illegal state or condition". "The `require()` function allows the compiler to perform smart casting." — [Kotlin documentation: Exceptions](https://kotlinlang.org/docs/exceptions.html)
- Canonical usage: `require(count >= 0) { "Count must be non-negative. You set count to $count." }`. — [Kotlin documentation: Exceptions](https://kotlinlang.org/docs/exceptions.html)
- `assert` on the JVM evaluates its body only when assertions are enabled: the check is guarded by `_Assertions.ENABLED`, and the documentation comment refers to runtime assertions "enabled on the JVM using the *-ea* JVM option". — [AssertionsJVM.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/jvm/src/kotlin/util/AssertionsJVM.kt)
- Invariants are conventionally written as `require` calls in `init` blocks: the Kotlin 2.5.0 notes on experimental full value classes use `init { require(start <= end) }`, and Arrow Analysis and bmc4j both read such blocks as the invariant of the type. — [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html), [Arrow Analysis quick start](https://arrow-kt.io/ecosystem/analysis/quickstart/), [bmc4j documentation](https://bmc4j.github.io/docs/)
- The compiler-level `contract { }` call must be the first statement of the function. — [ContractBuilder.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)

#### Names used by verification tools
- Arrow Analysis: `pre(predicate: Boolean, msg)`, `value.post({ predicate }, msg)`, `value.invariant({ predicate }, msg)`, annotations `@Law`/`@Laws`, escape hatches `unsafeCall`/`unsafeBlock`. The signature of `pre` deliberately matches `require(condition) { message }`. — [RefinementDSL.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/types/src/commonMain/kotlin/arrow/analysis/RefinementDSL.kt)
- SnaKt: `preconditions { }`, `postconditions<T> { result -> }`, `loopInvariants { }`, `verify(vararg predicates: Boolean)`, `forAll<T> { }`, `exists<T> { }`, `old(expr)`, and a top-level `infix fun Boolean.implies(other: Boolean)`. — [Builtins.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Builtins.kt)
- The word `implies` is already used inside `kotlin.contracts` (`returns() implies value`, and since 2.2.20 `Boolean.implies(ReturnsNotNull)`). — [Preconditions.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/util/Preconditions.kt), [ContractBuilder.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)
- Infix helpers have a precedence trap. Kotlin states that "an infix function call's precedence is higher than that of the boolean operators `&&` and `||`, `is` - and `in`-checks, and some other operators" (for example "`a && b xor c` is equivalent to `a && (b xor c)`"). SnaKt's issue #496 "Malformed implication produces phase-dependent internal diagnostics" concerns such an implication; the SnaKt guide parenthesises both operands in one example and writes `x != 0 implies (x * x > 0)` in another. — [Kotlin documentation: Functions](https://kotlinlang.org/docs/functions.html), [SnaKt issue list](https://github.com/JetBrains/SnaKt/issues), [SPECIFICATIONS.md](https://github.com/JetBrains/SnaKt/blob/main/SPECIFICATIONS.md)
- bmc4j uses `@BmcProof` test functions with `assumeValid { }`, `anyInt()` and the standard `check(...)` as the proof goal. — [bmc4j documentation](https://bmc4j.github.io/docs/)

#### Third-party runtime contract libraries
- `infosmid-org/design-by-contract` (Kotlin Multiplatform, v1.0.0, last commit 2026-10-28, Apache-2.0) offers `precondition(Boolean, …)`, `preconditionNotNull`, `preconditionFailed`, lazy `precondition(() -> Boolean, …)`, the matching `postcondition…` functions, `HasInvariant.checkInvariant(…)`, and global switches `Dbc.preconditions`, `Dbc.postconditions`, `Dbc.invariants`. — [design-by-contract repository](https://github.com/infosmid-org/design-by-contract)
- `vlsi/kotlin-argument-expression` is a compiler plugin that passes the source text of an argument expression to `require`-style functions for better messages. — [kotlin-argument-expression repository](https://github.com/vlsi/kotlin-argument-expression)
- `Kondition` generates `require` checks from annotations at compile time. — [Kondition repository](https://github.com/kitakkun/Kondition)
- An early Kotlin forum discussion of language-level design by contract exists and led to no language feature. — [Kotlin forum thread](https://discuss.kotlinlang.org/t/design-by-contract-dbc-design-considerations/1321)

### Inferences
- Name clash, precisely: the standard overloads are `require(value: Boolean)` and `require(value: Boolean, lazyMessage: () -> Any)`. A library function `require(block: () -> Boolean)` has a distinct signature, so `require { x > 0 }` would resolve to it, but `require(x > 0) { "msg" }` and `require { x > 0 }` would then sit side by side with the trailing lambda meaning "message" in one and "condition" in the other. This is a readability and review hazard more than a compiler error. The resolution claim is my reading of the signatures and should be confirmed with a small experiment.
- `requires`/`ensures` (with the final "s") avoid the clash, read as specification rather than as a runtime check, and have no standard-library counterpart for `ensures` to collide with. `pre`/`post` (Arrow) and `preconditions`/`postconditions` (SnaKt) are the other proven choices. Reusing SnaKt's names in a different package would make code look portable between tools while behaving differently.
- Worth aligning with: (a) conditions at the very start of the function body, as `contract { }` already requires; (b) `init { require(...) }` as the source of class and value-class invariants, as Arrow Analysis and bmc4j do; (c) treating an existing leading `require(cond)` as a precondition that is checked at run time and assumed afterwards, since its contract `returns() implies value` already tells the compiler exactly that; (d) `check(...)` as the natural spelling of an in-body assertion to prove.
- Three runtime-cost models exist in the prior art: always executed (Arrow's `pre` delegates to `require`), never executed and absent from bytecode (`contract`, an inline function with an empty body), and never meaningfully executed but still called (SnaKt's non-inline no-ops). The intended "no assertion in release, optional assertion in debug, stripped for performance" needs the second model by default plus a plugin or build switch that rewrites the calls into `require`/`check` for debug builds.
- A top-level `implies` helper is convenient but collides conceptually with the contracts DSL and has infix-precedence pitfalls; a documented convention of full parenthesisation, or a diagnostic for unparenthesised use, would avoid SnaKt's issue #496.
- Kotlin's convention distinguishes argument errors (`IllegalArgumentException`) from state errors (`IllegalStateException`). A debug mode that turns `requires` into `require` and `ensures` into `check` would follow it.

### Gaps
- I did not compile an experiment to confirm overload resolution and diagnostics for a user-defined `require { }` next to the standard overloads, or whether Kotlin 2.5's stable unused-return-value checker flags bare Boolean statements inside SnaKt-style blocks.
- Maintenance status of `spoptchev/kotlin-preconditions` and other small runtime libraries was not verified.
- No survey data on how widely `require`/`check` versus third-party contract libraries are used was found.

## 6. Which Kotlin language features matter for a verifier, and how hard is each?

### Takeaway
The cheap parts are those Kotlin already makes static: `val`s, nullability, sealed hierarchies with exhaustive `when`, final-by-default classes, statically dispatched extension functions and default arguments. The expensive parts are exact machine arithmetic, any mutable heap state reachable through aliases or threads (which is also where Kotlin's own smart casts give up), user-defined `equals`, open and overridden members, non-inline higher-order functions, exceptions, collections behind read-only interfaces, Java interop, and platform differences across Kotlin Multiplatform.

### Cited Findings

#### Integers: 32-bit and 64-bit arithmetic
- `Int` is 32 bits and `Long` 64 bits. On overflow "the result wraps around because the value no longer fits in `Int`" (`2147483647 + 1` prints `-2147483648`), and "The compiler does not automatically produce an error when integer overflow occurs." Negating `Int.MIN_VALUE` yields `Int.MIN_VALUE`. — [Kotlin documentation: Numbers](https://kotlinlang.org/docs/numbers.html)
- The language specification is weaker than the documentation: "If an arithmetic operation on `kotlin.Int` results in arithmetic overflow, the result is unspecified." and "a platform implementation may specify behaviour for an arithmetic overflow." — [Kotlin specification: built-in types](https://kotlinlang.org/spec/built-in-types-and-their-semantics.html)
- Narrowing conversions keep the low bits (`130.toByte()` is `-126`; `toByte()` is documented as "represented by the least significant 8 bits of this `Int` value"); shifts use only "the five lowest-order bits of the [bitCount]"; there is no implicit widening ("Numeric types are not subtypes of one another"). — [Kotlin documentation: Numbers](https://kotlinlang.org/docs/numbers.html), [Primitives.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/Primitives.kt)
- SnaKt maps `Int` to unbounded integers, so "A function can therefore verify under SnaKt even though its compiled Kotlin implementation overflows"; Arrow Analysis also used the mathematical integer theory. — [SnaKt issue #296](https://github.com/JetBrains/SnaKt/issues/296), [Arrow Analysis Solver.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/common/src/main/kotlin/arrow/meta/plugins/analysis/smt/Solver.kt)
- The bit-precise alternative has a cost: bmc4j reports solver blow-up on symbolic multiplication, division and modulo. — [bmc4j README](https://github.com/bmc4j/bmc4j/blob/main/README.md)

#### Division, remainder, division by zero
- `Int.div`: "Divides this value by the other value, truncating the result to an integer that is closer to zero." `Int.rem`: "The result is either zero or has the same sign as the _dividend_ and has the absolute value less than the absolute value of the divisor." — [Primitives.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/Primitives.kt)
- On the JVM integer division by zero throws: `val example = 2 / 0 // throws ArithmeticException`. — [Kotlin documentation: Exceptions](https://kotlinlang.org/docs/exceptions.html)
- Platform difference (community source, not official documentation): "On **JVM and Native**, both lines throw an `ArithmeticException`" while "On **JavaScript**, both lines execute without any exception and silently return `0`", because Kotlin/JS truncates `Int` arithmetic with JavaScript's `| 0`. — [Kotools article on dev.to](https://dev.to/kotools/the-kotlin-multiplatform-division-by-zero-trap-4jpn)
- SnaKt adds a "divisor is not zero" precondition to division and remainder, and its use of Viper's modulo disagrees with Kotlin for negative dividends. — [SnaKt OperatorExpEmbeddings.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/embeddings/expression/OperatorExpEmbeddings.kt), [SnaKt issue #382](https://github.com/JetBrains/SnaKt/issues/382)

#### `Double` and `Float`
- Operations on values statically typed `Float` or `Double` follow IEEE 754, so `Double.NaN == Double.NaN` is `false` and `0.0 == -0.0` is `true`; the same values compared through `Any` or a generic type use `equals`, where `NaN` equals itself and `-0.0` differs from `0.0`. Large results become `Infinity`. — [Kotlin documentation: Numbers](https://kotlinlang.org/docs/numbers.html), [Kotlin documentation: Equality](https://kotlinlang.org/docs/equality.html)
- Prior tools avoid the problem: SnaKt rejects non-`Int` numeric literals, Arrow Analysis modelled decimals as rationals, and bmc4j lists floating point as a poor fit. — [SnaKt StmtConversionVisitor.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StmtConversionVisitor.kt), [Arrow Analysis Solver.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/common/src/main/kotlin/arrow/meta/plugins/analysis/smt/Solver.kt), [bmc4j README](https://github.com/bmc4j/bmc4j/blob/main/README.md)

#### Nullable types and smart casts
- "Smart casts work only when the compiler can guarantee that the variable won't change between the check and its usage." They apply to `val` locals always (except delegated ones), to `val` properties only if private, internal or checked in the declaring module and neither `open` nor with a custom getter, to `var` locals only if not modified between check and use and not captured in a modifying lambda, and to `var` properties "Never, because the variable can be modified at any time by other code." — [Kotlin documentation: Type checks and casts](https://kotlinlang.org/docs/typecasts.html)
- `as` throws `ClassCastException` on failure; `as?` returns `null`. — [Kotlin documentation: Type checks and casts](https://kotlinlang.org/docs/typecasts.html)
- SnaKt encodes nullability and subtyping as an axiomatised runtime-type domain over references. — [SnaKt RuntimeTypeDomain.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/domains/RuntimeTypeDomain.kt)
- The compiler's own flow-sensitive nullability analysis is acknowledged as fragile under mutation and aliasing. — [Chartreux preprint](https://fmcad.org/FMCAD26/vstte/preprints/paper-27.pdf)

#### `val` versus `var`, and properties with custom getters
- "A custom getter runs every time the property is accessed", and a property without a backing field is recomputed on each access. — [Kotlin documentation: Properties](https://kotlinlang.org/docs/properties.html)
- "You can also override a `val` property with a `var` property, but not vice versa." A `val` in an interface or open class therefore does not guarantee a stable value. — [Kotlin documentation: Inheritance](https://kotlinlang.org/docs/inheritance.html)
- Explicit backing fields allow `val items: List<String>` backed by `field = mutableListOf()`. — [Kotlin documentation: Properties](https://kotlinlang.org/docs/properties.html)
- SnaKt splits permissions along this line: `val` fields through "shared" predicates, `var` fields through "unique" predicates available only for unique references; `@Manual` turns off automatic permission handling for a property or class. — [Pätzold description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Henrik_P%C3%A4tzold_BS_Description.pdf), [SnaKt Annotations.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.annotations/src/org/jetbrains/kotlin/formver/plugin/Annotations.kt)
- Arrow Analysis treated properties and zero-argument methods uniformly as "fields" of an object. — [Arrow Analysis wrappers documentation](https://arrow-kt.io/ecosystem/analysis/wrappers/)

#### Data classes, structural equality, user-defined `equals`/`hashCode`
- "`a == b` is translated to: `a?.equals(b) ?: (b === null)`"; `===` is reference identity; for values represented as primitives at run time, `===` is equivalent to `==`. — [Kotlin documentation: Equality](https://kotlinlang.org/docs/equality.html)
- Data-class `equals` "Returns `true` if the other instance is of the same type and all the properties of the primary constructor are equal"; properties declared in the class body are excluded (two `Person("John")` objects with different `age` are equal); `copy()` "creates a shallow copy"; a hand-written `equals`, `hashCode` or `toString` replaces the generated one; data classes are always final. — [Kotlin documentation: Data classes](https://kotlinlang.org/docs/data-classes.html)
- The specification requires `equals` implementations to be reflexive, symmetric, transitive and consistent and `hashCode` to agree with `equals`. — [Kotlin specification: built-in types](https://kotlinlang.org/spec/built-in-types-and-their-semantics.html)
- On the JVM, boxed integers outside -128..127 are distinct objects, so `===` on `Int?` values can be `false` when `==` is `true`. — [Kotlin documentation: Numbers](https://kotlinlang.org/docs/numbers.html)
- SnaKt does not yet route `==` through `equals()`, and an `@ADT` annotation is planned so that data classes and sealed interfaces can be reasoned about as algebraic data types with "data class equality". — [SnaKt StmtConversionVisitor.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StmtConversionVisitor.kt), [Winkler description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Paul_Winkler_PW_Description.pdf)

#### Open classes, overriding, interfaces
- "By default, Kotlin classes are final"; members need `open` to be overridable and `override` to override; an overriding member is itself open unless marked `final`. — [Kotlin documentation: Inheritance](https://kotlinlang.org/docs/inheritance.html)
- Initialisation order hazard: during base-class construction "the properties declared or overridden in the derived class have not yet been initialized", so open members used in constructors or `init` blocks can observe uninitialised state. — [Kotlin documentation: Inheritance](https://kotlinlang.org/docs/inheritance.html)
- Arrow Analysis enforced behavioural subtyping: overrides inherit the parent's conditions and are checked against them, and abstract members receive conditions through `@Law` functions. — [Arrow Analysis types documentation](https://arrow-kt.io/ecosystem/analysis/types/)
- Kotlin's own contracts left inheritance as an open question in the design proposal. — [KEEP: Kotlin Contracts](https://github.com/Kotlin/KEEP/blob/3490e847fe51aa6deb869654029a5a514638700e/proposals/kotlin-contracts.md)

#### Lambdas, higher-order functions, inline functions
- "The `inline` modifier affects both the function itself and the lambdas passed to it: all of those will be inlined into the call site." Inlined lambdas may contain non-local returns; `crossinline` forbids them; `noinline` lambdas "can be manipulated in any way you like, including being stored in fields or passed around." — [Kotlin documentation: Inline functions](https://kotlinlang.org/docs/inline-functions.html)
- `callsInPlace` with an `InvocationKind` is the only built-in way to state how often and when a lambda parameter is called. — [ContractBuilder.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)
- SnaKt verifies lambdas by inlining visible function bodies, rejects function references, ignores `callsInPlace`, and cannot yet put uniqueness annotations on higher-order parameters; an open pull request adds tests for "higher-order inline callback verification". — [SnaKt docs/developing.md](https://github.com/JetBrains/SnaKt/blob/main/docs/developing.md), [SnaKt uniqueness README](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/uniqueness/README.md), [SnaKt pull requests](https://github.com/JetBrains/SnaKt/pulls)
- A local function "can access local variables of outer functions (the closure)", and the smart-cast rules single out a `var` that is "captured in a lambda that modifies it" as unstable. — [Kotlin documentation: Functions](https://kotlinlang.org/docs/functions.html), [Kotlin documentation: Type checks and casts](https://kotlinlang.org/docs/typecasts.html)

#### Generics
- "At runtime, the instances of generic types do not hold any information about their actual type arguments." Casts such as `foo as List<String>` are unchecked; `foo as T` is unchecked unless `T` is reified in an inline function. — [Kotlin documentation: Generics](https://kotlinlang.org/docs/generics.html)
- Kotlin's type system has a published soundness counterexample that uses declaration-site variance. — [arXiv 2408.10804](https://arxiv.org/abs/2408.10804)

#### Collections
- "Read-only interfaces provide operations for accessing elements, while mutable interfaces add operations for adding, removing, and updating them." The documentation separates this from immutability: "By contrast, an immutable collection doesn't allow you to change its elements after creation." — [Kotlin documentation: Collections overview](https://kotlinlang.org/docs/collections-overview.html)
- A Java collection is loaded as `(Mutable)List<T>!`, meaning "Java collection of `T` may be mutable or not, may be nullable or not". — [Kotlin documentation: Calling Java from Kotlin](https://kotlinlang.org/docs/java-interop.html)
- Out-of-range access throws `IndexOutOfBoundsException`. — [Kotlin documentation: Exceptions](https://kotlinlang.org/docs/exceptions.html)
- Prior tools specify collections by hand: SnaKt hard-codes five `List` operations; Arrow Analysis used user-written laws and could not go beyond `size`-style facts because it had no quantifiers. — [SnaKt StdLibConverter.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StdLibConverter.kt), [Arrow Analysis wrappers documentation](https://arrow-kt.io/ecosystem/analysis/wrappers/)

#### Exceptions and `Nothing`
- "Kotlin treats all exceptions as unchecked by default." `throw` is an expression of type `Nothing`, "a built-in type that is a subtype of all other types"; `try` is an expression; `finally` always runs. — [Kotlin documentation: Exceptions](https://kotlinlang.org/docs/exceptions.html)
- `kotlin.Nothing` "is an uninhabited type, which means the evaluation of an expression with `kotlin.Nothing` type can never complete normally". — [Kotlin specification: built-in types](https://kotlinlang.org/spec/built-in-types-and-their-semantics.html)
- SnaKt rejects `throw` and over-approximates `try`/`catch`; ByteBack's authors chose bytecode precisely because exceptional control flow is explicit there. — [SnaKt StmtConversionVisitor.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/core/src/org/jetbrains/kotlin/formver/core/conversion/StmtConversionVisitor.kt), [arXiv 2409.20056](https://arxiv.org/abs/2409.20056)

#### `when` exhaustiveness and sealed hierarchies
- "All direct subclasses of a sealed class are known at compile time. No other subclasses may appear outside the module and package within which the sealed class is defined." A `when` over a sealed type needs no `else` branch. — [Kotlin documentation: Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html)
- Multiplatform caveat: for an `expect` sealed class, `actual` declarations may add subclasses in platform source sets, so common code needs an `else` branch. — [Kotlin documentation: Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html)
- SnaKt has an open issue to "Model enums and sealed hierarchies as sound finite proof domains". — [SnaKt issue list](https://github.com/JetBrains/SnaKt/issues)

#### Extension functions and default arguments
- "Extension functions are dispatched statically, meaning the compiler determines which function to call based on the receiver type at compile time"; a member always wins over an extension with the same signature; extensions may have nullable receivers (`this` can be `null`). — [Kotlin documentation: Extensions](https://kotlinlang.org/docs/extensions.html)
- Default values "are only evaluated when the function is called without the corresponding parameter"; "Overriding methods always use the base method's default parameter values." — [Kotlin documentation: Functions](https://kotlinlang.org/docs/functions.html)

#### `lateinit`
- Allowed only on non-nullable, non-primitive `var` properties and locals; "If you access a `lateinit` property before initializing it, Kotlin throws a specific exception" (`kotlin.UninitializedPropertyAccessException`); `::prop.isInitialized` tests it. — [Kotlin documentation: Properties](https://kotlinlang.org/docs/properties.html)

#### Coroutines and concurrency
- "Coroutines can be executed parallelly using a multi-threaded dispatcher like the Dispatchers.Default. It presents all the usual parallelism problems. The main problem being synchronization of access to shared mutable state." — [Kotlin documentation: Shared mutable state and concurrency](https://kotlinlang.org/docs/shared-mutable-state-and-concurrency.html)
- SnaKt's design note states "Kotlin is also a concurrent language, making our job even harder."; bmc4j models sequential logic in `suspend` functions and not coroutine concurrency. — [SnaKt Uniqueness.md](https://raw.githubusercontent.com/jesyspa/kotlin/formal-verification/plugins/formal-verification/Uniqueness.md), [bmc4j README](https://github.com/bmc4j/bmc4j/blob/main/README.md)

#### Java interop and platform types
- "Types of Java declarations are treated in Kotlin as non-denotable and called platform types"; "Null checks are relaxed for platform types"; `T!` means "`T` or `T?`"; a call on a platform-typed value "may fail at runtime, because of a null-pointer exception or an assertion that Kotlin generates to prevent nulls from propagating". Nullability annotations (JSpecify, JetBrains and others) turn them into ordinary Kotlin types. — [Kotlin documentation: Calling Java from Kotlin](https://kotlinlang.org/docs/java-interop.html)
- Java checked exceptions are invisible in Kotlin signatures: "when you call a Java method that declares a checked exception, Kotlin does not force you to do anything". — [Kotlin documentation: Calling Java from Kotlin](https://kotlinlang.org/docs/java-interop.html)
- SnaKt converts only declarations whose origin is Kotlin source. — [SnaKt ViperPoweredDeclarationChecker.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/ViperPoweredDeclarationChecker.kt)

#### Kotlin Multiplatform
- The core specification leaves overflow results, numeric representations and character encodings to the platform ("These types may or may not have different runtime representations, depending on the used platform and/or implementation"). — [Kotlin specification: built-in types](https://kotlinlang.org/spec/built-in-types-and-their-semantics.html)
- `assert` with `-ea` semantics is defined in the JVM part of the standard library. — [AssertionsJVM.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/jvm/src/kotlin/util/AssertionsJVM.kt)
- SnaKt registers its checker with `MppCheckerKind.Common`, while its documented setup uses `kotlin("jvm")`; Arrow Analysis showed its plugin next to `kotlin("multiplatform")`. — [SnaKt ViperPoweredDeclarationChecker.kt](https://github.com/JetBrains/SnaKt/blob/main/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/ViperPoweredDeclarationChecker.kt), [SnaKt README](https://github.com/JetBrains/SnaKt/blob/main/README.md), [Arrow Analysis quick start](https://arrow-kt.io/ecosystem/analysis/quickstart/)

#### Cross-cutting concerns visible in prior art
- Termination must be handled explicitly: Viper assumes that pure functions terminate, and SnaKt has `decreases` support as an open issue. — [Falter description](https://ethz.ch/content/dam/ethz/special-interest/infk/chair-program-method/pm/documents/Education/Theses/Alexander_Falter_BS_Description.pdf), [SnaKt issue list](https://github.com/JetBrains/SnaKt/issues)
- Unsupported constructs must fail closed: SnaKt's `assume_unreachable` mode makes later proofs vacuous. — [SnaKt issue #301](https://github.com/JetBrains/SnaKt/issues/301)
- Specifications must cross module boundaries: open in SnaKt (#291); Arrow Analysis stored formulas in `@Pre`/`@Post` annotations. — [SnaKt issue list](https://github.com/JetBrains/SnaKt/issues), [Arrow Analysis RefinementDSL.kt](https://github.com/arrow-kt/arrow-analysis/blob/main/analysis/types/src/commonMain/kotlin/arrow/analysis/RefinementDSL.kt)

### Inferences
Difficulty ratings below are my assessment from the findings above, for a compiler plugin that proves `requires`/`ensures` on a per-function basis.

| Feature | Difficulty | Why, and a sensible first-version stance |
|---|---|---|
| `Int`/`Long` arithmetic | Medium to high | Exact semantics need 32/64-bit bit-vectors (slow for nonlinear arithmetic) or mathematical integers plus a generated "no overflow" obligation on each operation. Both prior source-level tools chose unsound unbounded integers. Decide per target: the specification says overflow is unspecified, the JVM documentation says it wraps. |
| Division and remainder | Low to medium | Add a non-zero obligation, and encode truncation toward zero and sign-of-dividend remainder explicitly; solver `div`/`mod` differ for negatives. `Int.MIN_VALUE / -1` is an overflow case. |
| `Double`/`Float` | High | IEEE semantics, NaN, signed zero and static-type-dependent equality. Reject or treat as opaque at first. |
| Nullability | Low | Already in the type system; model as an option or a null flag. Smart casts on stable values can be trusted. |
| `val` locals and parameters | Low | Immutable, no aliasing concern for primitives and immutable values. |
| `var` locals | Low to medium | Standard single-assignment conversion; loops need invariants; captured `var`s in lambdas escape the simple model. |
| Mutable properties and heap objects | Very high | Needs a framing or ownership discipline (SnaKt: permissions plus `@Unique`/`@Borrowed`). Kotlin gives no aliasing guarantees. Reject, or allow only unique fresh objects, at first. |
| Custom getters, delegated properties | Medium | They are function calls; require them to be pure and specified, or treat as unknown values on each read. |
| `val` overridden by `var`, open properties | Medium | A `val` is stable only if final with a backing field in the same module, the same rule smart casts use. |
| Data classes and `==` | Medium | Sound as structural equality only for final data classes whose primary-constructor properties are immutable and whose `equals` is not overridden; body properties are excluded from equality. |
| User-defined `equals`/`hashCode` | High | `==` becomes an arbitrary call; the specification's laws are not enforced by the compiler. Treat as an uninterpreted relation unless proven. |
| Open classes, overriding, interfaces | Medium to high | Requires behavioural subtyping checks (inherit `requires`/`ensures`, as Arrow Analysis did) and specifications on abstract members. Final-by-default helps. |
| Inline higher-order functions | Medium | Verify after inlining the body at the call site, as SnaKt does; non-local returns are ordinary control flow then. |
| Non-inline lambdas, function references | High | Need function-typed specifications or `callsInPlace`-like effects. Reject or treat calls as havoc at first. |
| Generics | Medium | Parametric code verifies generically, but erasure, unchecked casts and the variance soundness hole mean static types cannot be fully trusted. |
| Collections | High | Read-only does not mean immutable; needs sequence or map theories, quantifiers, and specifications for the standard library (hard-coded or law-based). |
| Exceptions, `Nothing` | Medium to high | Simplest sound choice: prove total correctness for normal return and prove that no exception escapes, with failed `require` and explicit `throw` treated as obligations. Full exceptional postconditions are a later feature. |
| Sealed hierarchies, enums, `when` | Low to medium | Map to algebraic data types, with the multiplatform `expect` caveat. |
| Extension functions | Low | Static dispatch; just functions with a receiver parameter (possibly nullable). |
| Default arguments | Low | Desugar at call sites; an override reuses the base defaults. |
| `lateinit` | Medium | An extra "initialised" flag per property and a proof obligation on each read; simplest to reject. |
| Coroutines and threads | Very high | Shared mutable state invalidates sequential reasoning. Restrict verified code to non-suspending functions over immutable or unique data. |
| Java interop, platform types | High | Nullability and mutability are unknown and no specifications exist. Treat Java calls as unspecified unless annotated or covered by a law. |
| Kotlin Multiplatform | Medium | Arithmetic edge cases and assertion behaviour differ by target; common code can only be verified against the weakest shared semantics or per target. |
| Termination | Medium | Needed as soon as functions are used inside specifications or recursion is allowed; requires decreases clauses. |

- A workable first subset suggested by where prior tools succeeded: final or top-level functions; parameters and locals of `Int`, `Long`, `Boolean`, nullable variants, enums, sealed hierarchies and immutable final data classes; `if`, `when`, `while` with invariants; calls to other specified functions; no heap mutation, no non-inline lambdas, no Java calls, no coroutines.
- Kotlin's smart-cast stability rules are a ready-made, compiler-computed definition of "this value cannot change behind my back", and they coincide with the places SnaKt needs uniqueness. Reusing that notion keeps the verifier's subset explainable to Kotlin developers.
- Division and remainder illustrate a general rule: every Kotlin operator needs its own checked encoding, because the solver's default operator of the same name can differ. I did not find a SnaKt issue about `/` on negative operands, but the same mismatch as for `%` is likely since Viper's division is used directly; that is an untested inference.
- Integer semantics is the single decision with the largest effect on both soundness and solver performance, and it interacts with multiplatform targets.

### Gaps
- The Kotlin/JS division-by-zero behaviour comes from a community article; I found no official documentation or issue confirming it, and Kotlin/Wasm behaviour was not covered.
- I did not read the specification chapters on expressions, overload resolution, control-flow analysis and smart-cast "stability", so precise normative wording for evaluation order, operator desugaring and smart-cast sink stability is missing.
- Not researched: delegated properties, object declarations and companion initialisation order, `inner` classes, operator overloading conventions (`compareTo`, `contains`, `invoke`), ranges and progressions, string templates, arrays (`IntArray` bounds and mutability), unsigned types, value-class boxing, `tailrec`, labelled breaks, and destructuring.
- The difficulty ratings are judgements; none of the listed features was prototyped against a solver here.
- How well each prior tool actually handles the features listed in its test directories (as opposed to merely parsing them) was not measured.
