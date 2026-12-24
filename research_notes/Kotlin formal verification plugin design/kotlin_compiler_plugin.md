# Kotlin K2 compiler plugin as a static verifier: extension points, stability, packaging, IDE and build integration, and the alternatives

*Research notes, state of the world on **2026-12-19**. Scope set by the coordinator: the first version targets **Kotlin 2.5.x only**; multi-version support is a short "later" note. Every source is dated; where I could only confirm something from 2024-2025 material it is flagged.*

**Evidence conventions used below**

- Links to `JetBrains/kotlin` point at tag `v2.5.0` wherever the file exists there; "master" means commit `e9084139` read on 2026-12-19.
- **First-hand checks** are things I ran myself on 2026-12-19 (macOS arm64, Kotlin Toolchain 0.15.0, Kotlin 2.5.0, JDK 25) in throwaway projects. They are cited as E1…E15:
  - **E1** javap of a call to an empty `inline fun requires(block: () -> Boolean) {}` (no plugin).
  - **E2** a ~200-line prototype plugin (FIR checker + custom diagnostics + `IrGenerationExtension` + CLI options) compiled against `kotlin-compiler-embeddable:2.5.0`, built as a Kotlin Toolchain `jvm/lib` module.
  - **E3** prototype applied with `settings.kotlin.freeCompilerArgs: [-Xplugin=<jar>]`: custom FIR warnings appear with file:line:column.
  - **E4** IR pass deletes the `requires { }` calls; javap of the result.
  - **E5** `-P plugin:demo.verif.plugin:mode=check` turns the same calls into runtime checks.
  - **E6** `settings.kotlin.compilerPlugins` with a local module as `dependency` (rejected).
  - **E7** `kotlin publish`: a `file://` repository is rejected, `mavenLocal` works.
  - **E8** a separate project consumes the published plugin through `settings.kotlin.compilerPlugins` (`id` / `dependency` / `options`).
  - **E9** FIR and IR dumps of one sample function (for loops, `when`, smart casts, templates, properties, default args, lambdas, inline calls).
  - **E10** a diagnostic reported from the IR phase.
  - **E11** six incremental builds of a two-file module, with and without plugin-written metadata.
  - **E12** two modules: plugin metadata written in `lib` is read by the checker in `app`.
  - **E13** one module with `platforms: [jvm, js]`.
  - **E14** the official `compiler-plugin-template` (`devkit` branch, DevKit 0.2.3, Gradle 9.6.1) built for Kotlin 2.5.0 + IDEA 263 only; resulting jar loaded by the Kotlin Toolchain.
  - **E15** the template's compiler tests (JVM and JS, box and diagnostic) run for the 2.5.0 target after three small edits to the template; all 8 passed.

---

## 1. Kotlin versions as of December 2026 and the state of the K2 compiler plugin API (centred on Kotlin 2.5.0)

### Takeaway

Kotlin **2.5.0 (released 2 December 2026)** is the latest stable release and the only 2.5.x so far. Its plugin API has everything the verifier needs (FIR checkers that see resolved bodies and report positioned diagnostics, one IR hook for rewriting), but it is still officially unstable and `@ExperimentalCompilerApi`, with breaking changes in every release; the first step towards a dedicated API artifact (`kotlin-compiler-plugin-api`) only targets 2.5.20 and carries no compatibility guarantee.

### Cited Findings

**Versions**

- Kotlin 2.5.0 was released on December 2, 2026 and is the newest entry on the releases page; before it came 2.4.21 (Oct 8, 2026), 2.4.20 (Sep 7), 2.4.10 (Jul 14), 2.4.0 (Jun 3), 2.3.21 (Apr 23), 2.3.20 (Mar 16) and 2.3.10 (Feb 5). Planned next: 2.5.20 in March 2027 and 2.6.0 in June 2027. Language releases come roughly every six months, tooling (`.20`) releases about three months after them, bug-fix releases as needed. No 2.5.10/2.5.20 exists yet. [Kotlin releases](https://kotlinlang.org/docs/releases.html) (read 2026-12-19)
- Cross-check: Maven Central lists `2.5.0` as latest for `org.jetbrains.kotlin:kotlin-analysis-api`, last updated 2026-12-02. [Maven Central metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-analysis-api/maven-metadata.xml)
- "What's new in Kotlin 2.5.0" (released December 2, 2026) has no section on the compiler plugin API. Relevant side facts: `-language-version` 2.0/2.1 are no longer supported, the compiler itself needs a JDK 17+ runtime, the Build Tools API is the default for more targets and keeps compiler caches for the build session, the compiler reference index is on by default for JVM, and KGP 2.5.0 is compatible with Gradle 8.14-9.8.1. [What's new in Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html)
- The Kotlin Toolchain 0.15.0 defaults to Kotlin 2.5.0 (`./kotlin show settings` prints `kotlin.version: 2.5.0`) (first-hand, 2026-12-19).

**Stability status (December 2026)**

- Official wording: "The Kotlin compiler plugin API is unstable and introduces breaking changes in every release." and "Currently, you can develop custom compiler plugins only with Gradle." [Custom compiler plugins, kotlinlang.org](https://kotlinlang.org/docs/custom-compiler-plugins.html) (page dated 24 November 2026)
- The overview page calls a custom plugin a last resort: "Use this approach only as a last resort, because the Kotlin compiler plugin API is unstable…". It lists the official plugins: All-open, AtomicFU, DataFrame, JPA, js-plain-objects, jvm-abi-gen, kapt, Lombok, no-arg, Power-assert, SAM with receiver, Serialization, Spring, plus Google's Compose compiler and Parcelize. [Compiler plugins overview](https://kotlinlang.org/docs/compiler-plugins-overview.html) (24 November 2026)
- The in-repo documentation says the same: "Currently, no stable API for compiler plugins is available. This means there is no guarantee that a compiler plugin built against one version of the compiler will work with another version. You need to either build the compiler plugin within your project or publish versions built specifically for all the compiler versions you need as dependencies." [docs/compiler-plugins/basics.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/compiler-plugins/basics.md)
- The stabilisation issue KT-49508 "Stabilize the K2 Compiler Plugin API" was opened 2021-11-01 and is still open (state *Investigating*, last updated 2026-11-26). [KT-49508](https://youtrack.jetbrains.com/issue/KT-49508)
- KT-90094 (created 2026-10-08, *In Progress*, planned for 2.5.20-Beta2) introduces a dedicated artifact: "Currently, third-party compiler plugins use a single dependency on the entirety of the Kotlin compiler… The idea is to publish a new compiler plugin API artifact with each release". A maintainer comment of 2026-10-29 adds that the same guarantees apply as for `kotlin-compiler`, "I.e., no binary compatibility guarantees. This is just the first step of many (many (many)) steps". [KT-90094](https://youtrack.jetbrains.com/issue/KT-90094)
- On 2026-12-19 that artifact exists only in the bootstrap repository (versions `2.5.20-dev-2623` … `2.5.20-dev-8861`); Maven Central returns 404 for it. So it is **not available for 2.5.0**. [bootstrap repository metadata](https://redirector.kotlinlang.org/maven/bootstrap/org/jetbrains/kotlin/kotlin-compiler-plugin-api/maven-metadata.xml), [Maven Central path (404)](https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler-plugin-api/maven-metadata.xml)
- Early adopters hit gaps in the new artifact (Metro on `2.5.20-dev-2623`: "36 unresolved import paths, plus missing IntelliJ PSI types"); the thread also notes that `com.intellij` classes are relocated in `kotlin-compiler-embeddable`. [KT-90954](https://youtrack.jetbrains.com/issue/KT-90954) (2026-11-04)
- Related open items: remove internal FIR extensions from the registrar ([KT-90142](https://youtrack.jetbrains.com/issue/KT-90142), 2026-10-09), make the plugin infrastructure exception-resistant ([KT-90356](https://youtrack.jetbrains.com/issue/KT-90356)), remove `pluginId` from `CommandLineProcessor` ([KT-80169](https://youtrack.jetbrains.com/issue/KT-80169)).
- Official starting points: the kotlinlang page above, the template repository [Kotlin/compiler-plugin-template](https://github.com/Kotlin/compiler-plugin-template) (its `master` branch is a single-version Gradle build on Kotlin 2.5.0 with `compileOnly(kotlin-compiler)` and `kotlin-compiler-internal-test-framework`; its `devkit` branch was updated on 2026-12-17 to DevKit 0.2.3), the "experimental devkit" mentioned on the kotlinlang page, and the toy plugin [plugins/plugin-sandbox](https://github.com/JetBrains/kotlin/tree/v2.5.0/plugins/plugin-sandbox) "which tests all existing extension points". [basics.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/compiler-plugins/basics.md)

**The plugin API as it exists in Kotlin 2.5.0**

- *Entry points.* `CompilerPluginRegistrar` (annotated `@ExperimentalCompilerApi`) has an abstract `pluginId` (must match the `CommandLineProcessor`'s id; also used by `-Xcompiler-plugin-order`), `supportsK2`, `ExtensionStorage.registerExtensions(configuration)` and `registerDisposable` (CLI: end of compilation; IDE: project closed or module removed). `CommandLineProcessor` declares `pluginId`, `pluginOptions` and `processOption`. [CompilerPluginRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/plugin-api/src/org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.kt), [CommandLineProcessor.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/plugin-api/src/org/jetbrains/kotlin/compiler/plugin/CommandLineProcessor.kt)
- *Discovery.* Both classes are found through `META-INF/services/org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar` and `…CommandLineProcessor` in the jar passed with `-Xplugin=`; options arrive as `-P plugin:<pluginId>:<key>=<value>`. [fir-plugins.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/fir/fir-plugins.md); confirmed by E2/E3/E5.
- *Frontend registration.* Inside `registerExtensions` a plugin registers a `FirExtensionRegistrar` subclass (bundled plugins write `FirExtensionRegistrar.registerExtension(...)`, `FirExtensionRegistrarAdapter.registerExtension(...)` also compiles); its `configurePlugin()` lists extension factories with unary plus and calls `registerDiagnosticContainers(...)`. [PowerAssertCompilerPluginRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/power-assert/power-assert-compiler/power-assert.cli/src/org/jetbrains/kotlin/powerassert/PowerAssertCompilerPluginRegistrar.kt), [PowerAssertFirExtensionRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/power-assert/power-assert-compiler/power-assert.frontend/src/org/jetbrains/kotlin/powerassert/PowerAssertFirExtensionRegistrar.kt)
- *Frontend extension points in 2.5.0.* The registrar accepts: `FirStatusTransformerExtension`, `FirDeclarationGenerationExtension`, `FirAdditionalCheckersExtension`, `FirSupertypeGenerationExtension`, `FirTypeAttributeExtension`, `FirExpressionResolutionExtension`, `FirExtensionSessionComponent`, `FirSamConversionTransformerExtension`, `FirAssignExpressionAltererExtension`, `FirFunctionTypeKindExtension`, several scripting/REPL configurators, and two marked `@FirExtensionApiInternals` (`FirMetadataSerializerPlugin`, `FirFunctionCallRefinementExtension`). [FirExtensionRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/entrypoint/src/org/jetbrains/kotlin/fir/extensions/FirExtensionRegistrar.kt). The kotlinlang page documents eight of them and describes `FirAdditionalCheckersExtension` as "Adds custom compiler checkers". [Custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html)
- *Checkers.* `FirAdditionalCheckersExtension` exposes four groups: `declarationCheckers`, `expressionCheckers`, `typeCheckers`, `languageVersionSettingsCheckers`. A declaration checker implements `context(context: CheckerContext, reporter: DiagnosticReporter) abstract fun check(declaration: D)` (context parameters, not explicit arguments). Every checker declares an `MppCheckerKind`. [FirAdditionalCheckersExtension.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/src/org/jetbrains/kotlin/fir/analysis/extensions/FirAdditionalCheckersExtension.kt), [FirDeclarationChecker.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/src/org/jetbrains/kotlin/fir/analysis/checkers/declaration/FirDeclarationChecker.kt)
- *Diagnostics.* Custom diagnostics live in an `object … : KtDiagnosticsContainer()` whose members are created with delegates such as `warning2<KtElement, String, String>()` / `error1<…>()` (in 2.5.0 the first type argument is still the PSI element type), plus a `getRendererFactory()` returning a `BaseDiagnosticRendererFactory` with a `KtDiagnosticFactoryToRendererMap` of message templates. They are reported with `reporter.reportOn(element.source, FACTORY, args…)`. [KtDiagnosticsContainer.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/frontend.common/src/org/jetbrains/kotlin/diagnostics/KtDiagnosticsContainer.kt), reference usage: [plugin-sandbox PluginErrors.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/plugin-sandbox/src/org/jetbrains/kotlin/plugin/sandbox/fir/checkers/PluginErrors.kt), [SignedNumberCallChecker.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/plugin-sandbox/src/org/jetbrains/kotlin/plugin/sandbox/fir/checkers/SignedNumberCallChecker.kt)
- *Backend.* "The backend has a single extension point": `IrGenerationExtension.generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext)`. [Custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html), [IrGenerationExtension.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/ir/backend.common/src/org/jetbrains/kotlin/backend/common/extensions/IrGenerationExtension.kt)
- *`IrPluginContext` in 2.5.0* offers `irBuiltIns`, `languageVersionSettings`, `platform`, `diagnosticReporter: IrDiagnosticReporter`, `metadataDeclarationRegistrar`, the incremental-compilation-aware lookups `finderForBuiltins()` / `finderForSource(fromFile)` (the older `referenceClass` / `referenceFunctions` are deprecated) and `recordLookup(declaration, fromFile)`. [IrPluginContext.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/ir/backend.common/src/org/jetbrains/kotlin/backend/common/extensions/IrPluginContext.kt)
- *IR diagnostics in 2.5.0.* `IrDiagnosticReporter.at(irElement, containingIrFile, sourceElement = null)` returns a context with `report(factory, a, b, …)` overloads for up to four arguments. [IrDiagnosticReporter.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/ir/ir.tree/src/org/jetbrains/kotlin/ir/IrDiagnosticReporter.kt)
- *First-hand confirmation (E2).* The following skeleton compiles against `org.jetbrains.kotlin:kotlin-compiler-embeddable:2.5.0` with the opt-ins `org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi` and `org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI` (plus `org.jetbrains.kotlin.fir.symbols.SymbolInternals` if a checker touches `symbol.fir`):

```kotlin
class DemoRegistrar : CompilerPluginRegistrar() {
    override val pluginId = "demo.verif.plugin"          // same id as the CommandLineProcessor
    override val supportsK2 = true
    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        FirExtensionRegistrarAdapter.registerExtension(DemoFirRegistrar())
        IrGenerationExtension.registerExtension(DemoIrExtension(configuration.get(MODE_KEY) ?: "strip"))
    }
}
class DemoFirRegistrar : FirExtensionRegistrar() {
    override fun ExtensionRegistrarContext.configurePlugin() {
        +::DemoCheckers
        registerDiagnosticContainers(DemoErrors)
    }
}
object DemoErrors : KtDiagnosticsContainer() {
    val UNPROVEN_REQUIRES by warning2<KtElement, String, String>()
    override fun getRendererFactory(): BaseDiagnosticRendererFactory = Renderers
    object Renderers : BaseDiagnosticRendererFactory() {
        override val MAP by KtDiagnosticFactoryToRendererMap("Demo contract diagnostics") {
            it.put(UNPROVEN_REQUIRES, "requires clause of type {1} not proven: {0}", TO_STRING, TO_STRING)
        }
    }
}
class DemoCheckers(session: FirSession) : FirAdditionalCheckersExtension(session) {
    override val declarationCheckers = object : DeclarationCheckers() {
        override val functionCheckers: Set<FirFunctionChecker> get() = setOf(DemoFunctionChecker)
    }
}
object DemoFunctionChecker : FirFunctionChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: FirFunction) {
        for (statement in declaration.body?.statements.orEmpty()) {
            val call = statement as? FirFunctionCall ?: break
            if (call.toResolvedCallableSymbol()?.callableId != REQUIRES_ID) break
            val lambda = (call.arguments.singleOrNull() as? FirAnonymousFunctionExpression)?.anonymousFunction ?: continue
            val condition = (lambda.body?.statements?.lastOrNull() as? FirReturnExpression)?.result ?: continue
            reporter.reportOn(call.source, DemoErrors.UNPROVEN_REQUIRES,
                FirRenderer().renderElementAsString(condition), condition.resolvedType.toString())
        }
    }
}
```

**What changed for plugin authors in 2.5 compared with earlier 2.x** (my own diffs of the files linked above across tags `v2.2.0`, `v2.3.0`, `v2.4.0`, `v2.5.0`, unless another source is named)

- *2.5.0 vs 2.4.0:* `IrPluginContext.messageCollector` and `moduleDescriptor` are gone (changelog item "Drop deprecated K1 specific methods from IrPluginContext", KT-85133), so IR-phase messages must go through `diagnosticReporter`; the `IrDiagnosticReporter.at` overloads were consolidated to `at(irElement, containingIrFile, sourceElement = null)`, with new `atPotentiallyNonSource`, a source-less `report(factory, message, location)` and four-argument factories. `CompilerPluginRegistrar` and `KtDiagnosticsContainer` are unchanged from 2.4.0. [ChangeLog for 2.5.0](https://github.com/JetBrains/kotlin/blob/v2.5.0/ChangeLog.md)
- The 2.5.0 changelog also lists "Tools. Compiler Plugin API" work such as dependencies for native compiler plugins (KT-46917) and Power-assert becoming usable by third-party assertion libraries with a runtime library (KT-66808, KT-75656). [ChangeLog for 2.5.0](https://github.com/JetBrains/kotlin/blob/v2.5.0/ChangeLog.md)
- *2.4.0 vs 2.3.0:* `ExtensionStorage` was decoupled from IntelliJ's `Project`; `IrPluginContext` lost `bindingContext`, `typeTranslator`, `symbols`, the FqName-based `reference*` functions and `createDiagnosticReporter`; `finderForBuiltins()` / `finderForSource()` appeared (the DevKit changelog dates `DeclarationFinder` to 2.3.20).
- *2.3.0 vs 2.2.0:* `CompilerPluginRegistrar.pluginId` became mandatory; `KtDiagnosticsContainer` and `registerDiagnosticContainers` were introduced; `IrPluginContext.recordLookup` was added.
- Other dated API markers collected by the DevKit maintainers: contextual `check` / `reportOn` overloads did not exist in 2.2.0; `FirNamedFunction`, `IrAnnotation` and `DeclarationFinder` date from 2.3.20; contextual `FirAnnotation` argument getters and `IrDiagnosticReporter.IrDiagnosticContext` from 2.4.0. Already visible after 2.5.0: positioning-strategy classes renamed in `2.5.20-dev-6566` and diagnostic factories without the PSI type parameter in `2.5.20-dev-5653`. [DevKit CHANGELOG](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/CHANGELOG.md) (2026-12-17)

**How real plugins cope with the instability**

- JetBrains' own plugins live in the compiler repository and are released with it: `plugins/` contains allopen, assign-plugin, atomicfu, compose, js-plain-objects, jvm-abi-gen, kapt, kotlin-dataframe, kotlinx-serialization, lombok, noarg, parcelize, plugin-sandbox, power-assert, sam-with-receiver, scripting. [JetBrains/kotlin plugins/](https://github.com/JetBrains/kotlin/tree/v2.5.0/plugins)
- In the IDE those bundled plugins are swapped for copies matching the IDE's compiler ("Always replace our own plugins (like "allopen", "noarg", etc.) with bundled ones to avoid binary incompatibility"). [KtCompilerPluginsCache.kt](https://github.com/JetBrains/intellij-community/blob/master/plugins/kotlin/fir/src/org/jetbrains/kotlin/idea/fir/extensions/KtCompilerPluginsCache.kt) (master, 2026-12-19)
- Metro (third-party DI plugin) ships one artifact that supports a range of compiler versions through per-version compat modules; forward compatibility is best-effort and "usually targets the next two Kotlin tooling releases". Its table maps Kotlin 2.5.0 to Metro 1.6.0+, and it runs IDE integration tests against IDEA 2025.3.2-2026.3.0.1 and Android Studio builds. [Metro compatibility](https://zacsweers.github.io/metro/latest/compatibility/) (2 December 2026)
- SnaKt (the JetBrains-affiliated verifier plugin) pins one compiler version (its version catalog says `kotlin = "2.3.0"` at commit `73b3c4f`, 2026-12-03) and publishes the compiler plugin twice: "the plain artifact runs against `kotlinc`, while `formver.compiler-plugin-embeddable` runs against `kotlin-compiler-embeddable`, the compiler Gradle builds with". [SnaKt README](https://github.com/jesyspa/SnaKt), [gradle/libs.versions.toml](https://github.com/jesyspa/SnaKt/blob/73b3c4ffd793a283c706e6e928b71a6d0cbb63f9/gradle/libs.versions.toml)
- The DevKit (section 8) generalises the Metro approach: every compiler/IDE version becomes a KMP target and one multi-release jar holds all of them. [DevKit spec](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- The KEFS IDE plugin downloads an IDE-compatible build of a third-party plugin; it expects artifacts versioned `<kotlin-version>-<lib-version>` with shaded dependencies. [KEFS](https://github.com/Mr3zee/kotlin-external-fir-support)
- Ecosystem signal: the KSP overview page now notes for Koin that its "KSP processor is deprecated in favor of the Koin Compiler Plugin". [KSP overview](https://kotlinlang.org/docs/ksp-overview.html) (23 November 2026)

### Inferences

- A 2.5.0-only plugin is realistic: the whole surface the verifier needs fits in a few hundred lines of glue (E2), and nothing it needs is marked internal. Expect to touch that glue again for 2.5.20 (March 2027); two concrete breaks are already visible in dev builds (diagnostic factory signatures, positioning strategies).
- Keep all compiler-facing code in a thin adapter (FIR → the verifier's own intermediate representation, diagnostics, IR rewrite) so that the solver encoding never imports `org.jetbrains.kotlin.*`. That is what keeps the per-release porting cost small, and it is also what a later multi-version build (DevKit `expect`/`actual`) needs.
- **Multi-version support, later:** the three patterns in use are (a) one artifact per Kotlin version (`<kotlin>-<lib>` versioning, what KEFS expects), (b) one artifact with runtime-selected compat modules (Metro), (c) the DevKit's multi-release jar. For this project (c) is the natural path once more than 2.5.x must be supported.
- Using the new `kotlin-compiler-plugin-api` artifact is not an option for 2.5.0 and will not reduce breakage soon; treat it as a smaller compile classpath, not as a stable API.

### Gaps

- I did not re-verify the release-note statement that K1 (`-language-version=1.9`) was removed in 2.4.0; the K2-only state of the plugin API is supported indirectly by KT-85133 and by `supportsK2`.
- Compose, kotlinx.serialization and DataFrame were only checked for *where* they live (in the compiler repository); I did not study their individual compatibility practices.
- Arrow: the only thing I could confirm is old. The Arrow Analysis README still carries a Kotlin 1.6.20 badge and a 2017-2022 copyright ([arrow-analysis README](https://github.com/arrow-kt/arrow-analysis), older source), so it is a K1-era plugin; I found no evidence of a K2 port and did not research other Arrow plugins.
- No KotlinConf 2026 talks or Slack threads were consulted (the Slack archive rate-limited me).

---

## 2. FIR versus IR as the verifier's input

### Takeaway

Verify on FIR, rewrite on IR. A FIR checker receives fully resolved, source-positioned function bodies (types, resolved callees, smart-cast and control-flow infrastructure) and is the only place whose diagnostics also reach the IDE; IR is where calls can be deleted or lowered. Both trees are already partly desugared, and at neither level are the bodies of functions from outside the current compilation unit available.

### Cited Findings

- FIR is built and resolved in phases (… `CONTRACTS`: "The compiler resolves a contract definition in property accessors, functions, and constructors" … `BODY_RESOLVE`, then `CHECKERS`); "it's allowed to report diagnostics only in this phase". Phases run sequentially in the CLI and lazily in the Analysis API/IDE. [fir-basics.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/fir/fir-basics.md)
- "If an element is passed directly to the checker, it is guaranteed that the element has been resolved to the BODY_RESOLVE phase", but "Access to `FirBasedSymbol<*>.fir` is prohibited. Checkers are not allowed to extract any FIR element from the corresponding symbol", because in the IDE other declarations may not be resolved yet. [checkers/module.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/module.md)
- Control flow: `FirControlFlowChecker` "is for checkers that perform Control Flow Analysis (CFA) and is supposed to work with every declaration that has its own Control Flow Graph (CFG)"; its entry point is `analyze(graph: ControlFlowGraph)`. [module.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/module.md), [FirControlFlowChecker.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/src/org/jetbrains/kotlin/fir/analysis/checkers/cfa/FirControlFlowChecker.kt)
- The FIR tree has dedicated nodes for the constructs a verifier cares about, e.g. `FirSmartCastExpression`, `FirWhenSubjectExpression`, `FirStringConcatenationCall`, `FirElvisExpression`, `FirSafeCallExpression`, `FirEqualityOperatorCall`, `FirComparisonExpression`, `FirWhileLoop`. [fir/tree generated expressions](https://github.com/JetBrains/kotlin/tree/v2.5.0/compiler/fir/tree/gen/org/jetbrains/kotlin/fir/expressions)
- Backend plugins run on IR produced by FIR2IR, before the backend's own lowerings: "Backend compiler plugins are invoked before running the backend". [k2_kmp.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/fir/k2_kmp.md)
- "Changes made through this extension point are not checked by the compiler"; the documented safety nets are `-Xverify-ir` and IR dumps (`-Xphases-to-dump-before=…`, `-Xdump-directory`). [Custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html) (24 November 2026)
- FIR cannot be used to rewrite bodies: "There are plans to implement some more extensions which allow to - declare new kinds of contracts - modify bodies of functions - change return types and resolved references of function calls… - replace some expressions with new ones". None of these exist in the 2.5.0 extension list. [fir-plugins.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/fir/fir-plugins.md), [FirExtensionRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/entrypoint/src/org/jetbrains/kotlin/fir/extensions/FirExtensionRegistrar.kt)

**What each level looks like for the same source (first-hand E9, Kotlin 2.5.0)** — FIR as rendered inside a `FirFunctionChecker`, IR as dumped at the start of `IrGenerationExtension.generate`:

| Source construct | FIR (checker view, after body resolve) | IR (plugin view, before lowerings) |
|---|---|---|
| `for (x in xs)` | already desugared: block with `val <iterator> = xs.iterator()` and `while (<iterator>.hasNext()) { val x = <iterator>.next(); … }` | same shape, marked with origins `FOR_LOOP`, `FOR_LOOP_ITERATOR`, `FOR_LOOP_INNER_WHILE`, `FOR_LOOP_HAS_NEXT`, `FOR_LOOP_NEXT` |
| `for (i in 0 until 3)` | same iterator/while shape over `Int(0).until(Int(3)).iterator()` (no counting loop) | same; range loops are not yet optimised |
| `sum += x` | `sum = sum.plus(x)` | `SET_VAR` + `CALL plus`, origin `PLUSEQ` |
| `if (c) …` | `when () { c -> … }` | `WHEN` with origin `IF` |
| `when (any) { is String -> any.length … }` | `when (val <when-subject> = any) { ($subj$ is String) -> any.length … }` | temp `tmp0_subject`, `WHEN` with `TYPE_OP INSTANCEOF` conditions |
| smart cast | not visible in the default rendering (`any.length` resolves to `kotlin/String.length`); the tree has `FirSmartCastExpression` | explicit `TYPE_OP IMPLICIT_CAST` around the receiver |
| property read `acc.owner` | property access resolved to the property symbol (`Account.owner`) | `CALL <get-owner>` with origin `GET_PROPERTY` |
| `acc.balance += sum` | block with `val <receiver> = acc` and a property assignment | `CALL <set-balance>(<get-balance>().plus(sum))` |
| `a != null`, `a >= 0` | `!=(a, Null(null))`, `CMP(>=, a.compareTo(Int(0)))` | `EQEQ(a, null).not()` (origin `EXCLEQ`); intrinsic `greaterOrEqual(a, 0)` from `kotlin.internal.ir` (origin `GTEQ`) |
| `acc?.owner ?: "nobody"` | kept as safe call + elvis nodes | fully desugared into temporaries and `when` null checks |
| string template | `<strcat>(String(total=), sum, …)` | `STRING_CONCATENATION` |
| default argument `greet(acc.owner)` | call with only the supplied argument | call with the defaulted argument simply absent |
| lambda `xs.map { it * 2 }` | anonymous function with explicit return `^ it.times(Int(2))`, annotated `<inline=Inline, kind=UNKNOWN>` | `FUN_EXPR` (origin `LAMBDA`) containing a local function with `BLOCK_BODY` / `RETURN` |
| call of an `inline` function | ordinary resolved call | ordinary `CALL`, not yet inlined |
| expression body `fun f(x) = e` | block with a single `^f e` | `BLOCK_BODY` with one `RETURN … from='fun f'` |
| `Unit` function falling off the end | no trailing return | no trailing `RETURN` node; explicit `return` becomes `RETURN … GET_OBJECT Unit` |

- Diagnostics from IR are possible: in E10 a warning reported with `pluginContext.diagnosticReporter.at(call, file).report(FACTORY, "…")` was printed with the correct file:line:column next to the FIR warnings. Power-assert does the same in its call transformer (`context.diagnosticReporter.at(originalCall, currentFile).report(POWER_ASSERT_CONSTANT)`). [PowerAssertCallTransformer.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/power-assert/power-assert-compiler/power-assert.backend/src/org/jetbrains/kotlin/powerassert/PowerAssertCallTransformer.kt)
- What a checker knows about a *callee* depends on where the callee comes from (first-hand E9/E11/E12): same compilation → `origin=Source`, body available; unchanged file of the same module during an incremental build → `origin=Precompiled`, **no body**; other module → `origin=Library`, **no body**.
- Which level existing tools use:
  - SnaKt works purely on FIR: its registrar only registers FIR extensions, and its verifier is a `FirSimpleFunctionChecker(MppCheckerKind.Common)` (`ViperPoweredDeclarationChecker`) that converts the function to Viper and runs the Silicon verifier synchronously inside `check`, reporting failures with `reporter.reportOn(...)`; it selects targets by looking at `FirResolvedContractDescription`. It has no `IrGenerationExtension`. [FormalVerificationPluginComponentRegistrar.kt](https://github.com/jesyspa/SnaKt/blob/73b3c4ffd793a283c706e6e928b71a6d0cbb63f9/formver.compiler-plugin/cli/src/org/jetbrains/kotlin/formver/cli/FormalVerificationPluginComponentRegistrar.kt), [ViperPoweredDeclarationChecker.kt](https://github.com/jesyspa/SnaKt/blob/73b3c4ffd793a283c706e6e928b71a6d0cbb63f9/formver.compiler-plugin/plugin/src/org/jetbrains/kotlin/formver/plugin/compiler/ViperPoweredDeclarationChecker.kt) (commit of 2026-12-03)
  - Power-assert and AtomicFU split the work the way proposed here: FIR checkers for diagnostics, an `IrGenerationExtension` for the transformation. [PowerAssertCompilerPluginRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/power-assert/power-assert-compiler/power-assert.cli/src/org/jetbrains/kotlin/powerassert/PowerAssertCompilerPluginRegistrar.kt), [AtomicfuComponentRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/atomicfu/atomicfu-compiler/src/org/jetbrains/kotlinx/atomicfu/compiler/extensions/AtomicfuComponentRegistrar.kt)
  - detekt 2.0 rules work on PSI plus the Analysis API (`analyze(expression) { expression.resolveToCall()… }`). [detekt type resolution](https://detekt.dev/docs/gettingstarted/type-resolution) (2.0.0-alpha.8)

### Inferences

- FIR is the right input for verification-condition generation: it is the level the compiler's own checkers and SnaKt use, positions map 1:1 to source, the diagnostics are shown in the IDE, and a failed proof can be an ordinary compiler error.
- FIR's early desugaring is mostly a gift (no `for`, no `if`, no compound assignment to model), with one cost: counting loops arrive as iterator protocols, so the encoder must pattern-match `IntRange`/`until`/`downTo` iterators (or the `FOR_LOOP` shape) to recover arithmetic loop semantics and to attach loop invariants.
- Safe calls and elvis stay structured in FIR but are exploded in IR, and smart casts are explicit only in IR; an encoder on FIR must read `FirSmartCastExpression` instead of expecting casts.
- IR is unsuitable as the *primary* verifier input: IR-phase diagnostics do not take part in editor highlighting (the IDE runs backend plugins only for features that compile code, see section 4), and the compiler does not check what a backend plugin does to the tree.
- Because callee bodies vanish across files and modules, the design must be modular from day one: a call is verified against the callee's *exported* contract, never against its body (section 6 shows how to export it).

### Gaps

- I did not exercise `FirControlFlowChecker` or look at how smart-cast stability and data-flow facts are exposed; the table's smart-cast row for FIR is from the class list, not from an observed node.
- Not examined: `try`/`finally`, `break`/`continue`, local functions, `suspend` functions, property delegates, and how the JVM lowering order treats plugin-modified IR.
- The statement that IR-phase diagnostics are invisible in the editor is an inference from how the IDE uses backends; I did not test it in an IDE.

---

## 3. How the compiler treats stdlib `contract { }`, and how a plugin can do the same for `requires { }` / `ensures { }` (including stripping)

### Takeaway

`contract { }` is hard-wired into the compiler: a syntactic check in the raw-FIR builder, a dedicated `CONTRACTS` resolve phase, a built-in checker for "must be first statement", and removal during FIR→IR. There is no plugin hook for new contract kinds in 2.5.0, but a plugin can reproduce the behaviour with its own checker plus an `IrGenerationExtension`. Verified on 2.5.0: deleting the calls in IR leaves zero bytecode, swapping the callee gives debug-mode runtime checks, and even without the plugin an empty `inline` function costs one dead marker store per call site.

### Cited Findings

**The stdlib mechanism**

- The function is an empty inline function: `@ContractsDsl @ExperimentalContracts @InlineOnly @SinceKotlin("1.3") @Suppress("UNUSED_PARAMETER") public inline fun contract(builder: ContractBuilder.() -> Unit) { }`. [ContractBuilder.kt, lines 247-252](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)
- Detection is syntactic and happens while building raw FIR: `processLegacyContractDescription` wraps the first statement in a `FirContractCallBlock` when `isContractBlockFirCheck()` holds, which tests that the callee *name* is `"contract"`. [ConversionUtils.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/raw-fir/raw-fir.common/src/org/jetbrains/kotlin/fir/builder/ConversionUtils.kt)
- The `CONTRACTS` phase then resolves that call and either accepts it or undoes the guess: "We generate a FirContractCallBlock according to a heuristic, which can have false positives, such as user-defined functions called "contract". In this case, we restore the contract call block to a normal call." It compares the resolved callee with `ContractsDslNames.CONTRACT` and converts the lambda's statements with `ConeEffectExtractor` into a resolved contract description. [FirAbstractContractResolveTransformerDispatcher.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/resolve/src/org/jetbrains/kotlin/fir/resolve/transformers/contracts/FirAbstractContractResolveTransformerDispatcher.kt)
- The "first statement" rule is an ordinary checker, `FirContractNotFirstStatementChecker : FirFunctionCallChecker(MppCheckerKind.Common)`, reporting `CONTRACT_NOT_ALLOWED` with "Contract should be the first statement." or "Contracts are only allowed in function body blocks." [FirContractNotFirstStatementChecker.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/src/org/jetbrains/kotlin/fir/analysis/checkers/expression/FirContractNotFirstStatementChecker.kt)
- The call never reaches the backend: FIR→IR maps it to nothing (`is FirContractCallBlock -> null`). [Fir2IrVisitor.kt, line 1021](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/fir2ir/src/org/jetbrains/kotlin/fir/backend/Fir2IrVisitor.kt)
- All of this is keyed to `kotlin.contracts.contract`; the documentation lists "declare new kinds of contracts" only as a plan. [fir-plugins.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/fir/fir-plugins.md)

**What a third-party plugin can do today (first-hand, Kotlin 2.5.0)**

- *Reading the clauses (E2/E3).* A `FirFunctionChecker` walks the leading statements of `declaration.body`, recognises calls whose resolved `callableId` is the library's `requires`, and gets the lambda body as resolved FIR. Output for `requires { a >= 0 && b.toLong() < Long.MAX_VALUE }`: `WARNING: [demo-verifier] requires clause of type kotlin/Boolean not proven: CMP(>=, R|<local>/a|.R|kotlin/Int.compareTo|(Int(0))) && CMP(<, R|<local>/b|.R|kotlin/Int.toLong|().R|kotlin/Long.compareTo|(…MAX_VALUE|))`, positioned at `main.kt:7:5`.
- *Bytecode without any plugin (E1).* For `inline fun requires(block: () -> Boolean) {}` and `inline fun ensures(block: (Int) -> Boolean) {}` the call sites contain no lambda class, no `invokedynamic`, and the lambda body is never evaluated (a side-effecting condition was not executed). What remains per call is `iconst_0; istore_N; nop` (the inliner's marker local `$i$f$requires`), a line-number entry and SMAP data. The two library functions themselves stay in the library as public static methods.
- *Stripping (E4).* An `IrGenerationExtension` that replaces each such `IrCall` with an empty `IrCompositeImpl` of type `Unit` yields, for `fun divide(a: Int, b: Int): Int { requires { b != 0 }; requires { … }; return a / b }`, exactly `iload_0; iload_1; idiv; ireturn` with only the `return` line in the line-number table.
- *Debug-mode lowering (E5).* With the plugin option `mode=check` the same pass only re-points the call's symbol at a second library function with the same signature, `inline fun requiresChecked(block: () -> Boolean) { if (!block()) throw IllegalArgumentException("requires clause violated") }`; the compiler's normal inliner then inlines the check. Program output: `2`, then `caught: java.lang.IllegalArgumentException: requires clause violated`.
- *Return points (E9).* In IR every explicit return is a `RETURN … from='<function>'` node, expression bodies are a `BLOCK_BODY` with a single `RETURN`, and a `Unit` function that falls off the end has no return node at all.

**Plugins that perform comparable transformations**

- Power-assert rewrites selected calls in an `IrElementTransformerVoidWithContext.visitCall`, building replacement IR with `DeclarationIrBuilder`, and it is configured by function name: "If not specified, the plugin transforms only kotlin.assert() calls". It is still marked Experimental. [PowerAssertCallTransformer.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/power-assert/power-assert-compiler/power-assert.backend/src/org/jetbrains/kotlin/powerassert/PowerAssertCallTransformer.kt), [Power-assert docs](https://kotlinlang.org/docs/power-assert.html) (20 August 2026)
- AtomicFU registers FIR checkers plus an `IrGenerationExtension` (`AtomicfuLoweringExtension`) with per-backend transformers that replace library calls by platform primitives. [AtomicfuComponentRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/atomicfu/atomicfu-compiler/src/org/jetbrains/kotlinx/atomicfu/compiler/extensions/AtomicfuComponentRegistrar.kt)
- Official caution for this kind of work: "Backend plugin development is difficult to do correctly without degrading IDE or debugger performance, so be careful and conservative with your changes." [Custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html)

### Inferences

- Declare the DSL as `inline` functions with empty bodies. Then code compiles and behaves identically without the plugin (IDE without the plugin, a consumer who forgot to apply it), at the cost of one dead store per clause; with the plugin the cost is exactly zero.
- Enforce "clauses come first" with a `FirFunctionCallChecker` that reports any `requires`/`ensures` call that is not in the leading statement run of a function body, mirroring `FirContractNotFirstStatementChecker`. Unlike `contract { }`, the clauses stay ordinary resolved calls, so the lambda bodies are type-checked by the normal resolver for free.
- Lowering `ensures` for debug builds, as an IR pass: (1) at function entry, evaluate every `old(e)` sub-expression of the postcondition into a temporary; (2) rewrite each `RETURN` that targets the function into "store the value in a temporary, run the check with `result` bound to it, return the temporary"; (3) for `Unit` functions also append the check at the end of the body, because there is no trailing return node; (4) leave returns that target lambdas or local functions alone (they carry a different `from` target). Exceptional exits are deliberately not checked unless the DSL defines that.
- The symbol-swap trick (E5) is the cheapest correct lowering for `requires`: no IR building, the inliner does the work, and it automatically works on every backend.
- Line numbers of stripped clauses disappear from the debug information, so breakpoints on contract lines will not bind in release mode; in debug mode they survive because the calls remain.

### Gaps

- The `ensures`/`old` lowering is a design, not a prototype; only `requires` stripping and swapping were run.
- I did not explore whether `FirExpressionResolutionExtension` or the internal `FirFunctionCallRefinementExtension` could give nicer syntax (for example an implicit `result` in `ensures { }`); with plain functions the result type must come from the lambda parameter or an explicit type argument.
- The two official documents disagree on the name of the first JVM lowering phase to dump before (`ExternalPackageParentPatcherLowering` on kotlinlang, `JvmUpgradeCallableReferences` in the repository's basics.md); I did not check which is right for 2.5.0.
- Stripping was only inspected on the JVM backend (javap); the JS build in E13 succeeded in strip mode but I did not inspect its output.

---

## 4. IDE integration of third-party K2 plugins

### Takeaway

IntelliJ IDEA 2026.3 is the first IDE that loads a third-party K2 plugin jar on its own, provided the jar's manifest declares a matching IDE build range; without that the registry key `kotlin.k2.only.bundled.compiler.plugins.enabled` (default `true`) still filters it out. The jar must be binary compatible with the IDE's own compiler build, checkers run inside editor analysis so solver work has to be bounded and cached, and Kotlin Toolchain projects do not benefit yet.

### Cited Findings

- Why this is hard: "Each version of IntelliJ IDEA and Android Studio includes a development version of the Kotlin compiler. This version is specific to the IDE and is not binary compatible with the released Kotlin compiler… For this reason, community plugins aren't loaded by default." [Custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html) (24 November 2026)
- The registry key still exists and still defaults to blocking: `<registryKey key="kotlin.k2.only.bundled.compiler.plugins.enabled" description="Allow only explicitly-compatible or bundled K2 compiler plugins to be used" defaultValue="true" restartRequired="false"/>`. [kotlin.fir.xml](https://github.com/JetBrains/intellij-community/blob/master/plugins/kotlin/fir/resources/kotlin.fir.xml) (master, 2026-12-19)
- The loading rule: "1. Always replace our own plugins … with bundled ones to avoid binary incompatibility. 2. Allow using compiler plugins that have [SINCE_BUILD_ATTR] manifest attribute if the build range matches. 2. Allow using other compiler plugins only if [onlyBundledPluginsEnabled] is set to false; otherwise, filter them." The attributes are `Kotlin-Compiler-Plugin-Since-Build` and `Kotlin-Compiler-Plugin-Until-Build`; they hold IDE build numbers and are compared with the running IDE's build number. [KtCompilerPluginsCache.kt](https://github.com/JetBrains/intellij-community/blob/master/plugins/kotlin/fir/src/org/jetbrains/kotlin/idea/fir/extensions/KtCompilerPluginsCache.kt), [CompilerPluginManifestAttributes.kt](https://github.com/JetBrains/intellij-community/blob/master/plugins/kotlin/bundled-compiler-plugins-support/src/org/jetbrains/kotlin/idea/fir/extensions/CompilerPluginManifestAttributes.kt)
- This is new in 2026.3: the manifest check is present on the `263` branch and on master, and absent on `262`. [KtCompilerPluginsCache.kt on branch 263](https://github.com/JetBrains/intellij-community/blob/263/plugins/kotlin/fir/src/org/jetbrains/kotlin/idea/fir/extensions/KtCompilerPluginsCache.kt), [same file on branch 262](https://github.com/JetBrains/intellij-community/blob/262/plugins/kotlin/fir/src/org/jetbrains/kotlin/idea/fir/extensions/KtCompilerPluginsCache.kt) (read 2026-12-19)
- The tracking issue KTIJ-40152 "Load compiler plugins that declare explicit IDE compatibility" (created 2026-09-06) still shows state *Submitted*, contradicted by the code above and by KTC-6179, which says "KTIJ-40152 was added in IDE 2026.3, meaning that IDE is now loading compatible third-party plugins by default. This works for Gradle, but not KTC just yet!". [KTIJ-40152](https://youtrack.jetbrains.com/issue/KTIJ-40152), [KTC-6179](https://youtrack.jetbrains.com/issue/KTC-6179) (2026-11-27)
- The IDE's compiler is not the released one: branch `263` pins `kotlincVersion=2.5.0-ij263-78`, branch `262` `2.4.20-ij262-52`, master `2.5.20-dev-8123`. [model.properties on 263](https://github.com/JetBrains/intellij-community/blob/263/plugins/kotlin/util/project-model-updater/resources/model.properties)
- Plugin jars and options come from the Kotlin facet that the build-tool import fills in, and only for trusted projects. [KtCompilerPluginsProviderIdeImpl.kt](https://github.com/JetBrains/intellij-community/blob/master/plugins/kotlin/fir/src/org/jetbrains/kotlin/idea/fir/extensions/KtCompilerPluginsProviderIdeImpl.kt)
- What third-party plugins tell users today: Metro documents K2 mode plus setting the registry key to `false` and warns "IDE support is unstable and may change". [Metro installation](https://zacsweers.github.io/metro/latest/installation/) (read 2026-12-19)
- The DevKit's promise for plugins built with it: "IDE support out-of-the-box: your compiler plugin "just works" in IntelliJ-based IDEs (2026.3+). No registry options necessary." [DevKit README](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/README.md). In E14 the jar it built carried `Kotlin-Compiler-Plugin-Since-Build: 263` and `Kotlin-Compiler-Plugin-Until-Build: 263.*` and contained separate class sets for `2.5.0`, `2.5.0-ij263-56` and `2.5.0-ij263-59`.
- KEFS remains the fallback for older IDEs and for development: it fetches an IDE-compatible build, hot-reloads plugin jars from a local repository and disables a plugin that throws. Feature requests for the same in the IDE proper are open (hot reload [KTIJ-40153](https://youtrack.jetbrains.com/issue/KTIJ-40153), graceful exception handling [KTIJ-40154](https://youtrack.jetbrains.com/issue/KTIJ-40154)). [KEFS](https://github.com/Mr3zee/kotlin-external-fir-support)
- Kotlin Toolchain projects: "The IDE support for third-party compiler plugins is best-effort at the moment", KEFS is recommended, and "The current KTC plugin implementation doesn't resolve plugin classpath at all. It special-cases bundled plugins, and creates a fake path-to-plugin-jar if KEFS is detected". [Kotlin Toolchain compiler plugins](https://kotlin-toolchain.org/latest/user-guide/advanced/kotlin-compiler-plugins/) (May 13, 2026), [KTC-6179](https://youtrack.jetbrains.com/issue/KTC-6179) (open, 2026-11-27)

**Performance constraints for checkers in the IDE**

- "The whole FIR plugin API is designed in a way which provides IDE supports for plugins out of box", i.e. the plugin's checkers run inside the IDE's own analysis. [fir-plugins.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/fir/fir-plugins.md)
- Checker rules that exist for IDE reasons: checkers must be stateless and independent, "should aim to avoid traversing the subtree of the element they check", and "Checkers with a smaller scope improve IDE performance because they require fewer elements to be resolved in order to perform checks." Expensive built-in checkers are kept out of the default set ("less performant checkers that are not crucial for regular compilation", enabled by `-Wextra`). [module.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/module.md)
- The IDE's diagnostic visitor checks for cancellation *between* checker components (`checkCanceled()` before each visitor), not inside one, and it swallows and logs checker exceptions so that others still run. A checker that blocks in a solver call therefore cannot be cancelled by typing. [LLFirDiagnosticVisitor.kt](https://github.com/JetBrains/kotlin/blob/master/analysis/low-level-api-fir/src/org/jetbrains/kotlin/analysis/low/level/api/fir/diagnostics/LLFirDiagnosticVisitor.kt) (master, 2026-12-19)
- The Analysis API distinguishes checker kinds because of cost: "Checker kinds control which checkers are run during diagnostic collection, so requesting more kinds means more work"; `EXTENDED` checkers "typically run only in the IDE", `EXPERIMENTAL` ones "might be slow". [KaDiagnosticCheckerKind.kt](https://github.com/JetBrains/kotlin/blob/master/analysis/analysis-api/src/org/jetbrains/kotlin/analysis/api/diagnostics/KaDiagnosticCheckerKind.kt) (master)
- The closest existing plugin pays this price openly: SnaKt runs the Silicon verifier synchronously inside its checker, ships a shaded jar of about 40 MB (Silicon and Scala), and tells Gradle users to raise daemon limits (`-Xss30m`, `-XX:MaxMetaspaceSize=1g`) because the "daemon dies with OutOfMemoryError: Metaspace after roughly a dozen compiles". [SnaKt README](https://github.com/jesyspa/SnaKt) (December 2026)
- Backend extensions matter in the IDE only where it compiles code: IDEs use their compiler "for analysis, and sometimes to compile JVM code for Evaluate Expression and Show Kotlin Bytecode". [DevKit spec](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- Lifetimes differ: a registrar's disposables are released at the end of a CLI compilation but only when the project closes or the module is removed in the IDE, and FIR registrars "can survive FirSession recreation in IDE mode". [CompilerPluginRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/plugin-api/src/org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.kt), [FirExtensionRegistrar.kt](https://github.com/JetBrains/kotlin/blob/master/compiler/fir/plugin.api/src/org/jetbrains/kotlin/fir/extensions/FirExtensionRegistrar.kt)

### Inferences

- For a 2.5-only plugin there are two ways to get red squiggles in IDEA 2026.3 on a Gradle project: ask users to flip the registry key and hope that a jar built against 2.5.0 happens to be compatible with `2.5.0-ij263-NN`, or ship a jar with the manifest range and classes compiled against the IDE's compiler build. The second is what the DevKit automates and is the only one that works without user action.
- Mitigations for solver cost inside the editor, in order of value: (1) a per-function result cache keyed by a hash of the function's FIR plus the contracts of everything it calls, so that re-highlighting unchanged functions costs nothing; (2) a hard time budget per function with an explicit "not verified (timeout)" diagnostic instead of blocking; (3) verify only functions that actually carry clauses (SnaKt's default `targets_with_contract` does this); (4) run the solver in a separate long-lived process so that neither Metaspace nor native solver memory lives in the IDE or the Kotlin daemon, and so that a wait can be abandoned; (5) an "IDE mode" switch that runs only cheap checks (well-formedness of clauses, purity of the expressions) in the editor and leaves proofs to the build.
- There is no documented API that tells a plugin whether it is running in the IDE. A multi-target build can supply different `actual` implementations for IDE compiler versions; a single jar would have to sniff the compiler version string (`-ij263-`). Both are workarounds.
- Statelessness of checkers conflicts with caching; the cache has to live in a session component (`FirExtensionSessionComponent`) or outside the compiler, never in the checker object.

### Gaps

- Nothing here was tested in an actual IDE; all of it is read from sources, issues and documentation.
- I did not determine whether a plugin can register its checkers as extended/IDE-only or CLI-only kinds.
- Android Studio and the Kotlin LSP server were not investigated beyond Metro's note that Android Studio reports unusual compiler versions; LSP support for the Kotlin Toolchain is still in progress ([KTC-6148](https://youtrack.jetbrains.com/issue/KTC-6148)).
- Small discrepancy left open: Metro's table says IDEA 2026.3 uses `2.5.0-dev-7307`, the 263 branch pins `2.5.0-ij263-78`, and the DevKit's known builds for 263 were `ij263-56` and `ij263-59`. They may all describe the same branch at different times.
- I could not confirm the general-availability date of IntelliJ IDEA 2026.3.

---

## 5. Build integration: Gradle, Maven and the Kotlin Toolchain

### Takeaway

Every route ends in the same two compiler arguments, the plugin jar (`-Xplugin=`) and options of the form `plugin:<pluginId>:<key>=<value>`. Gradle has the richest integration (`KotlinCompilerPluginSupportPlugin`), Maven needs a small extension component, and the Kotlin Toolchain (alpha, formerly Amper) supports third-party plugins through `settings.kotlin.compilerPlugins` with Maven coordinates. I verified that route on 0.15.0, including options; it does not accept local modules and Toolchain plugins cannot be published yet.

### Cited Findings

**Gradle**

- A support plugin implements `KotlinCompilerPluginSupportPlugin`: `isApplicable(kotlinCompilation)`, `applyToCompilation(kotlinCompilation): Provider<List<SubpluginOption>>`, `getCompilerPluginId()`, `getPluginArtifact(): SubpluginArtifact` ("The Kotlin Gradle plugin adds this artifact to the relevant Gradle configurations so it can be automatically provided for compilation"). Options are mapped to `"plugin:$pluginId:$key=$value"` and become task inputs; file-valued options exist only with kind `INTERNAL`, i.e. they are not tracked as inputs or outputs. [KotlinGradleSubplugin.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-gradle-plugin-api/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/KotlinGradleSubplugin.kt)
- A jar or project can also be put on the plugin classpath directly, which is how a plugin is applied to another module of the same build: `dependencies { add(PLUGIN_CLASSPATH_CONFIGURATION_NAME, project("...")) }` (quoted in the Toolchain issue that asks for the same). [KTC-5839](https://youtrack.jetbrains.com/issue/KTC-5839) (2026-09-05)
- A plugin author on KGP notes a limitation: "currently file options in KGP are special cased to avoid issues with build cache relocatability but end up not participating in task inputs as a result… Currently plugins can't safely use file options for anything other than debugging like compose or metro reports do". [KTC-5095, comment of 2026-02-11](https://youtrack.jetbrains.com/issue/KTC-5095)
- SnaKt's consumer story is a Gradle plugin id (`org.jetbrains.kotlin.formver`) plus an annotations artifact and raised daemon memory. [SnaKt README](https://github.com/jesyspa/SnaKt)

**Maven**

- Official plugins are enabled in `kotlin-maven-plugin` with `<compilerPlugins><plugin>power-assert</plugin></compilerPlugins>`, a `<dependency>` on the plugin's Maven artifact (`kotlin-maven-power-assert`) inside the plugin declaration, and options as `<pluginOptions><option>power-assert:function=kotlin.assert</option></pluginOptions>`. [Power-assert docs](https://kotlinlang.org/docs/power-assert.html) (20 August 2026)
- A third-party plugin plugs into that mechanism with a Plexus component implementing `KotlinMavenPluginExtension` (`isApplicable`, `getCompilerPluginId`, `getPluginOptions`) whose hint is the name used in `<compilerPlugins>`; the Kotlin repository's own integration test shows a third-party "test-me" plugin wired this way. [KotlinMavenPluginExtension.java](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-maven-plugin/src/main/java/org/jetbrains/kotlin/maven/KotlinMavenPluginExtension.java), [MavenPluginComponent.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-maven-plugin-test/src/it/test-plugins/test-extension/src/main/kotlin/org/jetbrains/kotlin/test/MavenPluginComponent.kt), [consumer pom.xml](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-maven-plugin-test/src/it/test-plugins/use-test-extension/pom.xml)

**Plain `kotlinc`**

- `kotlinc -Xplugin=path-to-plugin.jar` and `-P plugin:org.jetbrains.kotlin.formver:OPTION=SETTING`, as documented by SnaKt for command-line use. [SnaKt README](https://github.com/jesyspa/SnaKt)

**Kotlin Toolchain (`./kotlin`, `module.yaml`)**

- What it is: "The Kotlin Toolchain is a unified entry point into Kotlin with a focus on user experience and IDE support. It includes build tooling functionality as one of its core components." It "is still in the alpha phase, and we expect some things to change." It is the renamed Amper: Metro's setup guide calls it "Kotlin Toolchain (formerly Amper)", the tracker issues still speak of "Amper" versions, and the `./kotlin` wrapper still downloads from the `amper` Maven space (first-hand). [Kotlin Toolchain FAQ](https://kotlin-toolchain.org/latest/faq/) (August 24, 2026), [Kotlin Toolchain docs](https://kotlin-toolchain.org/latest/), [Metro installation](https://zacsweers.github.io/metro/latest/installation/), [KTC-5095](https://youtrack.jetbrains.com/issue/KTC-5095), [JetBrains/kotlin-toolchain](https://github.com/JetBrains/kotlin-toolchain)
- The project at hand uses "Kotlin Toolchain version 0.15.0 (cfb9126, 2026-12-09)"; its defaults include `kotlin.version: 2.5.0`, `compilerPlugins: []`, `freeCompilerArgs: null`, `compileIncrementally: true # enabled for Kotlin compiler >= 2.4.0`, `jvm.jdk.version: 25` (first-hand: `./kotlin --version`, `./kotlin show settings`).
- Built-in, first-class plugin settings exist for all-open, Compose, JS plain objects, serialization, RPC, Lombok, no-arg, Parcelize and Power Assert. [Kotlin Toolchain compiler plugins](https://kotlin-toolchain.org/latest/user-guide/advanced/kotlin-compiler-plugins/) (May 13, 2026)
- Third-party plugins: "Third-party compiler plugins are Kotlin compiler plugins published by community members." They are configured as

  ```yaml
  settings:
    kotlin:
      compilerPlugins:
        - id: org.example.my.plugin
          dependency: org.example:my-plugin:1.0.0
          options:
            myKey1: myValue1
  ```

  where `id` "is defined by the pluginId property in the CommandLineProcessor implementation of the plugin" and `dependency` is "in the form of groupId:artifactId:version Maven coordinates, or a catalog reference". The page shows Koin (`io.insert-koin:koin-compiler-plugin:0.3.0`) and Metro (`dev.zacsweers.metro:compiler:0.11.4`) as examples. [Kotlin Toolchain compiler plugins](https://kotlin-toolchain.org/latest/user-guide/advanced/kotlin-compiler-plugins/)
- It is explicitly a stop-gap: "This is not really meant to be the final way to configure compiler plugins for end users. Ideally, compiler plugin authors would write a Kotlin Toolchain plugin that wraps their compiler plugin… At the moment, they can't publish plugins because the Kotlin Toolchain doesn't support plugin publication yet, so this low-level API is the only way you, as an end user, can configure compiler plugins." [same page](https://kotlin-toolchain.org/latest/user-guide/advanced/kotlin-compiler-plugins/); the plugin preview lists "Packaging and publishing plugins" under missing functionality. [Toolchain plugins overview](https://kotlin-toolchain.org/latest/user-guide/plugins/overview/) (August 24, 2026)
- History in the tracker: third-party compiler plugin support was added in 0.10.0 (KTC-5095, fixed 2026-02-18); `repositories` were honoured for plugin dependencies from 0.11.0 (KTC-5260, fixed 2026-04-14). Still open: "Support loading "local" compiler plugins" (KTC-5839), "Fail early if a compiler plugin dependency is not a compiler plugin" (KTC-5836), IDE loading of compatible plugins (KTC-6179). [KTC-5095](https://youtrack.jetbrains.com/issue/KTC-5095), [KTC-5260](https://youtrack.jetbrains.com/issue/KTC-5260), [KTC-5839](https://youtrack.jetbrains.com/issue/KTC-5839), [KTC-5836](https://youtrack.jetbrains.com/issue/KTC-5836)
- The reference also documents `freeCompilerArgs` ("Pass any compiler option directly."). [module file reference](https://kotlin-toolchain.org/latest/reference/module/)
- Publishing is a preview feature: `repositories` entries with `publish: true`, `settings.publishing` (`enabled`, `group`, `version`), `kotlin publish <repoId>`, including `mavenLocal` and Maven Central. [Publishing libraries](https://kotlin-toolchain.org/latest/user-guide/publishing/libraries/)
- First-hand results on 0.15.0 (2026-12-19):
  - E8: a consumer `module.yaml` with `repositories: [mavenLocal]`, a normal dependency on the contracts library and `compilerPlugins: [{ id: demo.verif.plugin, dependency: demo.verif:plugin:0.1.0, options: { mode: check } }]` compiled with the plugin active: the custom warning appeared and the program printed `caught: java.lang.IllegalArgumentException: requires clause violated`. Several options at once also work.
  - E3/E5: `freeCompilerArgs: [-Xplugin=/abs/path/plugin.jar, -P, plugin:demo.verif.plugin:mode=check]` works too.
  - E6: a local module as plugin dependency fails with `ERROR: Dependencies on local modules are not supported here`.
  - E7: `kotlin publish` to a `file://` repository fails ("Non-https repositories are not supported"); `kotlin publish mavenLocal` works and writes a POM in which `kotlin-compiler-embeddable` has scope `provided`.
  - E13: the same plugin jar was also applied to the JS compilation of a `platforms: [jvm, js]` module.

### Inferences

- Whatever the build tool, the plugin's public contract is tiny: Maven coordinates of one self-contained jar, a `pluginId`, a handful of string options (`mode=strip|check`, a solver timeout, a cache directory), and the coordinates of the runtime DSL library. Gradle and Maven wrappers are convenience layers over that.
- Mapping "debug build asserts, release build strips" onto build tools: in Gradle the support plugin decides per compilation in `applyToCompilation` (for example checks for test compilations or debug variants); in Maven a profile sets the option; in the Kotlin Toolchain it is a per-module `options` entry today.
- For Kotlin Toolchain consumers the plugin jar must not need transitive dependencies resolved by the build tool unless they are in its POM; a self-contained (embedded/shaded) jar avoids the question.

### Gaps

- I did not run Gradle or Maven consumer builds of the prototype; those rows are from sources and documentation.
- Whether `settings.kotlin.compilerPlugins` resolves a plugin's transitive dependencies was not tested (the prototype had none besides the compiler).
- I did not find Kotlin Toolchain release notes; the introduction version of `compilerPlugins` is taken from the issue's fix version. Two JetBrains blog posts about the Amper → Kotlin Toolchain rename could not be fetched (HTTP 403), so the rename is sourced from the documentation, the wrapper and the tracker only.
- A fetched summary of the reference page claimed a default Kotlin version of 2.4.10, contradicted by the local 0.15.0 output (`2.5.0`); I trust the local output.

---

## 6. Kotlin Multiplatform and incremental compilation implications

### Takeaway

A checker on common code runs once per target compilation (verified for jvm + js), and with incremental compilation only the dirty files are re-checked while callees from unchanged files or other modules appear without bodies. Contracts therefore have to be exported into declaration metadata; the 2.5.0 API for that (`addCustomMetadataExtension` / `compilerPluginMetadata`) works across files and modules and makes the incremental compiler re-check callers when a contract changes (verified on JVM). There is no official API for persisting verification results.

### Cited Findings

**Multiplatform**

- "Platform Compilation - Invoked per each target. Input includes source-sets from entire target depends-on graph." For each module in the analysis order the compiler runs the frontend, then "the frontend checkers for module FIR", then FIR2IR; metadata compilation analyses each common source set separately and serialises no IR. The document calls the model temporary. [k2_kmp.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/docs/fir/k2_kmp.md)
- The issue describing the cost ("to compile the platform klib we re-compile all the common sources") is now closed as *Obsolete* (resolved 2026-06-05), without a replacement model being documented there. [KT-57327](https://youtrack.jetbrains.com/issue/KT-57327)
- Checkers choose where they run: "`MppCheckerKind.Platform` means that, in the case of KMP compilation, the checker should run with the session of the leaf platform module for sources of all modules"; `Common` checkers run with the session of the module that owns the source. [module.md](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/checkers/module.md)
- First-hand (E13): in a module with `platforms: [jvm, js]`, a `MppCheckerKind.Common` function checker reported the same warning for the same common file twice, once in the `[jvm]` compilation and once in the `[js]` compilation. The plugin jar, built against the JVM embeddable compiler, was loaded for the JS compilation without changes.
- Gradle lets the support plugin opt out per compilation through `isApplicable(kotlinCompilation)`. [KotlinGradleSubplugin.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-gradle-plugin-api/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/KotlinGradleSubplugin.kt)
- A whole-program IR hook for klib backends does not exist yet. [KT-75442](https://youtrack.jetbrains.com/issue/KT-75442) (open)

**Incremental compilation (first-hand E11, JVM, Kotlin Toolchain 0.15.0 with its default `compileIncrementally: true`)**

Module with `main.kt` (defines `sqrtFloor` with a `requires`, calls `half`) and `other.kt` (defines `half` with a `requires`):

| Step | Change | What the plugin's checkers reported |
|---|---|---|
| 1 | clean build | both files checked; callee `half` seen as `origin=Source bodyAvailable=true` |
| 2 | only `main.kt` touched | only `main.kt` re-checked; callee `half` now `origin=Precompiled bodyAvailable=false`; `other.kt`'s warning is not repeated |
| 3 | only the `requires` clause inside `half` changed | only `other.kt` re-checked; **the caller in `main.kt` is not re-checked** |
| 4 | plugin option `metadata=true` added | full recompilation |
| 5 | only `main.kt` touched | callee `half` is `Precompiled`, but `pluginMetadata=requires(block = … EQEQ(arg0 = n.rem(other = 4), arg1 = 0) …)` is readable |
| 6 | only the `requires` clause inside `half` changed | `other.kt` **and** `main.kt` are re-checked in the same build |

- The metadata mechanism used in steps 4-6 is part of the 2.5.0 API: on the IR side `IrPluginContext.metadataDeclarationRegistrar` is an `IrGeneratedDeclarationsRegistrar` with `addCustomMetadataExtension(irDeclaration, pluginId, data: ByteArray)` / `getCustomMetadataExtension(...)` and `addMetadataVisibleAnnotationsToElement(...)`; on the FIR side the data of deserialised declarations is exposed as `FirDeclaration.compilerPluginMetadata: Map<String, ByteArray>?`. [IrGeneratedDeclarationsRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/ir/backend.common/src/org/jetbrains/kotlin/backend/common/extensions/IrGeneratedDeclarationsRegistrar.kt), [declarationAttributes.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/tree/src/org/jetbrains/kotlin/fir/declarations/utils/declarationAttributes.kt), [Fir2IrIrGeneratedDeclarationsRegistrar.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/fir2ir/src/org/jetbrains/kotlin/fir/backend/Fir2IrIrGeneratedDeclarationsRegistrar.kt)
- Across modules (E12): with the plugin applied to both `lib` and `app`, the checker in `app` sees `demo/lib/half origin=Library bodyAvailable=false; pluginMetadata=requires(block = … EQEQ(arg0 = n.rem(other = 2), arg1 = 0) …)`.
- The other FIR-side metadata hook is off limits: `FirMetadataSerializerPlugin` is `@FirExtensionApiInternals` and documented as "This extension point is temporary and should not be used … DON'T USE IT". [FirMetadataSerializerPlugin.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/fir/fir-serialization/src/org/jetbrains/kotlin/fir/serialization/FirMetadataSerializerPlugin.kt)
- IR lookups are incremental-compilation aware only through the new finders and `recordLookup`. [IrPluginContext.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/compiler/ir/backend.common/src/org/jetbrains/kotlin/backend/common/extensions/IrPluginContext.kt)
- Plugins that need a whole-module view force full recompilation today: the available hook is described by a maintainer as "a very large hammer", and "we don't preserve IR bodies for dependencies at a stage where plugins are called". [KT-91151](https://youtrack.jetbrains.com/issue/KT-91151) (open, 2026-11-02)
- Observation from the builds above: when nothing changed, the Kotlin Toolchain replayed the diagnostics of the last compiler run without recompiling, which after an incremental run means only the warnings of the files compiled last.
- Persistence: I found no compiler API for a plugin-owned cache. Passing a directory as a plugin option works, but KGP does not track such file options as inputs or outputs (see section 5). The DevKit ships an `AbstractIncrementalCompilationTest` fixture and notes `2.3.21` as "the lowest version with working KMP incremental compilation". [DevKit spec](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)

### Inferences

- **Soundness under incremental builds requires exported contracts.** Without them, step 3 is a hole: a strengthened precondition would not be re-checked at existing call sites until something else touches the caller. Writing each function's clauses into metadata fixes it, because the change becomes an ABI change that the incremental compiler propagates.
- The exported form should be a serialisation of the plugin's own contract representation (versioned bytes), not a rendering of IR as in the experiment. The IR extension is the place to write it, which means the FIR checker of the *same* compilation reads clauses from source bodies and the checker of *later* compilations reads them from metadata; both paths must produce the same internal representation.
- Unproven obligations should be **errors**, not warnings, or at least configurable: warnings of unchanged files are not repeated in incremental builds, so a warning-only verifier silently goes quiet.
- On KMP the same common function is verified once per target unless the plugin deduplicates. Options: cache by content hash (also needed for the IDE), apply the plugin only to one compilation via `isApplicable`, or accept the repetition because platform-specific `actual`s can legitimately change what is provable.
- A plugin-owned on-disk cache is feasible (directory under the build directory passed as an option, entries keyed by hash of function FIR + callee contracts + solver version) but must be treated as a pure accelerator, since no build tool will track it.

### Gaps

- Metadata round-tripping was verified for JVM class files only; klib targets (JS, Native, Wasm) and the common metadata compilation were not checked. In E13 the plugin ran in strip mode without metadata.
- I did not test Gradle's incremental compilation or the build cache, only the Kotlin Toolchain's.
- Whether `addCustomMetadataExtension` data counts as ABI for Gradle's compile avoidance (`jvm-abi-gen`) is unknown.
- I did not verify the size limits or stability guarantees of the custom metadata extension, nor how the IDE sees it for source declarations.
- The current KMP compilation model after KT-57327 was closed is not documented in what I read.

---

## 7. Alternatives: Analysis API standalone CLI, detekt rules, KSP, JVM bytecode

### Takeaway

A standalone tool on the Kotlin Analysis API (the route Dokka, KSP2, Android Lint and detekt 2.0 take) is the low-maintenance way to get a CLI or CI verifier: in 2.5 its core is declared stable and the artifact is on Maven Central. But it cannot make an unproven contract a compiler error, cannot strip calls, and gives no editor feedback by itself. KSP cannot see function bodies at all, and a bytecode-level tool is JVM-only and cannot even see contract lambdas that the inliner erased.

### Cited Findings

**Analysis API (standalone)**

- "The Kotlin Analysis API is a library for analyzing Kotlin code at the semantic level… While the Analysis API uses the Kotlin compiler internally, the API layer itself does not expose any compiler internals. The library offers both source and binary backward compatibility for its stable parts." [Analysis API documentation](https://analysis-api.kotlinlang.org/) (read 2026-12-19)
- Standalone mode "is a good fit for linters, documentation generators, code-generating utilities, and other tools that run from the command line or as a part of the build", but "While the core Analysis API is stable in both environments, the API for describing project structure in the Standalone mode is experimental and will change in future releases." The tool must describe modules, classpath, JDK and platform itself; if the description is incomplete "analysis does not fail. Instead, the missing parts are reported as unresolved". [Analysis API documentation](https://analysis-api.kotlinlang.org/), [Standalone mode](https://analysis-api.kotlinlang.org/topics/Standalone/)
- Packaging: "The Analysis API is published to Maven Central as org.jetbrains.kotlin:kotlin-analysis-api… released together with the Kotlin compiler and has the same version… You do not need to add the Kotlin compiler as a separate dependency." Maven Central lists `2.5.0-Beta2`, `2.5.0-RC`, `2.5.0-RC2` and `2.5.0`, so the Central artifact is new with 2.5. A quick-start project exists. [Standalone mode](https://analysis-api.kotlinlang.org/topics/Standalone/), [Maven Central metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-analysis-api/maven-metadata.xml), [analysis-api-quickstart](https://github.com/Kotlin/analysis-api-quickstart)
- Users listed by the documentation: the Kotlin IntelliJ plugin, Kotlin LSP, Dokka, Swift export, Android Lint, Metalava, KSP, detekt. [Analysis API documentation](https://analysis-api.kotlinlang.org/)
- Reading compiler diagnostics through it is possible but experimental: "The diagnostics() entry point, the KaDiagnostics query, and KaDiagnosticCheckerKind are annotated @KaExperimentalApi." In-memory compilation is likewise "Experimental API" and JVM-only. [Diagnostics](https://analysis-api.kotlinlang.org/topics/Diagnostics/), [File compilation](https://analysis-api.kotlinlang.org/topics/File-Compilation/)

**detekt**

- detekt 2.0 is still alpha: `2.0.0-alpha.8` (2026-12-11) "is built against Kotlin 2.5.0" and "now uses the official Kotlin Analysis API dependencies and analyzes code with Kotlin 2.5.0"; custom rules "may need updates for Analysis API 2.5.0, where many declarations moved to new packages". [detekt 2.0.0 changelog](https://detekt.dev/changelog-2.0.0/)
- Its compiler-plugin distribution is gone: "detekt-compiler-plugin has been removed" (2.0.0-alpha.7, 2026-11-29). [detekt 2.0.0 changelog](https://detekt.dev/changelog-2.0.0/)
- Rules with semantic information implement `RequiresAnalysisApi` and call `analyze(expression) { … }`; "The legacy K1 BindingContext was removed in detekt 2.0." On the CLI this needs `--analysis-mode full` with `--classpath` and `--jvm-target`; in KMP projects "Type resolution tasks are currently only generated for JVM and Android targets." [detekt type resolution](https://detekt.dev/docs/gettingstarted/type-resolution) (2.0.0-alpha.8)

**KSP**

- "KSP-based processors can't examine expressions or statements, and they can't modify the source code." and "KSP models declarations and type information, but doesn't give processors access to expressions or function bodies." [KSP overview](https://kotlinlang.org/docs/ksp-overview.html) (23 November 2026)

**JVM bytecode**

- First-hand (E1): with the DSL declared as empty inline functions, the compiled class contains nothing of the contract lambdas, so a bytecode-level tool has nothing to read. The clauses would have to be non-inline (a lambda object or `invokedynamic` per call, i.e. a runtime cost) or be preserved some other way.

**Comparison** (rows are sourced above or in sections 2-6; the last two columns of judgment are mine)

| Criterion | K2 compiler plugin | Analysis API standalone CLI | detekt 2.0 rule set | KSP | Bytecode tool |
|---|---|---|---|---|---|
| Sees function bodies with types | yes, resolved FIR | yes, PSI + `analyze {}` | yes, PSI + `analyze {}` | no | lowered JVM code only |
| API stability (Dec 2026) | unstable, breaks every release | core stable, session setup experimental | detekt 2.0 alpha, follows Analysis API | stable | stable class-file format |
| Failure blocks compilation | yes (error diagnostic) | no, separate task | no, separate task | n/a | no, post-compile |
| Editor feedback | yes in IDEA 2026.3+ with a compatible jar | none unless an IDE plugin is written | via detekt's own IDE plugin (not verified for 2.0) | n/a | none |
| Can strip or lower the calls | yes (IR) | no | no | no | only by rewriting class files |
| Targets | all backends | whatever the session describes | type resolution JVM/Android only | n/a | JVM only |
| Incremental behaviour | compiler's (section 6) | own responsibility | Gradle task level | n/a | own responsibility |

### Inferences

- The alternatives fail on the two requirements that define this project: compile-time enforcement and zero runtime cost through stripping. Only a compiler plugin delivers both; the Analysis API route could deliver the proving but would still need the empty-inline trick (near-zero cost, E1) or a second, tiny stripping plugin.
- The Analysis API is nevertheless the best *second front end*: because the verifier core should not depend on compiler classes anyway (section 1), a later standalone CLI for CI reports or for projects that refuse third-party compiler plugins can reuse the core with a PSI/Analysis-API adapter. It also has the opposite stability profile to the plugin API, which hedges the maintenance risk.
- A detekt rule set is the wrong vehicle for proofs (rule-per-node visitor model, alpha status, no in-compiler mode any more) but a good one for cheap lint-level companions such as "clause not at the start of the function" in projects that already run detekt.
- Mixing is possible: plugin for enforcement and stripping, standalone tool for long-running whole-project proof runs with generous timeouts.

### Gaps

- I did not build anything on the Analysis API; whether standalone sessions load compiler plugins or expose control-flow information was not checked.
- The state of detekt's IntelliJ plugin for 2.0 and of detekt's remaining alpha timeline is unknown.
- No bytecode-level verifier was evaluated here (other researchers cover existing verifiers); the bytecode row is an argument from E1 and general knowledge of JVM lowering, not from a tool test.
- Dokka's and KSP2's current experience with the Analysis API was only confirmed from the "projects using" list; the search results I got on that were from 2023-2024.

---

## 8. The Kotlin Compiler Plugin DevKit (`Kotlin/compiler-plugin-dev-kit`)

### Takeaway

The DevKit is an official but self-described "very experimental" JetBrains-incubator project: a set of Gradle plugins plus runtime and test libraries that build, test and publish one compiler plugin for many compiler and IDE versions in a single multi-release jar. It does not hide FIR or IR, so the verifier's analysis and rewriting code is written against the raw compiler API either way, but it supplies the test harness, the IDE loading and the dependency embedding this project needs. Its jar works outside Gradle: I loaded a DevKit-built jar with the Kotlin Toolchain.

### Cited Findings

**What it is and who maintains it**

- Repository in the `Kotlin` GitHub organisation, Apache-2.0, badges "Kotlin Experimental" and "JetBrains incubator"; created 2026-06-22, last push 2026-12-19, 45 stars and about 90 open issues on that day. [Kotlin/compiler-plugin-dev-kit](https://github.com/Kotlin/compiler-plugin-dev-kit)
- Self-description: "A DevKit for Kotlin compiler plugin development" with the warning "**Here be dragons!** The DevKit is very experimental! Try it out and give feedback!" [README](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/README.md)
- The corresponding Kotlin issue, KT-82617 "DevKit for Kotlin compiler plugins" (created 2025-11-21, state *Backlog*, updated 2026-11-10), lists the goals: support multiple Kotlin versions easily, compiler test infrastructure out of the box, unified publishing, optional bootstrap for Gradle and Maven plugins. kotlinlang refers to it as an "experimental devkit". [KT-82617](https://youtrack.jetbrains.com/issue/KT-82617), [Custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html)

**What it provides** (verbatim from the README)

- "**Multiversioning**: your plugin is built, tested, and published for a plethora of compiler and IDE versions. Simply specify a range of supported versions, and the DevKit works out the relevant compiler and IDE versions, compiling your code against each one."
- "**Source compatibility**: your code is compiled against each version's compiler, meaning that source-compatible changes in the compiler (a new default parameter, for example) don't break your plugin! In other words, you won't get any `ClassNotFoundException`s or `NoSuchMethodError`s"
- "**`expect`/`actual` support**: Each compiler/IDE version is treated as a separate "platform" (in the KMP sense), so you can `expect` some methods to exist, and `actual`ize them for particular compiler versions"
- "**Testing**: JVM, JS, and Gradle functional tests at the palm of your hand! No complex setup necessary; the DevKit configures the needed Kotlin libraries for `kotlin-compiler-internal-test-framework`. Did I mention the tests are multi-versioned too?"
- "**IDE support out-of-the-box**: your compiler plugin "just works" in IntelliJ-based IDEs (2026.3+). No registry options necessary."
- Compatibility statement: "The DevKit supports Kotlin 2.2.0+, Gradle 9.2+, and IntelliJ 2025.1+". [README](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/README.md)

**How it works** (from the spec)

- "Use the DevKit to build Kotlin compiler plugins that support many Kotlin compiler versions from one source tree. It publishes Gradle plugins and runtime/test libraries. Compiler internals are unstable across versions, so the DevKit models a supported Kotlin version as a KMP target. The same `commonMain` sources compile against every version's compiler, with `expect`/`actual` only where declarations genuinely differ. A breaking change appears as a compile error… One multi-release jar then holds every version, and the DevKit picks the matching one at Gradle build time and at compiler and IDE runtime." [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- It is **not** a stability facade. The only API-level help is `compiler-plugin-runtime-compat`: "backported compiler plugins compatibility declarations. It avoids using `expect/actual`, instead preserving source compatibility for renamed/missing declarations." [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- Expected project shape: "A typical compiler plugin has these parts: One compiler plugin; One Gradle support plugin; Support plugins for other build tools, for example Maven or Amper; Zero or more companion libraries". The recommended structure is a composite build in which "The companion libraries use an older KGP, and everything else uses a newer KGP". [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- Gradle side: a settings plugin and `pluginDevKit("compiler-plugin")`, `pluginDevKit("compiler-library")`, `pluginDevKit("gradle-plugin")`; `DevKitSupportPlugin` is an abstract `KotlinCompilerPluginSupportPlugin`; all artifacts share the group `org.jetbrains.kotlin.compiler.plugin.devkit`. [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- Version selection is declarative: "`cliVersions` registers the CLI versions, `ideaVersions` registers the IDE versions, and `testAgainst` registers one exact version"; for `ideaVersions`, "The bounds also become the `since`/`until` build in the plugin manifest, which determines whether the IDE loads the plugin or not." Each version has a `<targetName>Test` task, and `check` runs `allTests`. [multiversioning guide](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/multiversioning/0-multiversioning.md)
- Packaging: the jar carries `Kotlin-Compiler-Plugin-Multi-Release` and, for the IDE, the since/until attributes; "With `compiler-plugin`, the published POM declares no dependencies" (dependencies are embedded in the jar). [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- Its relation to other work is acknowledged: "A significant amount of code, particularly version resolution and gradle plugin testing, is inspired by or copied from Metro"; KEFS "supports DevKit-based compiler plugins since 0.4.0". [README](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/README.md)

**Relation to `Kotlin/compiler-plugin-template`**

- "Use the compiler-plugin-template's `devkit` branch. Alternatively, for a pre-existing project, use the Migration guide". [README](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/README.md)
- The template's default branch `master` is the classic single-version setup (Kotlin 2.5.0, `compileOnly` on `kotlin-compiler`, test fixtures on `kotlin-compiler-internal-test-framework`, Gradle 9.6.1); the `devkit` branch (last commit 2026-12-17, "Update to DevKit 0.2.3") has the same three modules (`:compiler-plugin`, `:plugin-annotations`, `:gradle-plugin`) and the same test-data layout (`testData/box`, `testData/diagnostics`, golden `.fir.txt` / `.ir.txt` dumps) on top of the DevKit, configured with `cliVersions("2.2.0", betaAndRc = BetaAndRc.LATEST)`, `ideaVersions("251", includeRc = true, includeEap = true)`, `useLatestBootstrap()`. [template master](https://github.com/Kotlin/compiler-plugin-template), [template devkit branch](https://github.com/Kotlin/compiler-plugin-template/tree/devkit) (read 2026-12-19)
- Not to be confused with the *Kotlin Compiler DevKit* IntelliJ plugin, a test-running helper recommended by the template. [kotlin-compiler-devkit](https://github.com/JetBrains/kotlin-compiler-devkit)

**Maturity, with dates**

- First release `0.1.0` is dated 2026-11-20 in the changelog; then `0.2.0` (2026-12-04, adds Kotlin 2.5.0 and the multiversioning guide), `0.2.1` (2026-12-14), `0.2.2` and `0.2.3` (both 2026-12-17; the last one fixes plugin loading on Windows). Before that there were only `0.0.4-dev-*` pre-releases. [CHANGELOG](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/CHANGELOG.md)
- The artifacts are on Maven Central (`0.1.0` … `0.2.3`, last updated 2026-12-17). [Maven Central metadata](https://repo1.maven.org/maven2/org/jetbrains/kotlin/compiler/plugin/devkit/compiler-plugin-runtime/maven-metadata.xml)
- Contradiction: the KEFS README and its author guide still say "The dev kit is available only internally at JetBrains for now", contradicted by the public repository and the Maven Central releases above; the KEFS text is stale. [KEFS README](https://github.com/Mr3zee/kotlin-external-fir-support)

**First-hand check (E14, E15; 2026-12-19)**

- I cloned the template's `devkit` branch, narrowed its configuration to `cliVersions("2.5.0", "2.5.0")` and `ideaVersions("263", 263)` (the second argument is an `Int`), and ran `./gradlew :compiler-plugin:assemble` with Gradle 9.6.1. It succeeded in about 2.5 minutes (cold caches) and registered seven targets: `2.5.0`, its four pre-releases, and the IDE builds `2.5.0-ij263-56` and `2.5.0-ij263-59`.
- The resulting jar (9.5 MB) has `Kotlin-Compiler-Plugin-Multi-Release: true`, `Kotlin-Compiler-Plugin-Since-Build: 263`, `Kotlin-Compiler-Plugin-Until-Build: 263.*`, one class directory per version under `META-INF/kotlin/plugin/<id>/versions/`, embedded dependencies, and service entries pointing at generated `DevKitRegistrar` / `DevKitProcessor` classes.
- **That jar works outside Gradle:** a Kotlin Toolchain 0.15.0 project with `freeCompilerArgs: [-Xplugin=<that jar>]` compiled and ran code using the class the template plugin generates (`Hello world`); the same project without the plugin fails with `Unresolved reference 'MyClass'`.
- Narrowing the template to one Kotlin version is not a one-line change: its companion library is built with an older Kotlin Gradle plugin (`kotlinMin = "2.2.0"`) *and has the compiler plugin applied to itself*, so with a 2.5.0-only range the test task failed with `ClassNotFoundException: …SimpleCommandLineProcessor` raised from the DevKit's versioned class loader (no build for the 2.2.0 compiler). Raising `kotlinMin` to 2.5.0 then broke the library's build script on two deprecated DSL calls (`watchosArm32()`, `abiValidation { enabled = true }`). After deleting those two lines, `./gradlew :compiler-plugin:k250Test` passed: the generated suites `JvmBoxTestGenerated[2.5.0]`, `JvmDiagnosticTestGenerated[2.5.0]`, `JsBoxTestGenerated[2.5.0]` and `JsDiagnosticTestGenerated[2.5.0]` ran 2 tests each with 0 failures (E15). So the compiler test framework does work out of the box for Kotlin 2.5.0, once the template is consistently on one version.

**Does it help with the three things the verifier needs?**

- Reading bodies and DSL calls in FIR, reporting diagnostics, rewriting IR: no abstraction is offered; these are written against the compiler API exactly as in section 1 (the DevKit's own entry-point wrappers only replace the registrar and command-line-processor boilerplate). [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)
- What it does add for them: diagnostic and box (codegen + run) tests with golden FIR/IR dumps per compiler version, which is how the compiler's own plugins are tested, and a place to put `actual`s when 2.5.20 changes the diagnostic factory signatures.

**Build-tool assumptions**

- It is a Gradle toolkit ("It publishes Gradle plugins and runtime/test libraries"; "Gradle 9.2+"). Building a plugin with it from the Kotlin Toolchain or plain `kotlinc` is not possible. [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md), [README](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/README.md)
- *Consuming* a DevKit-built plugin does not need Gradle: the jar picks its version at compiler runtime (E14), and the spec foresees "Support plugins for other build tools, for example Maven or Amper". [spec.md](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/spec.md)

### Inferences

- The DevKit changes the recommendation in one respect: it is the reason to build the plugin project with Gradle even though the first version targets a single Kotlin version. A 2.5-only plugin still has at least two binary targets as soon as editor feedback matters (the released 2.5.0 compiler and the `2.5.0-ij263-*` compiler inside IDEA 2026.3), and the DevKit is the only tool that produces a jar the IDE loads without user action.
- Its risks are real: four weeks since the first release, about 90 open issues, "very experimental", a template whose single-version configuration needs manual fixes. Mitigation: keep the plugin's sources layout-compatible with the plain template (`master` branch) so that falling back to a single-version Gradle build costs hours, not days.
- Dependency embedding is directly useful for a verifier: a solver binding or encoder library can be shipped inside the one jar instead of forcing consumers' build tools to resolve it (compare SnaKt's 40 MB shaded jar). Whether native solver libraries survive that packaging needs a test.
- Starting on the template's `master` branch and migrating later is also defensible if IDE feedback is explicitly postponed; the DevKit has a migration guide for existing projects.

### Gaps

- I did not open the jar in an IDE, so "just works in 2026.3+" is the README's claim plus the manifest I saw, not an observed editor session.
- I did not read the open issues individually; the count says little about severity.
- Publishing through the DevKit (Maven Central, Gradle Plugin Portal) and its Gradle functional-test fixtures were not exercised.
- How the DevKit behaves when an embedded dependency ships native libraries (for example Z3 bindings) is unknown.

---

## 9. Build-tool decision: Kotlin Toolchain or Gradle for (a) building the plugin and (b) applying it

### Takeaway

Build the plugin project with **Gradle** (official template; its `devkit` branch if editor feedback matters), publish it to a Maven repository, and keep consuming projects on whatever they use: **Kotlin Toolchain projects can apply the published plugin today** through `settings.kotlin.compilerPlugins`, verified on 0.15.0 with Kotlin 2.5.0. Developing the plugin itself on the Kotlin Toolchain works only as a bare-bones workaround without the compiler test framework, without IDE-loadable builds and without a way to apply the plugin to a sibling module.

### Cited Findings

**(a) Building the plugin itself, as of December 2026**

| Need | Gradle | Kotlin Toolchain 0.15.0 |
|---|---|---|
| Officially supported for plugin development | yes: "Currently, you can develop custom compiler plugins only with Gradle." [kotlinlang](https://kotlinlang.org/docs/custom-compiler-plugins.html) (24 Nov 2026) | not mentioned in its documentation; its plugin preview targets build extensions and lacks publishing [plugins overview](https://kotlin-toolchain.org/latest/user-guide/plugins/overview/) |
| Compile against the compiler | template: `compileOnly` on `kotlin-compiler` [template](https://github.com/Kotlin/compiler-plugin-template) | **works** (E2): `jvm/lib` module with `org.jetbrains.kotlin:kotlin-compiler-embeddable:2.5.0: compile-only`, opt-ins in `settings.kotlin.optIns`, service files under `resources/META-INF/services` |
| Compiler test framework (diagnostic and box tests with golden dumps) | set up by the template and by the DevKit ("the DevKit configures the needed Kotlin libraries for `kotlin-compiler-internal-test-framework`") [README](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/README.md) | **unsupported**: no documented way to run the test generator and wire the framework's runtime classpath; only hand-written tests that invoke the compiler would be possible |
| Apply the plugin to a sample module of the same build | plugin classpath can take a project dependency [KTC-5839](https://youtrack.jetbrains.com/issue/KTC-5839) | **unsupported** (E6; KTC-5839 open). Workarounds that work: publish to `mavenLocal` and reference coordinates (E7/E8), or `freeCompilerArgs: [-Xplugin=<absolute path>]` (E3) with no build ordering between the modules |
| Builds for the IDE's compiler and manifest-based IDE loading | DevKit (`ideaVersions`, since/until manifest) [multiversioning guide](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/docs/multiversioning/0-multiversioning.md) | **unsupported** |
| Per-Kotlin-version artifacts (later) | DevKit multi-release jar, or one publication per version | **unsupported** beyond building separate modules by hand |
| Publishing | standard Gradle publishing; DevKit artifacts are on Maven Central and the Gradle Plugin Portal [CHANGELOG](https://github.com/Kotlin/compiler-plugin-dev-kit/blob/main/CHANGELOG.md) | preview: `kotlin publish` to Maven repositories incl. Maven Central documented; `mavenLocal` verified (E7); `file://` repositories rejected (E7) [publishing docs](https://kotlin-toolchain.org/latest/user-guide/publishing/libraries/) |
| Gradle support plugin for Gradle consumers | yes (`KotlinCompilerPluginSupportPlugin`) [KotlinGradleSubplugin.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-gradle-plugin-api/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/KotlinGradleSubplugin.kt) | not a use case of the tool |
| Wrapper plugin for Toolchain consumers | n/a | **unsupported**: "they can't publish plugins because the Kotlin Toolchain doesn't support plugin publication yet" [Toolchain docs](https://kotlin-toolchain.org/latest/user-guide/advanced/kotlin-compiler-plugins/) |

**(b) Applying the plugin to consumer projects, with options**

| Need | Gradle | Maven | Kotlin Toolchain 0.15.0 |
|---|---|---|---|
| Apply a published plugin | support plugin id, or jar on the plugin classpath [KotlinGradleSubplugin.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-gradle-plugin-api/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/KotlinGradleSubplugin.kt) | `kotlin-maven-plugin` dependency + `<compilerPlugins>`; third parties add a `KotlinMavenPluginExtension` component [extension interface](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-maven-plugin/src/main/java/org/jetbrains/kotlin/maven/KotlinMavenPluginExtension.java) | **supported and verified** (E8): `settings.kotlin.compilerPlugins` with `id`, `dependency` (Maven coordinates), since 0.10.0 [KTC-5095](https://youtrack.jetbrains.com/issue/KTC-5095) |
| Plugin options | typed extension → `SubpluginOption` | `<pluginOptions><option>name:key=value</option>` [Power-assert docs](https://kotlinlang.org/docs/power-assert.html) | **supported and verified** (E8): `options:` map; also raw `-P` via `freeCompilerArgs` (E5) |
| Runtime DSL library | added by the support plugin | manual dependency | manual `dependencies:` entry (E8) |
| Different mode per compilation (checks in tests, strip in main) | `applyToCompilation` per compilation | profiles / executions | per module only; not explored further |
| Editor feedback | IDEA 2026.3+ loads jars with a matching manifest; otherwise registry key (section 4) | not investigated | **not yet**: KTC-6179 open; KEFS is the documented workaround [Toolchain docs](https://kotlin-toolchain.org/latest/user-guide/advanced/kotlin-compiler-plugins/) |
| Plugin from a local jar or module | yes | yes (local repository) | `-Xplugin=` path via `freeCompilerArgs` only (E3); modules unsupported (E6) |

- The DevKit-built jar is consumable by the Kotlin Toolchain as-is (E14), so choosing Gradle + DevKit for the plugin does not exclude Toolchain consumers.
- The Kotlin Toolchain team's own position on the two tools: there is "no conversion tool at the moment" for Gradle projects, and the project "is still in the experimental phase, and we cannot guarantee that all scenarios can be supported". [Kotlin Toolchain FAQ](https://kotlin-toolchain.org/latest/faq/) (August 24, 2026)

### Inferences

- **Recommendation.** Split the work by what each tool is good at:
  1. *Plugin repository → Gradle.* Start from `Kotlin/compiler-plugin-template`. Use the `devkit` branch if diagnostics in IntelliJ are part of the first milestone (I think they should be: a verifier lives or dies by feedback at the cursor); use `master` if the first milestone is CLI-only. Target Kotlin 2.5.0 plus IDEA 263. Modules: compiler plugin (FIR adapter, verifier core, IR pass), the runtime DSL library (`requires`, `ensures`, `old`, checked variants; multiplatform, no dependencies), a Gradle support plugin.
  2. *Publish* the plugin jar and the DSL library to a Maven repository (Maven Central, or `mavenLocal` during development).
  3. *The existing Kotlin Toolchain project stays a consumer* and doubles as the dog-food sample: `repositories: [mavenLocal]`, a dependency on the DSL library, and a `compilerPlugins` entry with `options: { mode: … }`.
- The Kotlin Toolchain cannot be recommended for the plugin repository in December 2026: the three things a plugin author needs daily (compiler test framework, applying the plugin to a sample in the same build, IDE-loadable builds) are each unsupported, and the official documentation names Gradle as the only supported option. The workarounds work (I built, published and consumed the prototype entirely with the Toolchain), so a throwaway spike there is fine; a maintained plugin is not.
- Toolchain consumers lose two things compared with Gradle consumers until JetBrains closes the open issues: editor diagnostics (KTC-6179) and a typed, self-configuring setup (Toolchain plugin publication). Both are on the vendor's side; the plugin does not need to change when they land.
- If the whole project had to stay on one tool, the order of preference would be Gradle for everything over Kotlin Toolchain for everything.

### Gaps

- I did not run a Gradle consumer build of the prototype or of a DevKit-built plugin; the Gradle column of table (b) rests on KGP sources and third-party documentation.
- Maven Central publication was not exercised with either tool.
- Whether the Kotlin Toolchain can express "different plugin options for test and main compilations of the same module" was not checked.
- How a Kotlin Toolchain project picks up a *new* local build of the plugin (caching of `mavenLocal` artifacts with an unchanged version) was not tested systematically; I bumped the version between runs.
