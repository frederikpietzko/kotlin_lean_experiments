# Verifier landscape: architecture and lessons of existing contract-based static verifiers (non-Kotlin)

Research date: 2026-12-19. Release and commit dates were read on that day from the GitHub API / Atom feeds and the GitLab tag feeds of each project.

Conventions used in these notes:
- Code examples come from the linked official pages. After retrieval every code block was compared line by line with the raw source of its page, repository file or paper: 41 of the 44 blocks match in full; the C# example was confirmed against the markdown source of the Microsoft Learn page, the ACSL example against the page's HTML, and the AutoProof example against the paper's text. Indentation can differ from the originals, and examples taken from PDFs (Spec#, AutoProof) were re-indented by hand.
- Quotation marks are used only for wording confirmed in the source: papers were checked against their full text; quotes from documentation, READMEs and project home pages were checked against the raw file or page wherever it could be downloaded; the remaining web quotes rest on text the fetch tool returned as a verbatim quote. Citation markers such as "[9]" are dropped inside quotes. Everything without quotation marks is a paraphrase.
- A few items rest on search-result summaries of a page that could not be opened; each of them says so where it occurs.
- Passages cited to a file in a GitHub repository (Stainless sources and documentation sources, the Code Contracts user manual, the Verus guide chapters on performance and trusted code, the Nagini wiki and contract library, the VerCors wiki page, the VeriFast example) were read from the raw file on the research date, so those quotes and code blocks are exact; typos inside them are the originals'.

## Objective: per-tool profiles (specification syntax, pipeline, erasure, integration, performance, pain points, status)

### Takeaway
Every maintained tool has the same three-stage shape: reuse the host compiler as frontend, translate into a small verification language (Inox, Boogie, Viper, Why3/Coma, or a tool-specific SMT encoding), and discharge with SMT solvers. They differ mainly in where specifications live and how they are erased. The closest analogues to contracts written as library calls at the top of a function body are Stainless (active, v0.11.5 on 2026-12-14), Nagini (active; its contract functions have empty bodies) and Microsoft Code Contracts (dead: last commit 2017, archived 2023), and Code Contracts died from maintenance cost and a weak value proposition, not from its syntax.

### Cited Findings

#### Maintenance status snapshot (as of 2026-12-19)

| Tool | Newest release (date) | Last commit seen | Notes | Source |
|---|---|---|---|---|
| Stainless (Scala) | v0.11.5 (2026-12-14) | 2026-12-18 | 422 stars, 328 open issues; Scala 3.5.0+ only | [releases](https://github.com/epfl-lara/stainless/releases) |
| Inox (Stainless solver layer) | v1.1.0 (2018-03-13) is the latest tagged release | 2026-12-19 | 104 stars; included in the Stainless repository as a git submodule | [repo](https://github.com/epfl-lara/inox) |
| Code Contracts (.NET) | v1.10.20606.1-rc2 (2016-06-06) | 2017-03-11 | Archived read-only 2023-07-15; 891 stars, 205 open issues | [repo](https://github.com/microsoft/CodeContracts) |
| OpenJML (Java) | 21.0.30 (2026-12-07) | 2026-12-11 | 201 stars, 249 open issues | [releases](https://github.com/OpenJML/OpenJML/releases) |
| KeY (Java) | KeY-3.0.0 (2026-07-23); nightly 2026-12-14 | 2026-12-19 | README says current dev version 3.1.0-dev | [releases](https://github.com/KeYProject/key/releases) |
| Dafny | v4.11.0 (2025-08-25) is the latest stable; nightly 2026-12-19 | 2026-12-19 | 3,748 stars, 1,482 open issues | [releases](https://github.com/dafny-lang/dafny/releases) |
| Boogie | v3.5.8 (2026-10-03) | 2026-12-19 | 618 stars | [releases](https://github.com/boogie-org/boogie/releases) |
| Viper (Silicon / Carbon) | tag v.26.08-release (2026-09-07) for both; release tags are half-yearly (v.25.02, v.25.08, v.26.02, v.26.08) | 2026-12-14 / 2026-12-11 | Viper IDE nightly 2026-12-08; Silicon 153 stars, Silver (the language) 102 stars | [Silicon tags](https://github.com/viperproject/silicon/tags) |
| Prusti (Rust) | nightly pre-release v-2026-11-27; the release before the five November 2026 nightlies is dated 2024-02-28 | 2026-11-27 | 1.9k stars; README: "a prototype verifier for Rust" | [releases](https://github.com/viperproject/prusti-dev/releases) |
| Gobra (Go) | v26.09 (2026-10-13) | 2026-12-17 | 275 stars; "prototype verifier for Go programs" | [repo](https://github.com/viperproject/gobra) |
| Nagini (Python) | v1.3.1 (2026-07-06) | 2026-11-26 | 324 stars; release adds ViperServer, LSP and MCP servers | [repo](https://github.com/marcoeilers/nagini) |
| VerCors | no versioned release found; the newest release-feed entry is a rolling wiki-PDF artefact (2026-12-19) | 2026-12-19 | 119 stars | [repo](https://github.com/utwente-fmt/vercors) |
| Verus (Rust) | roughly weekly releases, newest 0.2026.12.13 (2026-12-14); rolling pre-release 0.2026.12.19 (2026-12-19) | 2026-12-19 | 4.4k stars; "under active development" | [releases](https://github.com/verus-lang/verus/releases) |
| Creusot (Rust) | v0.16.0 (2026-12-02) | 2026-12-19 | about 2.0k stars | [repo](https://github.com/creusot-rs/creusot) |
| Kani (Rust) | kani-0.68.0 (2026-09-16) | 2026-12-17 | 3.9k stars, 578 open issues | [releases](https://github.com/model-checking/kani/releases) |
| Flux (Rust) | nightly-2026-12-18 | 2026-12-18 | 957 stars | [repo](https://github.com/flux-rs/flux) |
| verify-rust-std | n/a | 2026-12-19 | contest repo, fork of the std library; 397 stars | [repo](https://github.com/model-checking/verify-rust-std) |
| SPARK / GNATprove | shipped with GNAT Pro and the Alire `gnatprove` crate | 2026-12-18 | 336 stars | [repo](https://github.com/AdaCore/spark2014) |
| Liquid Haskell | v0.9.14.1.2 (2026-12-01) | 2026-12-19 | 1.3k stars; versions track GHC (9.14.1 supported) | [install docs](https://ucsd-progsys.github.io/liquidhaskell/install/) |
| Frama-C | 34.0 "Selenium" (2026-12-14); 33.0 (2026-07-23) | | | [tags](https://git.frama-c.com/pub/frama-c/-/tags) |
| Why3 | 1.9.0 (2026-10-19); 1.8.2 (2025-09-16) | | | [tags](https://gitlab.inria.fr/why3/why3/-/tags) |
| VeriFast | nightly builds only | 2026-10-09 | 545 stars; "research prototype" | [repo](https://github.com/verifast/verifast) |
| AutoProof (Eiffel) | none found | | eiffel.org page (modified 2025-08-07): "The new AutoProof page will appear here shortly." | [eiffel.org](https://www.eiffel.org/node/498) |

#### 1. Stainless (EPFL, Scala)

Specification syntax
- Preconditions are `require(...)` calls at the start of the body, postconditions are `.ensuring(res => ...)` applied to the body block, and termination measures are `decreases(...)` at the start of the body ("It is also possible to add a pre-condition (`require(...)`) _before_ `decreases`"). — [Stainless intro](https://epfl-lara.github.io/stainless/intro.html)
- Verbatim example (precondition + postcondition) — [Stainless intro](https://epfl-lara.github.io/stainless/intro.html):
  ```scala
  def factorial(n: BigInt): BigInt = {
    require(n >= 0)
    if(n == 0) {
      BigInt(1)
    } else {
      n * factorial(n - 1)
    }
  }.ensuring(res => res >= 0)
  ```
- Verbatim example (termination measure) — [Stainless intro](https://epfl-lara.github.io/stainless/intro.html):
  ```scala
  def M(n: BigInt): BigInt = {
    decreases(stainless.math.max(101 - n, 0))
    if (n > 100) n - 10 else M(M(n + 11))
  }.ensuring(_ == (if (n > 100) n - 10 else BigInt(91)))
  ```
- `require` and `ensuring` already exist in the Scala standard library as runtime checks: `require` "Tests an expression, throwing an `IllegalArgumentException` if false", and the docs say "`require` and `ensuring` are intended for use as a means of design-by-contract style specification" that a static analysis tool could consume. Stainless therefore verifies a DSL that the host language already executes. — [Scala Predef API](https://www.scala-lang.org/api/current/scala/Predef$.html)
- Stainless additionally ships `stainless.lang.StaticChecks`: its `require` and `assert` take `@ghost` predicates and have empty bodies (`def require(@ghost pred: => Boolean): Unit = ()`), and its `ensuring` takes a `@ghost` condition and returns the receiver unchanged. These are statically-checked-only variants of the same calls. — [StaticChecks.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/library/stainless/lang/StaticChecks.scala)
- Loop invariants are attached to the loop expression, and `old(a).x` refers to pre-state in postconditions — [Imperative docs](https://epfl-lara.github.io/stainless/imperative.html):
  ```scala
  (while(i < 10) {
    res = res + i
    i = i + 1
  }) invariant(i >= 0 && res >= i)
  ```
- Quantifiers are library calls taking lambdas (`forall((k: K) => !res.contains(k))`). The FAQ says Stainless programs can be compiled to `.class` files provided they avoid constructs such as `choose` and unbounded `forall`, which have no executable meaning. — [Working with existing code](https://epfl-lara.github.io/stainless/wrap.html); [FAQ](https://epfl-lara.github.io/stainless/faq.html)
- Vacuous contracts are addressed explicitly: "A function whose precondition can never hold verifies vacuously", checked with `--sat-precond=all|annotated` and `requireWitness(f(2))`. — [Verification conditions](https://epfl-lara.github.io/stainless/verification.html)

Pipeline
- Stainless "bundles Scala 3 compiler front-end"; the README says it "does not support Scala 2 frontend anymore, only Scala 3.5.0 and later" (last Scala 2.13 release: v0.9.8.7). — [Installation](https://epfl-lara.github.io/stainless/installation.html); [README](https://github.com/epfl-lara/stainless)
- Verification works "by applying a succession of semantic-preserving transformations to the Verifiable Scala fragment" until the program "fits into the fragment supported by Inox". — [Stainless intro](https://epfl-lara.github.io/stainless/intro.html)
- The source makes the staging concrete. The tree languages form a hierarchy ("extraction < inlining < innerfuns < imperative < oo < throwing < methods < xlang"), and the pipeline lowers a program through ten extractors in this order: `xlang`, `innerclasses`, `methods`, `throwing`, `imperative`, `oo`, `innerfuns`, `inlining`, `trace`, `termination`. — [extraction/package.scala](https://github.com/epfl-lara/stainless/blob/main/core/src/main/scala/stainless/extraction/package.scala)
- The same file lists 57 named verification phases (plus 10 for the C backend) with one-line descriptions, among them "MethodLifting" ("Lift methods into dispatching functions"), "AntiAliasing" ("Rewrite field and array mutations"), "ReturnElimination" ("Eliminate `return` expressions"), "ImperativeCodeElimination" ("Eliminate while loops and assignments"), "AdtSpecialization" ("Specialize classes into ADTs (when possible)"), "MeasureInference" ("Infer and inject measures in recursive functions") and "AssertionInjector" ("Insert assertions which verify array accesses, casts, division by zero, etc."). — [extraction/package.scala](https://github.com/epfl-lara/stainless/blob/main/core/src/main/scala/stainless/extraction/package.scala)
- Inox is a "Solver for higher-order functional programs, used by Stainless" that "relies on SMT solvers to solve the constraints it generates": native Z3 by default, external Z3/cvc5/CVC4, and the bundled Princess solver as fallback. Several solvers can run in portfolio mode (`--solvers=smt-z3,smt-cvc5`). — [Inox README](https://github.com/epfl-lara/inox); [Installation](https://epfl-lara.github.io/stainless/installation.html)
- Imperative code is compiled away before verification: assignments become functional operations, array updates become `updated` calls, field updates become copies, loops become functions with postconditions, and `return` is handled by a `ReturnElimination` phase. The price is an aliasing rule: "in any scope, there is at most one pointer to some mutable structure." — [Imperative docs](https://epfl-lara.github.io/stainless/imperative.html)
- Generated verification conditions include postconditions, call-site preconditions, loop invariants, array bounds, ADT invariants and pattern-match exhaustiveness; "A program is correct if all of the generated verification conditions are `valid`." — [Verification conditions](https://epfl-lara.github.io/stainless/verification.html)
- Overflow of fixed-width integers is checked without any annotation: the tutorial states that "By default, Stainless will emit verification conditions to check that arithmetic operations" on sized integers such as `Int` do not overflow, and that wrap-around semantics has to be requested with `stainless.math.wrapping`. The options page lists a flag for the same checks (spelled `--strict-aritmetic` there) without stating its default. — [Tutorial](https://epfl-lara.github.io/stainless/tutorial.html); [Options](https://epfl-lara.github.io/stainless/options.html)

Erasure and ghost code
- Ghost code is marked `@ghost`. "As part of the verification pipeline, Stainless will check that it never encounters a *ghost expression* outside of a *ghost context*. Should the check fail, verification will fail and compilation will be aborted." Ghost expressions are calls to ghost methods, selections of ghost fields, instantiations of ghost classes and references to ghost variables. Ghost contexts are the body of a ghost method, an argument to a ghost parameter, an assignment to a ghost variable or field, and "Anywhere where a value of type ``Unit`` is expected". — [Ghost context](https://epfl-lara.github.io/stainless/ghost.html)
- Erasure is a compiler phase of its own, named `ghost-removal`. It replaces references to ghost symbols, calls to ghost functions, bodies of ghost definitions and arguments for `@ghost` parameters by a zero value of the expected type (`()`, `false`, `0`, `null`), deletes assignments to ghost variables, turns the statically checked `require`, `assert`, `decreases` and `requireWitness` calls into the unit literal, replaces a statically checked `ensuring` by its receiver, and drops the invariant decoration of loops. — [GhostAccessRewriter.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/GhostAccessRewriter.scala)
- Only the `StaticChecks` variants are erased. The extractor returns a flag with each match: `false` for `scala.Predef.require` and `scala.Predef.Ensuring.ensuring`, `true` for the `stainless.lang.StaticChecks` versions, and the erasure phase matches only the `true` cases, so the `Predef` calls stay in the compiled program as run-time checks. — [ASTExtractors.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/ASTExtractors.scala); [GhostAccessRewriter.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/GhostAccessRewriter.scala)
- Two details of that phase show what erasure has to respect. Constructors are never treated as ghost ("we can't remove them anyway"). And after removing the contract wrapper the phase rewrites `val v = e; v` into `e` "to allow for tail recursion elimination", that is, it restores a shape that a later compiler phase depends on. — [GhostAccessRewriter.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/GhostAccessRewriter.scala)
- The Maven Central compiler plugin "verifies the program each time it is compiled, and removes its ghost code"; "Verification and ghost code elimination are on by default; the options ``-P:stainless:verify:false`` and ``-P:stainless:ghost-elim:false`` turn them off". — [Installation](https://epfl-lara.github.io/stainless/installation.html)

Build and IDE integration
- Three delivery forms: a standalone CLI (`stainless File.scala`), an sbt plugin enabled per module (`.enablePlugins(StainlessPlugin)`, verifies on `compile`), and, since 0.11.0, a Scala 3 compiler plugin on Maven Central (`stainless-library` plus `stainless-dotty-plugin`, group `ch.epfl.lara`) that verifies the module each time it is compiled; `-P:stainless:verify:false` skips verification. — [Installation](https://epfl-lara.github.io/stainless/installation.html); [README](https://github.com/epfl-lara/stainless)
- The two forms differ in purpose: "The `stainless` script only verifies programs. To also compile and **run** a Stainless program, use Stainless as a plugin of the Scala 3 compiler: Stainless verifies the program during compilation, then the compiler produces the class files as usual." — [README](https://github.com/epfl-lara/stainless)
- The compiler-plugin setup pins the compiler. The artefacts "work with the Scala 3 compiler that Stainless is built with, which is also on Maven Central under ``ch.epfl.lara``", so the build sets `scalaOrganization := "ch.epfl.lara"` and adds the plugin with `CrossVersion.full`; "the version of Scala is in the name of the plugin artifact". The v0.11.0 release notes require Scala 3.10.1-RC1, a nightly build. — [Installation](https://epfl-lara.github.io/stainless/installation.html); [README](https://github.com/epfl-lara/stainless); [Releases](https://github.com/epfl-lara/stainless/releases)
- Solvers travel with the plugin: "The plugin includes the Z3 native API and Princess, so no solver has to be installed either." — [README](https://github.com/epfl-lara/stainless)
- Build-tool incrementality is switched off, not integrated: "the ``sbt-stainless`` plugin is a more recent addition to Stainless compared to command-line script and is still evolving. For now, there is no incremental compilation support." The sbt plugin passes `-Yskip:sbt-deps,sbt-api` with the comment "skipping the sbt incremental compiler phases because the interact badly with stainless". — [Installation](https://epfl-lara.github.io/stainless/installation.html); [sbt plugin source](https://github.com/epfl-lara/stainless/blob/main/sbt-plugin/src/main/scala/ch/epfl/lara/sbt/stainless/StainlessPlugin.scala)
- Editor support described in the documentation is limited to an output format: the section "Using IDEs with --no-colors option. Emacs illustration" explains that `--no-colors` prints errors as `FileName.scala:LineNo:ColNo: text of the error message`. In plugin mode, errors are reported "just like any other error that would be reported during compilation". — [Installation](https://epfl-lara.github.io/stainless/installation.html)

Compiler-plugin internals (read from the source)
- Phase placement: the plugin is a Scala 3 `StandardPlugin` that adds two phases. The first, named `stainless`, declares `runsAfter = OrderedSet(Pickler.name)` and `runsBefore = OrderedSet(FirstTransform.name)`: it works on fully typed trees, after the phase that "serializes typed trees produced by the `frontendPhases` into TASTy format" and before the compiler's own "High-level transformations" (everything from `firstTransform` to `erasure`). The second phase is `ghost-removal`, scheduled after the first. — [StainlessPlugin.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessPlugin.scala); [GhostAccessRewriter.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/GhostAccessRewriter.scala); [Scala 3 compiler phases](https://github.com/scala/scala3/blob/main/docs/_docs/contributing/architecture/phases.md)
- Per compilation unit, the phase takes the typed tree (`unit.tpdTree`), runs a `FragmentChecker` (ghost propagation, ghost checking, subset checking) and extracts the unit into Stainless' own trees only if the checker reported no errors; unsupported code surfaces as an `UnsupportedCodeException(pos, msg)` that is reported as an error at that position. — [StainlessExtraction.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessExtraction.scala)
- The subset checker's messages name the rule that was broken, for example "Only abstract classes, case classes, anonymous classes, and objects are allowed in Stainless.", "Auxiliary constructors are not allowed in Stainless.", "Variables are only allowed within functions and as constructor parameters in Stainless." and "Stainless `old` is only defined on `this` and variables." — [FragmentChecker.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/FragmentChecker.scala)
- Verification runs inside the compiler run and blocks it: after all units are extracted the phase calls `cb.endExtractions()` and `cb.join()`, emits the report, and only then returns the units to the compiler. A `ReporterAdapter` converts Stainless positions into compiler source positions and forwards each message to the compiler's reporter as an info, warning or error diagnostic. — [StainlessPlugin.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessPlugin.scala)
- Outcome policy: "An invalid verification condition is a compilation error. A condition that Stainless can neither prove nor refute, for instance because of a timeout, is only a warning, which doesn't fail the compilation." The README adds: "so check the verification summary before trusting a run." — [Installation](https://epfl-lara.github.io/stainless/installation.html); [README](https://github.com/epfl-lara/stainless)
- Contracts of dependencies come from the compiler's own serialised trees, not from a separate artefact: "Other libraries written for Stainless are used the same way as the Stainless library, as regular binary dependencies: Stainless reads the definitions that the program uses from their TASTy files." This needs `-Yretain-trees`, which the plugin switches on itself, and units under the `scala` package are skipped because "only a fragment of the Scala standard library is available as Tasty files". — [Installation](https://epfl-lara.github.io/stainless/installation.html); [StainlessPlugin.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessPlugin.scala); [StainlessExtraction.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessExtraction.scala)
- The coupling to compiler internals is visible in the code. The library "is compiled with qualified types, which marks all its definitions as experimental", so the plugin force-enables two experimental language features; one option it cannot enable, because "the compiler decides whether to run the phases of this option before loading the plugin"; and the extraction code carries version-specific workarounds such as "Since Scala 3.10.1, the typed tree of a compilation unit that declares a package, as well as the root tree of a Tasty unit, is wrapped in a `PackageDef` for the empty package". — [StainlessPlugin.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessPlugin.scala); [Installation](https://epfl-lara.github.io/stainless/installation.html); [StainlessExtraction.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessExtraction.scala)
- Recognising contract calls depends on what the compiler has already done to them. `require` and `ensuring` are matched as calls to `scala.Predef` or `stainless.lang.StaticChecks` symbols, but Scala 3's `assert` has to be matched in its expanded form ("Inlined assert call, due to Scala assert being an inline function"). — [ASTExtractors.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/ASTExtractors.scala)
- The standalone tool reuses the same extraction phase inside a truncated compiler pipeline; there "the actual processing is not done as a compiler phase but is done once the compiler finishes". The extracted trees can also be saved and verified again without the sources (`--export-xlang`, `--import-xlang`). — [DottyCompiler.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/DottyCompiler.scala); [README](https://github.com/epfl-lara/stainless)

Performance, caching, feedback
- A persistent VC cache is "on by default" (`--vc-cache`, stored under `.stainless-cache/`); invalid VCs are never cached; since v0.11.2 timeouts are cached too and can be retried with `--recheck-unknown-vcs`. — [Options](https://epfl-lara.github.io/stainless/options.html); [Releases](https://github.com/epfl-lara/stainless/releases)
- `--timeout` bounds each VC, `--z3-rlimit`/`--cvc5-rlimit` are a deterministic alternative, `--functions` restricts the analysis, and `--watch` re-runs on file changes. — [Options](https://epfl-lara.github.io/stainless/options.html)
- Sample summary line from the docs: "total: 19 valid: 17 (3 from cache, 6 trivial) invalid: 2 unknown: 0 time: 0,81". — [Getting started](https://epfl-lara.github.io/stainless/gettingstarted.html)
- Failing VCs come with concrete counterexamples — [Tutorial](https://epfl-lara.github.io/stainless/tutorial.html):
  ```
  [Warning ]  - Result for 'postcondition' VC for max @7:49:
  [Warning ] testMax.scala:7:49:  => INVALID
  [Warning ] Found counter-example:
  [Warning ]   x: Int -> 1879048191
  [Warning ]   y: Int -> -2147483646
  ```
- Documented limit: "Stainless is likely to timeout (or being out of memory) before finding the counterexample." — [Verification conditions](https://epfl-lara.github.io/stainless/verification.html)

Subset and third-party code
- "Verifiable Scala" is a purely functional subset plus the imperative extension. Restrictions include aliasing of mutable structures and closures over mutable state: "First class functions may accept mutable classes as declared type parameters, but they may not capture mutable objects." Since v0.11.0 `???` is treated as `assert(false)`. — [Verifiable Scala](https://epfl-lara.github.io/stainless/verifiablescala.html); [Imperative docs](https://epfl-lara.github.io/stainless/imperative.html); [Releases](https://github.com/epfl-lara/stainless/releases)
- Exceptions: the documentation says "stainless currently requires the `throw` to be provably unreachable, given the `require` specifications, so it will never be executed. There is no support for `try`." The source tree read on the same day contains an `ExceptionLifting` phase ("Lift exceptions into result values of the functions with a `throwing` clause") and a checker message about which exceptions "can be caught in Stainless", so the implementation appears to be ahead of that page. — [Imperative docs](https://epfl-lara.github.io/stainless/imperative.html); [extraction/package.scala](https://github.com/epfl-lara/stainless/blob/main/core/src/main/scala/stainless/extraction/package.scala); [FragmentChecker.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/FragmentChecker.scala)
- What a proof does not cover is documented: there has to be "a precise correspondence between runtime execution semantics and the semantics used in verification, including the SMT solvers invoked", and because Stainless assumes unbounded data and enough stack, "a verified program may crash at run-time due to" stack overflow or heap overflow. — [Limitations of verification](https://epfl-lara.github.io/stainless/limitations.html)
- Unverifiable or foreign code is wrapped: an `@extern` method's body is not extracted, unknown types become the opaque type `?`, extern functions are assumed to mutate their arguments unless marked `@pure`, and "the contracts of its methods are assumed at call sites". Verbatim — [Working with existing code](https://epfl-lara.github.io/stainless/wrap.html):
  ```scala
  @extern @pure
  def empty[K, V]: TrieMapWrapper[K, V] = {
    TrieMapWrapper(TrieMap.empty[K, V])
  }.ensuring { res =>
    forall((k: K) => !res.contains(k))
  }
  ```
- A ghost field can stand in for the state of a wrapped Java object. Two verbatim excerpts from the documentation's case study, which wraps `java.util.ArrayDeque`: the opaque queue sits next to a ghost list, and each `@extern` operation is specified in terms of that list. — [Ghost context](https://epfl-lara.github.io/stainless/ghost.html)
  ```scala
      case class MsgQueue[A](
        @extern @pure
        queue: ArrayDeque[A],
        @ghost
        var msgs: List[A]
      ) {
  ```
  ```scala
        def take(): Option[A] = {
          val result = _take()
          msgs = msgs.tailOption.getOrElse(Nil())
          result
       }.ensuring { res =>
          res == old(this).msgs.headOption
        }

        @extern @pure
        private def _take(): Option[A] = {
          Option(queue.pollFirst())
       }.ensuring { res =>
          res == msgs.headOption
        }
  ```

Maturity signals and adoption
- Six releases (v0.11.0 to v0.11.5) appeared between 27 November and 14 December 2026 (the releases page prints day and month only; the year is confirmed by the API for v0.11.5). They contain breaking changes (for example `???` semantics, equality restrictions) and soundness fixes (three in v0.11.5; a caching unsoundness involving `--sat-precond` in v0.11.2). — [Releases](https://github.com/epfl-lara/stainless/releases)
- Published case studies are academic or research-partner work. The authors of the `LongMap` study "verify the mutable LongMap from the Scala standard library" and report: "Our verification effort led us to find and fix a bug in the original implementation". — [Chassot and Kunčak, arXiv 2107.08824](https://arxiv.org/abs/2107.08824)
- Search-result summary (record page not opened): for a Solar Orbiter instrument file system, about a thousand lines of C were ported to Scala, verified with Stainless and compiled back to C of similar size and performance. — [EPFL record 292424](https://infoscience.epfl.ch/record/292424?ln=en)
- The FAQ's own adoption advice: "It is best to deploy formal verification when starting to develop software." — [FAQ](https://epfl-lara.github.io/stainless/faq.html)

#### 2. Microsoft Code Contracts and Spec#

Specification syntax (Code Contracts)
- "In this embedding, contract specifications appear as method calls at the beginning of methods, where the specification conditions are simply the boolean expressions appearing as arguments to these methods." — [Embedded Contract Languages, SAC 2010](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- Verbatim example from the official docs (contracts for an interface live in a "buddy" class) — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts):
  ```csharp
  void IArray.Insert(int index, Object value)
  {
      Contract.Requires(index >= 0);
      Contract.Requires(index <= ((IArray)this).Count);  // For inserting immediately after the end.
      Contract.Ensures(((IArray)this).Count == Contract.OldValue(((IArray)this).Count) + 1);
  }
  ```
- Special values are dummy library methods: the result is `Contract.Result<T>()` ("the C# compiler is unable to infer types for methods that do not take any arguments, so it requires ... `Contract.Ensures(0 <Contract.Result<int>())`"), pre-state is `Contract.OldValue<T>(e)`, quantifiers are `Contract.ForAll(0, xs.Length, i => ...)` / `Contract.Exists`, and object invariants are `Contract.Invariant(...)` calls inside a method marked `[ContractInvariantMethod]`. — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)
- Writing postconditions at the top of the method collides with host-language rules: "`Out` parameters present a problem because contracts appear before the body of the method, and most compilers do not allow references to `out` parameters in postconditions", so the library adds `Contract.ValueAtReturn(out x)`. — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts); [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- Legacy `if (x == null) throw ...` guards count as preconditions when they precede all other statements and are followed by a contract call or `Contract.EndContractBlock()`. — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)
- Well-formedness rules needed to separate contract code from body code: each pre/postcondition "must post-dominate the entry point of the method", locals initialised in contracts must not be used in the body, contract helpers may not appear in the body, preconditions may mention only members visible to all callers, overriding methods may not add preconditions, and all methods called in contracts must be pure. — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf); [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)

Why contracts-as-code (the designers' argument)
- Stated benefits: "The language of conditions is just the language of expressions in the programming language used"; the IDE gives "highlighting, completion, intellisense, and early feedback on erroneous expressions"; "Refactoring tools work properly on contracts as well, e.g., renaming a parameter will rename any parameter use inside specifications as well. Contrast this to having specifications in attributes or special comments." — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- For tool builders: "Since the specifications are compiled by the existing compiler, the tool writer has no need to duplicate the full compiler infrastructure". Separate specification languages "need to track the evolution of some original language (Spec# vs. C# and JML vs. Java), which means they either don't support the same language, or lag several years behind". — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)

Pipeline
- The standard compilers emit ordinary IL for the contract calls; post-build tools "extract the contracts and use them for both dynamic and static checking". Three tools consumed them: `ccrewrite` (runtime checking), `cccheck` (static checker, internally "Clousot") and `ccdoc` (documentation). — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf); [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- `ccrewrite` moves postconditions to a common exit point (returns become assignments to a `$result$` local), evaluates `OldValue` arguments at entry into fresh locals (only under their dominating guards, so `c == null || ... OldValue(c.Count)` does not crash), consolidates the invariant methods of a type into one generated method that can be called at the end of selected methods such as all public ones, and adds thread-local recursion guards because contract evaluation can otherwise recurse forever. — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- It also rewrites `Contract.Requires(expr)` into `Contract.Requires(expr, "expr")` so that failures can display the source text of the violated condition. — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- `cccheck`/Clousot is not SMT-based deductive verification: it "is based on abstract interpretation instead of solely relying on a theorem prover". Stated advantages: "the checker automatically infers loop invariants letting the user focus only on boundary specifications" and "the analysis is deterministic, in that it does not depend on internals of theorem provers such as random seeding, quantifier instantiation, or matching loops." — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- Clousot "checks every method in isolation using an assume/guarantee reasoning". It can also check implicit obligations (null dereference, array bounds, division by zero, checked overflow), but these are off in the default configuration. It infers postconditions and suggests missing preconditions; a precondition "is only suggested and not inferred as it may be wrong". — [Clousot abstract](https://www.microsoft.com/en-us/research/publication/static-contract-checking-with-abstract-interpretation/); [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- Both tools work on compiled bytecode (CIL). Claimed advantages: language independence, the compiler gives semantics to complex constructs, and "languages change, CIL stays the same". Acknowledged drawback: "high-level structure is lost, so that some additional analysis must be carried out". — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- Bytecode-level extraction was hard exactly where the compiler lowers code: constructors, closures ("closure construction code has to be specially recognized") and iterator methods ("the extraction process must essentially recognize such iterators and partially decompile them"). — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)

Erasure and runtime checks
- "Most methods in the contract class are conditionally compiled; that is, the compiler emits calls to these methods only when you define a special symbol, CONTRACTS_FULL, by using the `#define` directive." The same symbol "lets you write contracts in your code without using `#ifdef` directives; you can produce different builds, some with contracts, and some without." — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)
- The two builds are different programs to the compiler, and the documentation records one consequence: the analysis tools "do not check whether `out` parameters are initialized properly and disregard their mention in the postcondition", so code can pass in a contracts build that the compiler rejects "on a build where the CONTRACTS_FULL preprocessor symbol is not defined (such asa release build)" (typo in the original). — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)
- With runtime checking enabled, "invariants are checked at the end of each public method". — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)
- The designers valued that the plain compiler alone can produce contract-free binaries: "This ability is important for adoption by product teams if they don't trust other tools to modify their code before shipping." — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- Contracts of other assemblies are distributed as contract reference components, which the paper likens to "a rich header file giving detailed contract information" and which also "permit writing contracts for components separately if the component does not originally contain contracts". — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)

Usability engineering in the static checker
- Per-method fixpoint computation is "aborted when a certain timeout is reached (by default 10 seconds)", with an adaptive fallback to cheaper abstract domains for complex methods. — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- "Running synchronously the whole analysis at every build may decrease the user experience. As a consequence we have implemented a caching mechanism to re-analyze a small subset of the code that changed between two builds", plus an "analyze this" command for the method under the cursor. — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- Warnings are ranked by a score, and unknown third-party facts are handled with `Contract.Assume(str != null)`, which is believed statically and checked at runtime; once the library ships its own contracts, Clousot "will inform the user that the assumption is no longer needed". — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)

From the user manual (LaTeX source in the archived repository)
- The manual distinguishes three ways to use contracts for argument validation and attaches a warning to the one with contract checking in all builds: "The risk of using the contract tools in your release build is that you depend on tools that have not reached production quality level." Shipping validation in release builds while using the tools only in debug builds is called "The trickiest combination" and requires hand-written `if`-`then`-`throw` validation. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Run-time checking has five levels. "Full" checks everything; "Pre and Post" drops invariants, asserts and assumes; "Preconditions" also drops `Ensures`; "ReleaseRequires" keeps only legacy and `Requires<E>` preconditions; at "None" all contracts are erased, and "This level is useful mainly for doing benchmarking without any contracts." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- A second option erases by visibility instead of by kind: "*Only Public Surface Contracts* can be used to erase all contracts on methods that are not callable from outside the assembly (even via interfaces). In addition, all `Assume` and `Assert` contracts in all methods are erased." The manual lists two holes: a delegate created from a non-visible method loses its validation, and if a public method delegates validation to a non-visible one, "you will get *no validation* with this box checked, as the validation on the non-visible method is erased." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Preconditions can also be enforced on the caller's side: "Call-site requires checking enables a library writer to produce a library B without runtime `Requires` checks (e.g., for performance reasons), while providing the `Requires` separately in a contract reference assembly"; the rewriter then "will insert the `Requires` checks for the called method at the call-site". The reference assembly is the only channel for contracts between projects: "Without building a contract reference assembly, other projects cannot determine what contracts are present." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Why a failed contract does not simply throw: "thrown exception can be handled", so a failure can be "caught and silently swallowed", and "This is particularly annoying in the case where in your Release build the contract disappears and no exception is thrown, thus resulting in completely different code paths." The stated design rule is that a contract failure must be discoverable even when exceptions are caught. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Costs of the rewriting approach that the manual admits: "Quantifier checking can be expensive at runtime as it may traverse large collections of data" (hence a "Skip Quantifiers" option); "The build within Visual Studio slows down noticeably for solutions with many projects, mainly due to the time it takes to instrument the runtime checks"; and Edit and Continue stops working because that feature "is not aware of the contract rewriting". — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- The contract section of a method is a restricted region: a `return` before its end is rejected ("the contract tools will complain about the return statement found in the contract section"), so existing early-return code had to be reordered. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- The section on the static checker opens with a warning: "Static code checking or verification is a difficult endeavor. It requires a relatively large effort in terms of writing contracts, determining why a particular property cannot be proven, and finding a way to help the checker see the light." Users are advised to "spend enough time using contracts for runtime checking" first. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- The checker runs on a second compilation of the project ("an alternate target for the project with `CONTRACTS_FULL` symbol defined"), ideally in a separate build configuration, because "This avoids slowing down regular build flavors." By default it does not block the build ("Check in Background: This option (on by default) controls whether the running of the static checker will block your build") and does not underline code in the editor: that display is "off by default as the squigglies can be overwhelming if lots of warnings are emitted". — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Result caching is per method: "the analysis tries to avoid analyzing methods whose outcomes cannot possibly change (because no contracts, no code, and no relevant metdata has changed)", and a team can share the cache through a SQL server. The authors describe the uncached cost elsewhere: "The analysis process is quite expensive, and on realistic code, it can vary from a few minutes to several hours." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex); [Barnett et al., A Case for Static Analyzers in the Cloud (paper source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/Papers/CloudotVision/paper.tex)
- Checks for implicit obligations (null dereference, array bounds, arithmetic) are opt-in for a stated reason: "We suggest you do *not* enable the implicit checks initially, as they easily lead to too many warnings if you enable the checking on an existing code base. For a new code base, feel free to enable them initially." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Tools for living with an incomplete checker: an assembly-level switch that turns checking off by default and back on for chosen types or methods ("To not get lost in a sea of warnings, we suggest you focus the static contract checker on a small part of your code and drill down in that area"); a baseline file ("the baseline acts as a filter and warnings already found in the baseline are not shown again"); and a warning-level slider that is "set to Low, i.e., only the most relevant warnings are reported" by default. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- `Contract.Assume` is the bridge between the two modes: "Such assumptions are silently believed by the static verification. However, they are still checked at runtime when using runtime checks. Thus, accidental erroneous assumptions added by programmers can be discovered during testing." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Documented blind spots of the static checker: invariants are checked only at method exits ("It is thus easy to trick the checker into thinking the invariant on `this` holds by calling an empty method on `this`"); quantifier support is limited to simple bodies; "post conditions of async methods are not checked by the static checker"; for closures it "performs no inference or propagation of contracts and will thus emit false warnings"; and "there is no mechanism to provide contracts on delegate types or delegate values". — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Suppressing a single warning is keyed to bytecode offsets, and "Code changes to the method or the contract being violated may invalidate the IL offsets and turn the suppression ineffective." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)

How it was actually used
- A study of 90 open-source projects (43,823 contract clauses across 3.5M lines of code: 68% preconditions, 26% postconditions, 6% object invariants) found that 32,072 clauses (73%) "just check for the presence of data"; the paper's summary rounds this to "75% of the projects' Code Contracts are basic checks for the presence of data (e.g., non-null checks)". — [Schiller et al., ICSE 2014](https://homes.cs.washington.edu/~mernst/pubs/contract-specifications-icse2014.pdf)
- One studied team "does not use cccheck, citing that it is slow and issues too many false positive warnings"; another interviewed developer "was not aware of the static checker". The authors conclude that "tools for static checking, refactoring, and testing with contracts are still relatively immature." — [Schiller et al., ICSE 2014](https://homes.cs.washington.edu/~mernst/pubs/contract-specifications-icse2014.pdf)

Why it was abandoned
- Official position: "Code contracts aren't supported in .NET 5+ (including .NET Core versions). Consider using Nullable reference types instead." (page updated 2026-05-26). — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)
- .NET team member @terrajobst (2018-08-03): "We have stopped investing in code contracts a while ago." and "I wouldn't recommend new code using it."; the stated reason was that most usage was for null handling, which nullable reference types were meant to replace. — [dotnet/docs#6361](https://github.com/dotnet/docs/issues/6361)
- @mike-barnett, co-author of the Code Contracts paper cited above (2018-09-26): "the project is unlikely to be revivied. There is no one left to work on it." A commenter in the same thread: "This part really needs five years and a research team to keep it churning." — [dotnet/docs#6361](https://github.com/dotnet/docs/issues/6361)
- @terrajobst again (2024-08-05/06): "it has never quite taken off, despite significant investment from our side"; "I struggle with believing it being valuable enough to justify the massive cost." In the same comment he names the IL rewriter and the static analysis tool as the parts that were costly to maintain. — [dotnet/docs#6361](https://github.com/dotnet/docs/issues/6361)
- Community post-mortem thread (2016-2017): "this was a research project that never became an official supported product"; "C# 6 did add a lot of changes that affected the rewriter and static checker"; the IL-level approach is "extremely sensitive to compiler/msil changes", and one user reports that across their projects it "needs to be turned off in about 40 of them because of various failures to handle async methods"; another participant wrote of his own team in 2016: "we're not using static checker any more but we still using ccrewrite". — [CodeContracts#409](https://github.com/microsoft/CodeContracts/issues/409)
- The language-level successor proposal (issue title: Champion "Method Contracts", opened 2017-02-14) sits in the csharplang backlog and is shown as closed; the page carries no design-team explanation. — [csharplang#105](https://github.com/dotnet/csharplang/issues/105)

Spec# (the predecessor) and its retrospective
- Spec# was "a superset of C# v2.0" with contracts in the method signature, written "in the programming language itself, not in a secondary logical meta-language". Example from the paper (indentation restored) — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf):
  ```csharp
  public int CrankItUp(int amount)
    requires 0 <= amount;
    ensures Volume() == old(Volume()) + amount;
    ensures result == Volume();
  {
    expose (this) {
      left.Adjust(amount);
      right.Adjust(amount);
    }
    ...
  }
  ```
- Pipeline: Spec# to MSIL to Boogie to verification condition to automated prover (Z3, earlier Simplify). "A method call is modeled by asserting all of the method's preconditions, assigning arbitrary values to anything that the method might modify ..., and then assuming the method's postconditions." — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On the IVL: "the best and most far-reaching single design decision we made in the implementation of the Spec# verifier was to introduce the intermediate language Boogie". — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On being a language superset: "it is not clear that extending an existing language (here, C#) is the best strategy ... it also presents a problem when the base language evolves"; migrating to C# 3 and 4 "would require more development resources than we have". "The engineering overhead associated with being a superset language is a high price to pay." — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On verifying bytecode: for "the syntactic support for iterators in C#, it would be much easier to start with the source constructs than having to verify or first reverse engineer the auxiliary classes and chopped-up method bodies that the compiler emits". — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On dual use: dynamic checking "immediately rewards users for writing specifications". On dropping runtime checks for proved specifications: "it is difficult to preserve the soundness of such optimizations unless the whole program is forced to undergo verfication [sic]. This is practically impossible in the .NET environment where the interoperating languages have neither static nor dynamic checking." — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On what users liked: "Non-null types have proven to be useful and easy to use ... almost universally liked by users". On methodology: "The learning curve of the methodology has been steeper than we would have liked, and non-expert users can have problems knowing what to do in response to certain error messages." — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On expectations: "When programmers see our demos, they often develop a romantic enthusiasm that does not correspond to verification reality"; what the authors call post-installation depression follows "as they encounter difficulties while trying to verify their own programs". — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On loops: many loops needed no user invariant because the verifier inferred simple invariants and reused the method's `modifies` clause. — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- On IDE and library effort: the IDE integration was "far inferior to product-quality integration" and could not use refactoring support "without a prohibitively large engineering investment"; the team "had to put a lot of effort into producing contracts for the existing .NET libraries". — [Spec# experience paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)

#### 3. JML with OpenJML and KeY (Java)

Specification syntax
- JML specifications are written inside Java comments marked with `@` (`//@ ...` lines in the OpenJML tutorial; `/*@ ... @*/` blocks are the other JML-style form, as the VerCors wiki describes). Verbatim — [OpenJML tutorial: Postconditions](https://www.openjml.org/tutorial/Postconditions); [VerCors specification syntax](https://github.com/utwente-fmt/vercors/wiki/Specification-Syntax):
  ```java
  // openjml --esc T_ensures3.java
  public class T_ensures3 {
    //@ requires 0 < a.length;
    //@ ensures \result == a[0];
    public int first(int[] a) {
      return a[0];
    }
  }
  ```
- Loop specifications, quantifiers and frame conditions — [OpenJML tutorial: Loops](https://www.openjml.org/tutorial/Loops):
  ```java
  public void setToRamp(int[] a) {
    //@ maintaining 0 <= i <= a.length;
    //@ maintaining (\forall int k; 0 <= k < i; a[k] == k);
    //@ loop_writes i, a[*];
    //@ decreases a.length - i;
    for (int i = 0; i < a.length; i++) {
        a[i] = i;
    }
    //@ assert \forall int i; 0 <= i < a.length; a[i] == i;
  }
  ```
- "In the current state of deductive verification technology it is essential that all loops have loop specifications." — [OpenJML tutorial: Loops](https://www.openjml.org/tutorial/Loops)
- Pre-state values can be bound with an `old` clause (`//@ old \bigint g = Math.gcd(x,y);`), and ghost state is declared in comments (`//@ ghost int i = x;`, `//@ set i = i + 10;`), which is not "compiled into the Java class". — [Old clause](https://www.openjml.org/tutorial/OldAndOrdering); [Ghost](https://www.openjml.org/tutorial/Ghost)
- Library code that cannot be edited gets specifications in separate `.jml` files found on a "specspath": "The specifications for libraries, such as the Java system library, are all written in separate `.jml` files." For a class with no `.jml` file the tool "uses a default set of specifications". — [Specification files](https://www.openjml.org/tutorial/SpecificationFiles)

OpenJML pipeline and modes
- "OpenJML is a modified version of the OpenJDK compiler." — [OpenJML README](https://github.com/OpenJML/OpenJML)
- Static checking (`openjml --esc`) "is akin to symbolically executing a method for every possible legal set of inputs"; "Each method is checked on its own, using the specifications (not the implementations) of the other methods". — [OpenJML tutorial: Introduction](https://www.openjml.org/tutorial/Introduction)
- Runtime assertion checking uses the same specifications: `openjml --rac` "compiles a Java program with runtime assertions added"; the assertions "are only checked for the particular values of inputs" that occur in a run, and "not all JML constructs are executable; some will be ignored during compilation for RAC." Running needs `jmlruntime.jar` and Java 21 or later. — [RAC compilation](https://www.openjml.org/tutorial/RACCompilation)
- Failure report format — [OpenJML tutorial: Postconditions](https://www.openjml.org/tutorial/Postconditions):
  ```
  T_ensures2.java:19: verify: The prover cannot establish an assertion (Postcondition: T_ensures2.java:4:) in method max4
              if (b > c) return b;   // ERROR: see text!
                         ^
  T_ensures2.java:4: verify: Associated declaration: T_ensures2.java:19:
    //@ ensures \result >= a & \result >= b & \result >= c & \result >= d;
        ^
  2 verification failures
  ```
- Timeouts: `--timeout` applies per solver query and defaults to 300 seconds; `--timeout-method` caps a whole method; `--esc-max-warnings` limits reported failures. — [Time and error limits](https://www.openjml.org/tutorial/TimeAndErrorLimits)
- Integration: command line plus a Language Server Protocol server with an Eclipse plugin and a VS Code extension. — [openjml.org](https://www.openjml.org/)

KeY
- KeY is an "interactive theorem prover ... for formal verification and analysis of Java programs" specified in JML; it needs Java 17+ to run, and Z3, cvc5, CVC4 and Princess are optional back-end solvers. — [KeY README](https://github.com/KeYProject/key)
- KeY 3.0 (announced 2026-07-23) replaces the Recoder parser with JavaParser, adds a modular structure for other target languages (Rust, Solidity) and proof scripts written in JML, and implements records and text blocks. A news item dated 2026-02-25, titled "Towards Java 24", announces a core-team meeting to move to a Java parsing framework that supports Java 24. — [key-project.org](https://www.key-project.org/)

TimSort as the motivating example
- "In 2013, whilst trying to prove the correctness of TimSort ... the CWI Formal Methods Group ... instead identified an error in it". TimSort is the default sort in Java, Android and Python. — [de Gouw and de Boer, ERCIM News 102](https://ir.cwi.nl/pub/23712/23712A.pdf)
- The bug was a wrong invariant: `mergeCollapse` re-establishes `runLen[n-2] > runLen[n-1] + runLen[n]` only for the top three runs, but "it is not sufficient to check only the top 3 runs"; a generated input with many short runs "eventually causes TimSort to crash with an ArrayOutOfBoundsException". — [ERCIM News 102](https://ir.cwi.nl/pub/23712/23712A.pdf)
- The authors fixed the algorithm (check the last four runs) and verified the fix in KeY; the proof "required more than two million rules of inference and thousands of manual steps". Their lesson: "Without tool support and automated theorem proving technology it is hardly possible to come up with correct invariants for non-trivial programs." — [ERCIM News 102](https://ir.cwi.nl/pub/23712/23712A.pdf)
- Search-result summaries (publisher pages not opened): the formal treatment appeared at CAV 2015 (pages 273-289), and an extended journal version, "Verifying OpenJDK's Sort Method for Generic Collections" (Journal of Automated Reasoning, 2017), needed new KeY capabilities such as symbolic state merging. — [CAV 2015 paper](https://rd.springer.com/chapter/10.1007/978-3-319-21690-4_16); [JAR 2017](https://link.springer.com/10.1007/s10817-017-9426-4)
- OpenJDK's reaction, from search-result summaries of the bug tracker (the pages refuse automated access): the 2013 and 2015 fixes enlarged the run-length stack instead of changing `mergeCollapse`, with a reviewer arguing that a larger stack carries no performance-regression risk whereas changing `mergeCollapse` might. A 2018 report asked OpenJDK to modify the algorithm, as Python had done, rather than adjust the stack size again. — [JDK-8072909](https://bugs.openjdk.org/browse/JDK-8072909); [JDK-8203864](https://bugs.openjdk.org/browse/JDK-8203864)
- A 2018 complexity analysis of TimSort states that its authors "uncover a bug in the Java implementation that can cause the sorting method to fail during the execution". — [Auger et al. 2018](https://arxiv.org/abs/1805.08612)

#### 4. Dafny and Boogie

Specification syntax
- Dafny is a "verification-aware programming language that has native support for recording specifications" ([dafny.org](https://dafny.org/)). Contract clauses sit between the signature and the body, and results are named return values. Verbatim — [Dafny guide](https://dafny.org/latest/OnlineTutorial/guide):
  ```dafny
  method MultipleReturns(x: int, y: int) returns (more: int, less: int)
    requires 0 < y
    ensures less < x < more
  ```
  ```dafny
  method m()
  {
    var i, n := 0, 20;
    while i < n
      invariant 0 <= i <= n
      decreases n - i
    {
      i := i + 1;
    }
  }
  ```
  ```dafny
  predicate sorted(a: array<int>)
    reads a
  {
    forall j, k :: 0 <= j < k < a.Length ==> a[j] <= a[k]
  }
  ```
- Verification is modular: "Dafny forgets about the body of every method except the one it is currently working on." Methods "are required to list which parts of memory they modify", and termination is proved "by using `decreases` annotations". — [Dafny guide](https://dafny.org/latest/OnlineTutorial/guide)
- Proof-only code is first class: "A `lemma` is syntactially a ghost method"; "Since a lemma is ghost, it doesn't need to be called at run time"; "The lemma is present solely for its effect on the verification of the program." — [Dafny lemmas tutorial](https://dafny.org/latest/OnlineTutorial/Lemmas)

Pipeline and targets
- Dafny translates to Boogie, "a modeling language, intended as a layer on which to build program verifiers for other languages", which "generates verification conditions that are passed to an SMT solver"; "The default SMT solver is" Z3. Boogie's README lists VCC, HAVOC, Dafny, Chalice, Spec# and Move as clients. — [Boogie README](https://github.com/boogie-org/boogie)
- Dafny "compiles Dafny code to familiar development environments such as C#, Java, JavaScript, Go and Python (with more to come)"; the 4.11.0 notes also mention a Rust backend. IDE support consists of editor plugins on top of an LSP-based language server. — [dafny.org](https://dafny.org/); [Dafny releases](https://github.com/dafny-lang/dafny/releases)

Industrial use at AWS
- The AWS authorization engine ("invoked 1 billion times per second") was rebuilt in Dafny over four years and deployed in 2024; "Rather than prove correct the existing engine, written in Java, we found it more effective to write a new engine in Dafny ... and then compile the result to Java." — [Formally Verified Cloud-Scale Authorization, ICSE 2025](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)
- Size: 15,878 lines of Dafny (11,570 specification and proofs; 1,557 library axiomatization; 2,751 implementation) yielding 3,303 lines of generated Java. — [ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)
- The team wrote its own "idiomatic compiler" instead of using Dafny's Java backend, so that the output was "readable, idiomatic Java code, essentially a transliteration of the source Dafny" and reviewable by the Java engine's operators. — [ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)
- Specifications of foreign Java functions "amount to axioms from the perspective of Dafny", and the specification itself was validated by differential and shadow testing against 10^15 production samples; shadow testing "exposed 7 mismatches owing to inaccuracies or incompleteness of our specification; no issues were found with tools or proofs". — [ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)
- Cedar started with a Dafny model and ported it to Lean: Dafny was chosen for its "balance of usability and ability to automatically prove basic security properties", but meta-theory proofs such as validator soundness are "less suited for Dafny's automation"; the Dafny formalization was deprecated in cedar-spec v3.1.0 (2024-03-08). — [Cedar RFC 32](https://cedar-policy.github.io/rfcs/0032-port-formalization-to-lean.html)

Proof brittleness (details under the instability question below)
- At AWS, "most code or environment changes broke at least one proof, causing delays in deployment by up to 14 days." — [ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)

Status
- The latest stable release is v4.11.0 (2025-08-25); nightly builds and commits continue through 2026-12-19. — [Dafny releases](https://github.com/dafny-lang/dafny/releases)
- Search-result listing (page not opened): a Dafny workshop appears on the POPL 2026 programme. — [Dafny 2026 workshop](https://popl26.sigplan.org/home/dafny-2026)

#### 5. Viper (Silver, Silicon, Carbon) and its frontends

Infrastructure
- Viper is a language and toolset comprising an intermediate verification language and two automatic verifiers: one translates Viper to Boogie (Carbon); the other (Silicon) performs symbolic execution and "uses the Z3 SMT solver to discharge logical queries". — [ETH Viper page](https://www.pm.inf.ethz.ch/research/viper.html)
- The original paper's abstract describes it as "a verification infrastructure whose intermediate language supports an expressive permission model natively", with "two back-end verifiers – one based on symbolic execution and one on verification condition generation". — [Müller, Schwerhoff, Summers, VMCAI 2016](https://conf.researchr.org/details/VMCAI-2016/VMCAI-2016-papers/17/Viper-A-Verification-Infrastructure-for-Permission-based-Reasoning)
- Its distinguishing feature over Boogie and Why3: "Viper has strong support for permission logics such as separation logic and implicit dynamic frames." The language is a simple sequential, object-based, imperative one, with low-level features meant for encoding source languages automatically. It verifies partial correctness. — [Viper tutorial](https://viper.ethz.ch/tutorial/)
- Verbatim — [Viper tutorial](https://viper.ethz.ch/tutorial/):
  ```
  method sum(n: Int) returns (res: Int)
    requires 0 <= n
    ensures  res == n * (n + 1) / 2
  {
    res := 0
    var i: Int := 0;
    while(i <= n)
      invariant i <= (n + 1)
      invariant res == (i - 1) * i / 2
    {
      res := res + i
      i := i + 1
    }
  }
  ```
- Frontends named by ETH: Gobra (Go), Nagini (Python), Prusti (Rust), research prototypes for Chalice and Vyper, and the external VerCors project. ETH presents Viper as an architecture on which new tools "can be developed simply and quickly". — [ETH Viper page](https://www.pm.inf.ethz.ch/research/viper.html)

Prusti (Rust)
- "A prototype verifier for Rust" that by default verifies absence of integer overflows and panics; used through the "Prusti Assistant" VS Code extension or `cargo-prusti` / `prusti-rustc`. — [Prusti README](https://github.com/viperproject/prusti-dev)
- Specifications are attributes whose content is a Rust-like expression: `#[requires(...)]`, `#[ensures(...)]`, with `result` and `old(...)`. Lines from the official user-guide test file — [push_property_1.rs](https://github.com/viperproject/prusti-dev/blob/master/prusti-tests/tests/verify/pass/user-guide/push_property_1.rs):
  ```rust
  #[pure]
  pub fn len(&self) -> usize {
  ```
  ```rust
  #[ensures(result.len() == 0)]
  pub fn new() -> Self {
  ```
  ```rust
  #[ensures(self.len() == old(self.len()) + 1)] // 1. Property
  pub fn push(&mut self, elem: i32) {
  ```
- Omitted contracts default to `true`; unverified code is admitted with `#[trusted]` (the guide's warning example is `#[trusted] #[ensures(false)] fn wrong() {}`). — [Prusti user guide source](https://github.com/viperproject/prusti-dev/blob/master/docs/user-guide/src/verify/prepost.md); [push.md](https://github.com/viperproject/prusti-dev/blob/master/docs/user-guide/src/tour/push.md)
- Encoding idea (OOPSLA 2019 abstract): "We analyse information from the Rust compiler and synthesise a corresponding core proof for the program"; "users can annotate Rust programs with specifications at the abstraction level of Rust expressions"; and "our proofs are constructed and checked automatically without exposing the underlying formal logic". The evaluation covered "several thousand functions from widely-used Rust crates". — [Astrauskas et al., OOPSLA 2019](https://2019.splashcon.org/details/splash-2019-oopsla/31/Leveraging-Rust-Types-for-Modular-Specification-and-Verification)

Gobra (Go)
- Specifications precede the function in `.gobra` files — [Gobra tutorial](https://github.com/viperproject/gobra/blob/master/docs/tutorial.md):
  ```go
  ensures res == (n % 2 == 0)
  decreases
  pure func isEven(n int) (res bool) {
  	return n % 2 == 0
  }
  ```
  ```go
  requires acc(&x.left) && acc(&x.right)
  ensures  acc(&x.left) && acc(&x.right)
  ensures  x.left == old(x.left) + n
  ```
- "By default, Gobra proves partial correctness"; termination needs `decreases` and is mandatory for pure and ghost functions; "Gobra checks that no ghost code influences actual code." It supports "a large subset of Go", with "very limited" support for strings. Used for VerifiedSCION. Runs on the JVM (`java -jar -Xss128m path/to/gobra.jar -i path/to/file`). — [Gobra tutorial](https://github.com/viperproject/gobra/blob/master/docs/tutorial.md); [Gobra README](https://github.com/viperproject/gobra)

Nagini (Python): contracts as ordinary function calls in the body
- "Nagini is an automatic verifier for statically typed Python programs, based on the Viper verification infrastructure" (the installation steps ask for a Python version between 3.12 and 3.14). — [Nagini README](https://github.com/marcoeilers/nagini)
- "Nagini defines its own specification language in the form of a contract library", and "Calls to the functions in this library will have no effect at runtime and can be removed automatically, but will be interpreted as specifications by the Nagini verifier". — [Nagini wiki](https://github.com/marcoeilers/nagini/wiki)
- `Requires` is "Written at the beginning of a function"; `Ensures` is written "at the beginning of a function, **after** the precondition. Alternatively, the postcondition can be declared at the end of a function." Verbatim snippets — [Nagini wiki](https://github.com/marcoeilers/nagini/wiki):
  ```python
  def returnsFive() -> int:
    Ensures(Result() == 5)
    return 5
  ```
  ```python
  Ensures(Result() == Old(c1.value) + Old(c2.value))
  ```
  ```python
  res = []
  for e in l:
      Invariant(list_pred(res))
      Invariant(len(res) == len(Previous(e)))
      res.append(e)
  ```
  ```python
  return Forall(int, lambda i: Implies(0 <= i and i < len(l), l[i] > 0))
  ```
- The contract functions are plain Python functions whose bodies are `pass` (`def Requires(expr: bool) -> bool:`, `def Result() -> Any:`, `def Old(expr: T) -> T:`, each followed by `pass`). — [contracts.py](https://github.com/marcoeilers/nagini/blob/master/src/nagini_contracts/contracts.py)
- Because the calls are meant to be removable, the wiki states non-interference rules for ghost code: "A ghost value must not be assigned to a regular target, and a regular function must not return one."; "Ghost code must not call impure functions, since removing the call would remove its effect."; "Ghost code must not ``return``, ``break``, ``continue`` or ``raise``, and must not use ``try`` or ``with``, since that would change the control flow of the regular program."; "A plain ``assert`` statement is executed at runtime and therefore must not mention ghost state; use the ``Assert`` contract function instead."; and "Ghost code has to terminate". — [Nagini wiki](https://github.com/marcoeilers/nagini/wiki)

VerCors
- "A toolset for the verification of concurrent and parallel programs" for Java, C, OpenCL, OpenMP and its own language PVL, using "JML-style specifications" in `//@` or `/*@ ... @*/` comments ("Since these are simply a kind of comment, regular compilers ignore them"); in PVL "the specifications are inserted directly into the code". — [VerCors README](https://github.com/utwente-fmt/vercors); [Specification syntax](https://github.com/utwente-fmt/vercors/wiki/Specification-Syntax)
- Verbatim, the two comment forms — [VerCors specification syntax](https://github.com/utwente-fmt/vercors/wiki/Specification-Syntax):
  ```java
  //@ requires x>0;
  public int increment(int x) { /* ... */ }

  /*@
  requires x>0;
  requires y>0;
  @*/
  public int add(int x, int y) { /* ... */ }
  ```
- The same page names the characteristic failure of comment-based specifications: "It can be aggravating to spend significant time debugging, just to realise that parts of the specification were put in regular comments and ignored by the tool." It also warns that "the exact interpretation of the comments may vary between tools, so a valid specification in VerCors may not be recognised by another tool and vice versa." — [VerCors specification syntax](https://github.com/utwente-fmt/vercors/wiki/Specification-Syntax)

#### 6. Rust tools

Verus
- Goal and method, as the guide's overview puts it (paraphrased): the aim is full functional correctness of low-level systems code; verification is static and adds no run-time checks; specifications, proofs and executable code are all written in Rust syntax and type-checked by Rust's own type checker; memory and aliasing are handled by lightweight linear type checking and borrowing instead of SMT solving. — [Verus guide](https://verus-lang.github.io/verus/guide/)
- Verbatim (contracts are clauses of the signature inside a `verus!` macro; the result is a named return value) — [Verus guide: requires/ensures](https://verus-lang.github.io/verus/guide/requires_ensures.html):
  ```rust
  use vstd::prelude::*;

  verus! {

  fn octuple(x1: i8) -> (x8: i8)
      requires
          -16 <= x1 < 16,
      ensures
          x8 == 8 * x1,
  {
      let x2 = x1 + x1;
      let x4 = x2 + x2;
      x4 + x4
  }

  } // verus!
  ```
- Error format — [Verus guide: requires/ensures](https://verus-lang.github.io/verus/guide/requires_ensures.html):
  ```
  error: precondition not satisfied
     |
     |         x1 < 16,
     |         ------- failed precondition
  ...
     |     let n = octuple(20);
     |             ^^^^^^^^^^^
  ```
- Three modes: "`spec` code describes properties about programs", "`proof` code proves that programs satisfy properties", "`exec` code is ordinary Rust code that can be compiled and run"; spec and proof are "forms of ghost code". "Verus erases all ghost code before compilation so that it imposes no run-time overhead." — [Modes](https://verus-lang.github.io/verus/guide/modes.html); [requires/ensures](https://verus-lang.github.io/verus/guide/requires_ensures.html)
- Erasure hazard documented by Verus itself: using the verification-only `cfg` flag for conditional compilation "can introduce **unsoundness**", because the verified and the compiled program can differ. — [Ghost erasure](https://verus-lang.github.io/verus/guide/erasure.html)
- Erasure also has a compile-time side effect: "One byproduct of this is that certain identifiers that exist at verification time will not exist at compile time", so an import of a ghost function fails to compile unless it is guarded with `#[cfg(verus_only)]`. — [Ghost erasure (guide source)](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/erasure.md)
- Third-party code: `#[verifier::external_body]` makes Verus "assume the specification without proof" ("wrong specifications can subvert Verus's guarantees!"); `assume_specification` attaches a contract to an existing function; `vstd` ships many standard-library specifications this way. Verbatim — [Calling unverified code](https://verus-lang.github.io/verus/guide/calling-unverified-from-verified.html):
  ```rust
  pub assume_specification<T>[ std::mem::swap::<T> ](a: &mut T, b: &mut T)
      ensures
          *a == *old(b),
          *b == *old(a);
  ```
- Why it is fast (SOSP 2024): spec functions are "pure, total mathematical functions" encoded directly as SMT functions; "Rust's type system means that explicit heap-based reasoning is rarely needed"; Verus "aggressively prunes the context sent to the SMT solver"; and it "selects as few triggers as possible". — [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619)
- Evaluation: "Verus verifies code 3–61x faster and with less effort than the state of the art", on case studies totalling "6.1K lines of implementation and 31K lines of proof". In the singly-linked-list millibenchmark (values read from the paper's Figure 7a, median of 20 single-threaded runs) the times were Verus 0.66 s, Creusot 1.88 s (footnoted in the figure), Dafny 3.83 s, Low* 7.16 s, Prusti 18.80 s. The IronKV port verifies in 41 s versus 445 s for the Dafny original (single core), with 17 MB versus 352 MB of SMT queries. — [Verus SOSP 2024 abstract](https://www.microsoft.com/en-us/research/publication/verus-a-practical-foundation-for-systems-verification/); [paper PDF](https://par.nsf.gov/servlets/purl/10630619)
- Adoption: the project page lists 34 publications and 11 projects using Verus, among them Microsoft's verified persistent-memory storage and VeriSMo, VMware's Anvil controllers, the Atmosphere kernel and a verified version of Asterinas' OSTD. — [Verus publications and projects](https://verus-lang.github.io/verus/publications-and-projects/)

Creusot
- A deductive verifier that "verifies your code is safe from panics, overflows, and assertion failures" and translates Rust to Coma, an intermediate language of the Why3 platform; `cargo creusot` generates Coma and runs Why3find on the verification conditions. — [Creusot README](https://github.com/creusot-rs/creusot); [Creusot guide](https://guide.creusot.rs/)
- Contracts are attributes in a Rust-like logic: the generated starter function carries `#[requires(x@ < i64::MAX@)]` and `#[ensures(result@ == x@ + 1)]`. For mutable borrows, `^v` denotes the value at the end of the borrow: `#[ensures(forall<i> 0 <= i && i < (^v)@.len() ==> (^v)[i] == 0u32)]`, `#[ensures(v@.len() == (^v)@.len())]`. — [Creusot guide](https://guide.creusot.rs/); [examples/all_zero.rs](https://github.com/creusot-rs/creusot/blob/master/examples/all_zero.rs)
- Verified projects named by the README: CreuSAT (a SAT solver) and Krabka (a Kafka broker's key safety algorithms). — [Creusot README](https://github.com/creusot-rs/creusot)

Kani
- A model checker for Rust. Without any annotation it checks many kinds of undefined behaviour, panics (such as `unwrap()` on `None`) and arithmetic overflows; assertions and function contracts add custom properties. A run ends in one of three ways: the property is proved, it is refuted with a counterexample, or Kani runs out of resources. — [Kani docs](https://model-checking.github.io/kani/)
- Proofs are harnesses that resemble tests — [Kani tutorial](https://model-checking.github.io/kani/tutorial-first-steps.html):
  ```rust
  #[cfg(kani)]
  #[kani::proof]
  fn check_estimate_size() {
      let x: u32 = kani::any();
      estimate_size(x);
  }
  ```
- Function contracts are attributes with a closure for the result, checked by a harness and then usable as a verified stub at call sites (behind `-Z function-contracts`) — [Kani contracts](https://model-checking.github.io/kani/reference/experimental/contracts.html):
  ```rust
  #[kani::requires(min != 0 && max != 0)]
  #[kani::ensures(|result| *result != 0 && max % *result == 0 && min % *result == 0)]
  #[kani::recursion]
  fn gcd(mut max: u8, mut min: u8) -> u8 { ... }
  ```
  ```rust
  #[kani::proof_for_contract(gcd)]
  fn check_gcd() {
      let max: u8 = kani::any();
      let min: u8 = kani::any();
      gcd(max, min);
  }
  ```

Flux
- "A refinement type checker plugin for Rust" that "works by extending Rust's types with refinements: logical assertions describing additional correctness requirements that are checked during compilation." — [Flux docs](https://flux-rs.github.io/flux/)
- Specifications are type signatures inside a `#[spec(...)]` attribute. Verbatim (a function whose body does not meet its type, and the resulting diagnostic) — [Flux tutorial](https://flux-rs.github.io/flux/tutorial/01-refinements.html):
  ```rust
  #[spec(fn() -> i32[10])]
  pub fn mk_ten() -> i32 {
      5 + 4
  }
  ```
  ```
  error[...]: refinement type error
    |
  7 |     5 + 4
    |     ^^^^^ a postcondition cannot be proved
  ```
  The same page shows existential refinements for ranges, for example `#[spec(fn() -> i32{v: 0 < v})]` and `#[spec(fn (n:i32) -> i32{v:0<=v && n<=v})]`.
- Flux infers loop invariants automatically and has "limited support for unsafe code". — [Lessons learned from verifying the Rust standard library](https://arxiv.org/html/2510.01072v2)

The Rust standard-library verification effort
- Launched by the Rust Foundation and AWS in November 2024 as a contest with paid challenges; the standard library has roughly 34,000 functions across `core`, `alloc` and `std`. — [Rust Foundation, 2026-09-01](https://rustfoundation.org/?p=120341)
- Year one was manual: 725 Kani harnesses (694 backed by function contracts) and more than 50 VeriFast proofs; manual contract growth plateaued around October 2025. A generator from the Kani team (Autoharness) then produced 16,748 harnesses, of which 11,970 verified; 989 functions have full formal contracts. — [Rust Foundation, 2026-09-01](https://rustfoundation.org/?p=120341)
- Tools in CI: Kani, ESBMC, VeriFast and Flux; under review: Verus, Creusot, KRust and RAPx. — [Rust Foundation, 2026-09-01](https://rustfoundation.org/?p=120341)
- An earlier academic status report counted 27 challenges (9 complete, 6 of them with Kani, 2 with VeriFast) and Kani contracts on 361 of 9,078 unsafe functions and safe abstractions in `core` (3.98%); users often choose Kani because "it is just easier to use Kani than VeriFast". — [Lessons learned (arXiv 2510.01072)](https://arxiv.org/html/2510.01072v2)
- Outcome so far: no previously unknown memory-safety bug, but specification and documentation defects (an incorrect SIMD shift result, missing `unsafe` annotations, wrong SAFETY comments); "Writing a formal specification ... forces a precision that a natural-language comment doesn't always deliver." Generic functions remain the largest gap (the generator skips 9,600 of them). — [Rust Foundation, 2026-09-01](https://rustfoundation.org/?p=120341)

#### 7. SPARK / Ada (GNATprove on Why3)

- Contracts are language aspects of the subprogram declaration. Verbatim — [SPARK User's Guide: subprogram contracts](https://docs.adacore.com/spark2014-docs/html/ug/en/source/subprogram_contracts.html):
  ```ada
  procedure Add_To_Total (Incr : in Integer) with
    Pre => Incr >= 0 and then Total <= Integer'Last - Incr;
  ```
  ```ada
  procedure Add_To_Total (Incr : in Integer) with
    Post => Total = Total'Old + Incr;
  ```
  ```ada
  function Total_Above_Threshold (Threshold : in Integer) return Boolean with
    Post => Total_Above_Threshold'Result = (Total > Threshold);
  ```
  ```ada
  procedure Add_To_Total (Incr : in Integer) with
    Global => (In_Out => Total);
  ```
- Contracts are executable and provable from the same text: "the precondition of a subprogram is checked at run time every time the subprogram is called" when assertions are enabled (for example `-gnata`), and "When a subprogram is analyzed with GNATprove, it checks that the postcondition of a subprogram cannot fail." Missing contracts default to `True`. — [SPARK User's Guide: subprogram contracts](https://docs.adacore.com/spark2014-docs/html/ug/en/source/subprogram_contracts.html)
- Toolchain: `gnat2why` plus AdaCore's fork of Why3, with the provers Z3, cvc5 and Alt-Ergo. — [spark2014 README](https://github.com/AdaCore/spark2014)
- Proof effort is a single dial: `--level=0` runs cvc5 with a 1 s timeout; levels 1 to 4 run cvc5, Z3 and Alt-Ergo with timeouts of 1, 5, 20 and 60 s; counterexamples are on from level 2. A deterministic step limit (`--steps`) is the recommended setting when results must be repeatable across machines, which time-based levels are not. — [How to run GNATprove](https://docs.adacore.com/spark2014-docs/html/ug/en/source/how_to_run_gnatprove.html)
- Incrementality: GNATprove "avoids reanalyzing unchanged files, on a per-unit basis"; `-j` runs in parallel; `--memcached-server` shares proof results; `--replay` re-checks earlier proofs. — [How to run GNATprove](https://docs.adacore.com/spark2014-docs/html/ug/en/source/how_to_run_gnatprove.html)
- Assurance levels and adoption guidance are covered under the incremental-adoption question below. — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Industrial signal (vendor-reported): NVIDIA replaced "critical firmware and software components written in C/C++" with SPARK and claims "a total absence of runtime errors" for its most critical components. — [AdaCore NVIDIA case study](https://www.adacore.com/case-studies/nvidia-adoption-of-spark-new-era-in-security-critical-software-development)
- AdaCore's blog post on NVIDIA's RISC-V firmware (Andrea Bristol, 2025-11-18): "Using SPARK enables NVIDIA to prove the absence of run-time errors such as overflows and memory safety"; the post gives no lines-of-code or proof-time figures. — [AdaCore blog](https://www.adacore.com/blog/proving-safety-at-scale-spark-risc-v-and-nvidias-security-strategy)

#### 8. Briefer profiles

Liquid Haskell (GHC plugin)
- "LiquidHaskell _(LH)_ refines Haskell's types with logical predicates that let you enforce important properties at compile time." It is enabled per module with `{-# OPTIONS_GHC -fplugin=LiquidHaskell #-}` after adding `liquidhaskell` to `build-depends`; an SMT solver (Z3 recommended) must be on the `PATH`. — [Liquid Haskell docs](https://ucsd-progsys.github.io/liquidhaskell/); [Install](https://ucsd-progsys.github.io/liquidhaskell/install/)
- Specifications are special comments. Verbatim — [Liquid Haskell specifications](https://ucsd-progsys.github.io/liquidhaskell/specifications/):
  ```haskell
  {-@ incr :: x:{v: Int | v > 0} -> {v: Int | v > x} @-}
  incr   :: Int -> Int
  incr x = x + 1
  ```
  ```haskell
  {-@ ack :: m:Int -> n:Int -> Nat / [m, n] @-}
  ```
- Each release is tied to one GHC version (ghc-9.14.1 with liquidhaskell-0.9.14.1.2, ghc-9.12.2 with 0.9.12.2.1, ghc-9.10.1 with 0.9.10.1.2, and so on). Because it is a compiler plugin, it works with `ghci`, `ghcid` and other GHC-based tooling, and refinement errors appear as compilation errors. — [Install](https://ucsd-progsys.github.io/liquidhaskell/install/)
- Third-party specifications live in `<Module>_LHAssumptions` modules or `liquid-*` companion packages; specifications for GHC boot libraries are bundled. Non-termination can be allowed with `{-@ lazy foo @-}`, with the warning that "static checks become unsound in functions that do not terminate." — [Install](https://ucsd-progsys.github.io/liquidhaskell/install/); [Specifications](https://ucsd-progsys.github.io/liquidhaskell/specifications/)

Frama-C / ACSL with WP
- ACSL "is a behavioral specification language for C programs" whose design "is inspired of JML"; annotations are `/*@ ... */` comments. Verbatim (line breaks as returned by the extraction tool) — [ACSL page](https://frama-c.com/html/acsl.html):
  ```c
  /*@
    requires \valid(a+(0..n-1));
    assigns  a[0..n-1];
    ensures
    \forall integer i;
      0 <= i < n ==> a[i] == 0;
  */
  void set_to_0(int* a, size_t n){
    size_t i;

    /*@
      loop invariant 0 <= i <= n;
      loop invariant
      \forall integer j;
        0 <= j < i ==> a[j] == 0;
      loop assigns i, a[0..n-1];
      loop variant n-i;
    */
    for(i = 0; i < n; ++i)
      a[i] = 0;
  }
  ```
- The WP plug-in is "based on weakest-precondition calculus", simplifies obligations with an internal prover (Qed) and sends the rest to Alt-Ergo, Z3, CVC4, Coq or any Why3-supported prover; it can use the RTE plug-in's runtime-error obligations. — [Frama-C WP](https://frama-c.com/fc-plugins/wp.html)

Why3
- "A platform for deductive program verification" providing the WhyML language and dispatching verification conditions to many automated provers (Alt-Ergo, cvc5, Z3, Vampire, E and others) and interactive ones (Rocq, PVS, Isabelle/HOL). "WhyML is also used as an intermediate language for the verification of Rust, OCaml, or Ada programs"; users include Frama-C WP, SPARK 2014, EasyCrypt, Creusot and Cameleer. — [why3.org](https://www.why3.org/)
- Verbatim — [Why3 manual](https://www.why3.org/doc/whyml.html):
  ```whyml
  let inverting (a: array int) (b: array int) (n: int)
    requires { n = length a = length b }
    requires { injective a n /\ range a n }
    ensures  { injective b n }
  = for i = 0 to n - 1 do
      invariant { forall j. 0 <= j < i -> b[a[j]] = j }
      b[a[i]] <- i
    done
  ```

VeriFast
- "VeriFast is a research prototype of a tool for modular formal verification of correctness properties of single-threaded and multithreaded C, Rust and Java programs annotated with preconditions and postconditions written in separation logic." Its performance claim: "Since neither VeriFast itself nor the underlying SMT solver need to do any significant search, verification time is predictable and low." — [VeriFast README](https://github.com/verifast/verifast)
- For Rust, the user supplies contracts for `unsafe` functions in "specially marked comments called _annotations_", while for other functions VeriFast "derives a precondition and postcondition from the function's parameter types and return type"; proofs use ghost commands such as `open` and `close` and lemma functions. — [VeriFast Rust reference](https://verifast.github.io/verifast/rust-reference/)
- Verbatim C example from the repository; the contract comments sit between the signature and the body — [examples/swap.c](https://github.com/verifast/verifast/blob/master/examples/swap.c):
  ```c
  void swap(int *a, int *b)
      //@ requires integer(a, ?x) &*& integer(b, ?y);
      //@ ensures integer(a, y) &*& integer(b, x);
  {
      int tmp = *a;
      *a = *b;
      *b = tmp;
  }
  ```

Eiffel AutoProof
- Eiffel has native Design by Contract syntax, which AutoProof verifies. Example from the tool paper (operators as typeset there) — [Tschannen et al., TACAS 2015](https://arxiv.org/pdf/1501.03063):
  ```eiffel
  binary_search (a: ARRAY [INTEGER]; value: INTEGER): INTEGER
    require sorted: is_sorted (a.sequence)
    local low, up, middle: INTEGER
    do
      from low := 1; up := a.count + 1
      invariant
        low_and_up_range: 1 ≤ low and low ≤ up and up ≤ a.count + 1
        result_range: Result = 0 or 1 ≤ Result and Result ≤ a.count
        not_left: across 1 |..| (low−1) as i all a.sequence[i] < value end
        not_right: across up |..| a.count as i all value < a.sequence[i] end
        found: Result > 0 implies a.sequence[Result] = value
      until low ≥ up or Result > 0
      loop
        middle := low + ((up − low) // 2)
        if a[middle] < value then low := middle + 1
        elseif a[middle] > value then up := middle
        else Result := middle end
      variant (a.count − Result) + (up − low) end
    ensure
      present: a.sequence.has (value) = (Result > 0)
      not_present: not a.sequence.has (value) = (Result = 0)
      found_if_present: Result > 0 implies a.sequence[Result] = value
    end
  ```
- "Following the approach pioneered by Spec# ..., AutoProof does not generate VCs directly but translates Eiffel programs into Boogie programs"; "Using Boogie decouples VC generation from processing the source language". Its benchmark suite totals 2,262 lines of code and 2,165 lines of specification, verified in about 204 s. — [Tschannen et al., TACAS 2015](https://arxiv.org/pdf/1501.03063)

### Inferences
- The specification placement requested for the Kotlin tool has two living precedents, not one. Nagini shows that contract calls at the top of the body, implemented as functions with empty bodies, are workable for a compiler-independent verifier; Stainless shows the same for a compiler plugin, with the twist that the postcondition wraps the body instead of preceding it.
- Stainless avoids every problem of writing the postcondition before the body that Code Contracts needed workarounds for (`Contract.Result<T>()`, `ValueAtReturn`, dominance rules) by passing the result as a lambda parameter and attaching `ensuring` after the body. A Kotlin `ensures { result -> ... }` lambda at the top of a function gets the first benefit but not the second, so it still needs explicit rules for what captured variables mean (entry value or exit value) and an `old(...)` form.
- The Code Contracts failure is not evidence against library-call contracts. The recorded causes are: research-project staffing, two expensive binary tools that broke with each compiler release, a static checker users found slow and noisy, and a user base whose contracts were three-quarters null checks, which a type-system feature then absorbed. Kotlin already has null safety, so the Kotlin tool starts where Code Contracts' residual value was: bounds, sizes, state and arithmetic properties.
- Both .NET tools and Spec# operated on bytecode and paid for it whenever the compiler lowered a construct (iterators, closures, async). The living plugin-based tools (Stainless, Liquid Haskell, Flux, Prusti, Verus) operate on the compiler's typed trees or mid-level IR. For Kotlin this points at the compiler-plugin level rather than JVM bytecode, since coroutines, lambdas and inline functions are lowered in comparable ways. The cost of that choice is visible too: Stainless pins an exact compiler build and Liquid Haskell ships one release per GHC version.
- Stainless' release notes show that a persistent VC cache is a soundness-relevant component (it had a caching unsoundness), and Verus' documentation shows that any divergence between the verified and the compiled program (conditional compilation) is one too. A design in which the debug build asserts and the release build strips has to guarantee that both builds are the program that was verified.
- AWS chose to rewrite in a verification language and generate Java rather than verify Java, and then had to write a second compiler to make the output reviewable. A source-level verifier for the production language removes that whole translation layer, which is the main structural advantage of the Kotlin-plugin idea over a Dafny-style workflow.
- Stainless' plugin is the most direct architectural template found: one phase over fully typed trees that checks the subset, extracts and verifies, and a later phase that erases ghost code, both placed before the compiler's own lowering. The Kotlin analogue is a checker over resolved frontend trees plus a backend transformation that removes the contract calls. Keeping erasure a separate, switchable step is what lets Stainless offer verify-only, compile-only and both.
- Where a callee's contract comes from across module boundaries had to be decided by every tool: Stainless reads the typed trees of dependencies from TASTy, Code Contracts needed a separate contract reference assembly, JML and Liquid Haskell use side files. Contracts written as calls inside a function body are invisible in a signature, so the Kotlin tool needs an explicit answer here; whether Kotlin's library formats carry enough of a body to recover such calls is a question for the compiler-API research, and if they do not, an export step into metadata or a side artefact is required.
- Stainless reports an inconclusive proof as a warning and Code Contracts ran its checker in the background by default. Both keep the build green at the price of making unproved obligations easy to overlook. For a tool whose promise is that an erased check was proved, an inconclusive result has to prevent erasure of that check even if it does not fail the build.
- Code Contracts' manual documents the cost of rewriting compiled code after the compiler (slower builds, a broken Edit and Continue). Erasing inside the compiler avoids the extra step, but the verifier then has to coexist with the build tool's incremental compilation, which Stainless' sbt integration sidesteps by switching those phases off.

### Gaps
- Stainless' internals page only says to "consult the code on GitHub or GitLab, as well as papers and PhD dissertations". The pipeline and plugin description above therefore rests on reading seven source files, not on an architecture document, and the tool was not run to confirm behaviour (for example the state of exception support). — [Stainless internals](https://epfl-lara.github.io/stainless/internals.html)
- No industrial user of Stainless beyond research collaborations was found; searches for the commonly mentioned commercial users returned nothing citable.
- Whether Stainless has a language server or a maintained editor plugin was not established: the installation page describes only an output mode for IDEs, and no other page read mentions one.
- The Code Contracts user manual was read from its LaTeX source in the archived repository; whether that source matches the last PDF Microsoft published was not checked.
- The final resolution of JDK-8203864 (whether and when OpenJDK adopted the algorithmic TimSort fix) could not be confirmed because the bug page refused automated access; the account above rests on search-result summaries of the bug tracker.
- The VeriFast example is a C file from its repository; no verbatim Rust or Java VeriFast example was retrieved.
- Prusti's user-guide website returned 404 for every page tried, so examples come from the repository's documentation sources and tests. Only the abstract of the OOPSLA 2019 paper was read (two PDF copies returned 404), so Prusti's concrete Viper encoding (how Rust types become Viper predicates, how the core proof is generated) is not sourced here.
- AutoProof's current availability is unclear: eiffel.org points to a site that did not respond, and no 2025-2026 release information was found.
- Why Dafny has had no stable release since August 2025 was not established; no statement from the maintainers was found.
- Why Prusti published no release between February 2024 and November 2026 was not established.

## Which tools let specifications be ordinary host-language code, and how do they express result, old state, quantifiers, ghost code, loop invariants, termination and third-party specifications?

### Takeaway
Four families exist: marker calls in the body (Code Contracts, Nagini, Stainless), attributes or macros holding host-language expressions (Prusti, Creusot, Kani, Flux, Verus), native contract clauses of a dedicated or extended language (Dafny, Spec#, SPARK, Eiffel, Gobra, Viper, Why3), and structured comments (JML, ACSL, Liquid Haskell, VeriFast, VerCors). Every host-code design had to invent stand-ins for `result` and `old` and a side channel for specifications of code it cannot touch.

### Cited Findings

Where specifications live

| Family | Tools | Type-checked and refactored by the host compiler? | Source |
|---|---|---|---|
| Calls in the function body | Code Contracts (`Contract.Requires(...)`), Nagini (`Requires(...)`), Stainless (`require(...)`, `decreases(...)`, body `.ensuring(...)`) | Yes: "leverage the existing language compiler to perform name and overloading resolution, type checking, and code generation" | [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf); [Nagini wiki](https://github.com/marcoeilers/nagini/wiki); [Stainless intro](https://epfl-lara.github.io/stainless/intro.html) |
| Attributes or macros with host-like expressions | Prusti, Creusot, Kani (`#[kani::ensures(\|result\| ...)]` is a real closure), Flux (`#[spec(...)]` is a type-level mini-language), Verus (`verus!` macro) | Mostly: Verus specifications are type-checked by Rust's type checker; Creusot adds logic-only operators such as `x@` and `^v` | [Verus guide](https://verus-lang.github.io/verus/guide/); [Kani contracts](https://model-checking.github.io/kani/reference/experimental/contracts.html); [Creusot guide](https://guide.creusot.rs/); [Flux tutorial](https://flux-rs.github.io/flux/tutorial/01-refinements.html) |
| Native clauses of a verification-aware or extended language | Dafny, Spec#, SPARK aspects, Eiffel, Gobra (`.gobra` files), Viper, WhyML | Yes, by that language's own compiler | [Dafny guide](https://dafny.org/latest/OnlineTutorial/guide); [SPARK UG](https://docs.adacore.com/spark2014-docs/html/ug/en/source/subprogram_contracts.html); [Gobra tutorial](https://github.com/viperproject/gobra/blob/master/docs/tutorial.md) |
| Structured comments | JML (`//@`), ACSL (`/*@ */`), Liquid Haskell (`{-@ @-}`), VerCors, VeriFast | No: invisible to the host compiler ("regular compilers ignore them"), parsed by the tool | [OpenJML tutorial](https://www.openjml.org/tutorial/Postconditions); [ACSL](https://frama-c.com/html/acsl.html); [LH specifications](https://ucsd-progsys.github.io/liquidhaskell/specifications/); [VerCors wiki](https://github.com/utwente-fmt/vercors/wiki/Specification-Syntax) |

- Comment-based specifications fail silently when the marker is wrong: "It can be aggravating to spend significant time debugging, just to realise that parts of the specification were put in regular comments and ignored by the tool." — [VerCors specification syntax](https://github.com/utwente-fmt/vercors/wiki/Specification-Syntax)

Position of the postcondition
- As calls at the top of the body, before the code they describe: Code Contracts ("contract specifications appear as method calls at the beginning of methods") and Nagini, where `Ensures` is written "at the beginning of a function, **after** the precondition. Alternatively, the postcondition can be declared at the end of a function." — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf); [Nagini wiki](https://github.com/marcoeilers/nagini/wiki)
- As a wrapper around the body: Stainless' `{ ... }.ensuring(res => ...)`. — [Stainless intro](https://epfl-lara.github.io/stainless/intro.html)
- Outside the body, in or next to the signature: clauses (Dafny, Verus, Spec#, SPARK), attributes (Prusti, Creusot, Kani) and comments (JML, ACSL, VeriFast). — [Dafny guide](https://dafny.org/latest/OnlineTutorial/guide); [Verus guide](https://verus-lang.github.io/verus/guide/requires_ensures.html); [OpenJML tutorial](https://www.openjml.org/tutorial/Postconditions)

Result values
- Dummy generic method: `Contract.Result<T>()`, because "Languages typically don't have an expression form for this result value"; the type argument often has to be written out. — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- Dummy function: Nagini's `Result()` (declared `-> Any`). — [contracts.py](https://github.com/marcoeilers/nagini/blob/master/src/nagini_contracts/contracts.py)
- Lambda or closure parameter: Stainless `.ensuring(res => res >= 0)`; Kani `#[kani::ensures(|result| ...)]`. — [Stainless intro](https://epfl-lara.github.io/stainless/intro.html); [Kani contracts](https://model-checking.github.io/kani/reference/experimental/contracts.html)
- Named return value: Dafny `returns (y: int)`, Verus `-> (x8: i8)`, Gobra `(res bool)`, Viper `returns (res: Int)`. — [Dafny guide](https://dafny.org/latest/OnlineTutorial/guide); [Verus guide](https://verus-lang.github.io/verus/guide/requires_ensures.html); [Viper tutorial](https://viper.ethz.ch/tutorial/)
- Reserved identifier or attribute: `result` (Spec#, Prusti, Creusot), `\result` (JML), `F'Result` (SPARK), `Result` (Eiffel). — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf); [OpenJML tutorial](https://www.openjml.org/tutorial/Postconditions); [SPARK UG](https://docs.adacore.com/spark2014-docs/html/ug/en/source/subprogram_contracts.html)

Old state
- `Contract.OldValue<T>(e)` comes with a list of restrictions (no nesting, the expression must be evaluable in the pre-state, no reference to the result, limits inside quantifier lambdas), and the rewriter must evaluate it only under its guard conditions. — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts); [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- A parameter mentioned in a Code Contracts postcondition means its entry value: "referring to a paramter p in a postcondition has the meaning OldValue(p)". — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- Others: `old(e)` (Stainless, Spec#, Prusti, Gobra, Verus `*old(b)`), `Old(e)` (Nagini), `Total'Old` (SPARK), an `old` clause binding a pre-state value (JML), and Creusot's inverse view, where `^v` is the final value of a mutable borrow. — [Stainless imperative](https://epfl-lara.github.io/stainless/imperative.html); [Nagini wiki](https://github.com/marcoeilers/nagini/wiki); [OpenJML old clause](https://www.openjml.org/tutorial/OldAndOrdering); [all_zero.rs](https://github.com/creusot-rs/creusot/blob/master/examples/all_zero.rs)

Quantifiers
- Host-code tools express them as higher-order library calls: "modern languages now provide support for closures, making it possible to express quantifiers as helper methods" (`Contract.ForAll(0, xs.Length, i => ...)`); "Unbounded quantification can be expressed as well, but poses obvious problems for runtime checking." — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- Same pattern elsewhere: Stainless `forall((k: K) => ...)`, Nagini `Forall(int, lambda i: Implies(...))`; Verus adds syntax and trigger annotations (`forall|i: int| 0 <= i < s.len() ==> #[trigger] is_even(s[i])`). — [Stainless wrap](https://epfl-lara.github.io/stainless/wrap.html); [Nagini wiki](https://github.com/marcoeilers/nagini/wiki); [Verus forall](https://verus-lang.github.io/verus/guide/forall.html)

Ghost code and lemmas
- Stainless `@ghost` with a checked ghost/non-ghost separation; Dafny `ghost` and `lemma`; Verus `spec`/`proof` modes; Gobra `ghost` parameters ("Gobra checks that no ghost code influences actual code"); JML `//@ ghost` and `//@ set`. — [Stainless ghost](https://epfl-lara.github.io/stainless/ghost.html); [Dafny lemmas](https://dafny.org/latest/OnlineTutorial/Lemmas); [Verus modes](https://verus-lang.github.io/verus/guide/modes.html); [Gobra tutorial](https://github.com/viperproject/gobra/blob/master/docs/tutorial.md); [OpenJML ghost](https://www.openjml.org/tutorial/Ghost)
- Code Contracts had no ghost state: model fields, modifies clauses and model types are listed as features "we have not yet attempted to support". — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- What makes ghost code safe to delete is spelled out most explicitly by Nagini: no flow from ghost values into regular targets or return values, no impure calls ("since removing the call would remove its effect"), no `return`, `break`, `continue`, `raise`, `try` or `with` ("since that would change the control flow of the regular program"), and "Ghost code has to terminate". — [Nagini wiki](https://github.com/marcoeilers/nagini/wiki)
- Stainless states the property its erasure phase relies on in a source comment on assignments to ghost variables: "the ghost checker guarantees that neither its receiver nor its right-hand side affects non-ghost state, so the whole assignment is erased". — [GhostAccessRewriter.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/GhostAccessRewriter.scala)

Loop invariants
- Required by the deductive tools, written as a call in the loop body (Nagini `Invariant(...)`), a decoration on the loop (Stainless), an attribute (Creusot `#[invariant(...)]`), a clause (Dafny, Viper, Gobra, Why3) or a comment (JML `maintaining`, ACSL `loop invariant`). — [Nagini wiki](https://github.com/marcoeilers/nagini/wiki); [Stainless imperative](https://epfl-lara.github.io/stainless/imperative.html); [OpenJML loops](https://www.openjml.org/tutorial/Loops); [ACSL](https://frama-c.com/html/acsl.html)
- Avoided by three designs: abstract interpretation (Clousot "can automatically compute loop invariants"), refinement-type inference (Flux) and bounded model checking (Kani unwinds loops). — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf); [Lessons learned (arXiv 2510.01072)](https://arxiv.org/html/2510.01072v2)

Termination
- Explicit measures: Stainless `decreases(...)`, Dafny `decreases`, Gobra `decreases`, Nagini `Decreases(i)`, JML `decreases`, ACSL `loop variant`, Eiffel `variant`, Liquid Haskell `/ [m, n]`. — [Stainless intro](https://epfl-lara.github.io/stainless/intro.html); [Gobra tutorial](https://github.com/viperproject/gobra/blob/master/docs/tutorial.md); [LH specifications](https://ucsd-progsys.github.io/liquidhaskell/specifications/)
- Defaults differ: Viper and Gobra prove partial correctness by default; Stainless warns that a verified function "can still lead to an infinite evaluation" unless termination is checked; Gobra insists on termination proofs for pure and ghost functions; Liquid Haskell lets a function be marked `lazy` but warns that "static checks become unsound in functions that do not terminate". — [Viper tutorial](https://viper.ethz.ch/tutorial/); [Stainless intro](https://epfl-lara.github.io/stainless/intro.html); [Gobra tutorial](https://github.com/viperproject/gobra/blob/master/docs/tutorial.md); [LH specifications](https://ucsd-progsys.github.io/liquidhaskell/specifications/)

Specifications for code that cannot be modified
- Separate contract artefacts: Code Contracts' contract reference assemblies and `ContractClassFor` buddy classes; JML `.jml` files on a specspath; Liquid Haskell `_LHAssumptions` modules and `liquid-*` packages. — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf); [OpenJML specification files](https://www.openjml.org/tutorial/SpecificationFiles); [LH install](https://ucsd-progsys.github.io/liquidhaskell/install/)
- In-language trusted declarations: Verus `assume_specification` and `external_body`; Stainless `@extern` wrappers; Prusti `#[trusted]`; Kani verified stubs. — [Verus](https://verus-lang.github.io/verus/guide/calling-unverified-from-verified.html); [Stainless wrap](https://epfl-lara.github.io/stainless/wrap.html); [Kani contracts](https://model-checking.github.io/kani/reference/experimental/contracts.html)
- Point-of-use assumptions: `Contract.Assume(str != null)` after a third-party call. — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- The tool vendor usually has to supply the standard-library contracts: Spec# mined and hand-wrote .NET contracts, OpenJML ships JDK specs, Verus ships `vstd`, Liquid Haskell bundles boot-library specs. — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf); [OpenJML specification files](https://www.openjml.org/tutorial/SpecificationFiles); [Verus](https://verus-lang.github.io/verus/guide/calling-unverified-from-verified.html)

Function values and closures
- Code Contracts never specified them: "there is no mechanism to provide contracts on delegate types or delegate values", and for closures its static checker "performs no inference or propagation of contracts and will thus emit false warnings". — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Stainless supports first-class functions but restricts what they close over: "First class functions may accept mutable classes as declared type parameters, but they may not capture mutable objects." — [Stainless imperative](https://epfl-lara.github.io/stainless/imperative.html)

Purity
- Every design restricts what a specification may call: Code Contracts requires `[Pure]` methods; Spec# enforces "weak purity"; Prusti has `#[pure]`; Gobra has `pure` functions that must terminate; Verus restricts specifications to `spec` functions. — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts); [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf); [Verus modes](https://verus-lang.github.io/verus/guide/modes.html)

Erasure models
- Runtime checks by default, erasable: Scala `require`/`ensuring` (Stainless offers a ghost variant); SPARK contracts (assertion policy); JML via `--rac`. — [Scala Predef](https://www.scala-lang.org/api/current/scala/Predef$.html); [SPARK UG](https://docs.adacore.com/spark2014-docs/html/ug/en/source/subprogram_contracts.html); [OpenJML RAC](https://www.openjml.org/tutorial/RACCompilation)
- Removed by the standard compiler unless a symbol is defined, re-inserted by a rewriter: Code Contracts. — [Microsoft Learn](https://learn.microsoft.com/en-us/dotnet/framework/debug-trace-profile/code-contracts)
- Never executed: Nagini (functions with `pass` bodies), Verus (ghost erasure), Dafny lemmas, comment-based tools. — [contracts.py](https://github.com/marcoeilers/nagini/blob/master/src/nagini_contracts/contracts.py); [Verus](https://verus-lang.github.io/verus/guide/requires_ensures.html)
- Graded erasure: Code Contracts' rewriter offers five levels from "Full" to "None", an option that keeps only contracts on the publicly callable surface, and caller-side insertion of a library's preconditions from its contract reference assembly. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Two variants of one call: in Stainless, `scala.Predef.require` and `ensuring` remain run-time checks, while the `stainless.lang.StaticChecks` versions are removed by a compiler phase. — [ASTExtractors.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/ASTExtractors.scala); [GhostAccessRewriter.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/GhostAccessRewriter.scala)

### Inferences
- The lambda-parameter form for results (Stainless, Kani) is the only host-code encoding that needed no dummy function and no explicit type argument; it maps directly onto a Kotlin trailing lambda.
- Wrapping the body (`{ ... }.ensuring(...)`) puts the contract into the expression that produces the result, and Stainless' erasure phase has to undo that wrapper to keep tail calls intact. Contract calls that are separate statements at the top of the body do not have this problem, which is a point in favour of the placement planned for the Kotlin tool.
- Code Contracts' rule list for `OldValue`, and its special case that parameters in postconditions mean entry values, show that "old" semantics is where a contract DSL written as ordinary code stops behaving like ordinary code. The Kotlin DSL needs this defined precisely for `var` captures and mutable receivers.
- No surveyed host-code DSL found a way to make unbounded quantifiers or ghost-only functions executable; tools that keep contracts executable (SPARK, Code Contracts, JML RAC) accept that part of the specification language is static-only. A design in which nothing is ever executed, as proposed for the Kotlin tool, sidesteps this, but then loses the immediate reward (useful run-time assertions) that the Spec# authors considered essential for adoption.
- Erasing contract code is only sound if the erased code cannot influence the rest of the program. Nagini's rule list names four conditions: no data flow from specification-only values into regular code, no side effects, no control-flow effects, and termination. Stainless enforces the first through its ghost-context check and relies on the second in its erasure phase; rules about control flow and termination of ghost code were not found in the Stainless pages and files read. For Kotlin lambdas passed to `requires { }` and `ensures { }` this means the plugin must check that the lambda bodies are pure (no assignments to captured variables, no calls to impure functions, no non-local `return`, no `throw` that regular code could observe) before it removes them.
- Shipping contracts for the standard library is part of the product in every tool that reached users, and it is a recurring cost centre.

### Gaps
- No source was found that compares refactoring or IDE behaviour of host-code contracts against comment-based contracts empirically; the advantage is asserted by tool authors, not measured.
- Termination checking in Code Contracts and the default termination behaviour of Prusti and Creusot were not confirmed from primary sources.

## Which intermediate verification languages are reused, and what does reuse buy a new frontend?

### Takeaway
Three reusable intermediate languages dominate (Boogie, Viper, Why3 with WhyML/Coma), and tool authors consistently describe the intermediate language as the decision that made their frontend tractable. The newest high-performance tool, Verus, deliberately does not reuse one, in order to control the size and shape of the SMT queries.

### Cited Findings
- Boogie clients: Spec#, VCC, HAVOC, Dafny, Chalice, Move, AutoProof, and Viper's Carbon backend. — [Boogie README](https://github.com/boogie-org/boogie); [AutoProof paper](https://arxiv.org/pdf/1501.03063); [ETH Viper page](https://www.pm.inf.ethz.ch/research/viper.html)
- Viper clients: Prusti, Gobra, Nagini, VerCors, prototypes for Chalice and Vyper. — [ETH Viper page](https://www.pm.inf.ethz.ch/research/viper.html)
- Why3 clients: Frama-C WP, SPARK 2014, Creusot (through Coma), EasyCrypt, Cameleer. — [why3.org](https://www.why3.org/); [Creusot README](https://github.com/creusot-rs/creusot)
- Stainless uses its own layer, Inox, shared by no other listed tool. — [Inox README](https://github.com/epfl-lara/inox)
- What Boogie bought Spec#: "This extra layer of indirection allowed us to investigate many alternative design decisions in a lightweight fashion by just hand-modifying the translated Spec# program", plus reuse "as the backend for other programming languages ... and as the front-end for different theorem provers". By 2011, "given the present availability of SMT solvers and verification engines like Boogie or Why, the task of building a verifier is now smaller than it was." — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- What Boogie bought AutoProof: it "decouples VC generation from processing the source language ... and takes advantage of Boogie's efficient VC generation capabilities." — [AutoProof paper](https://arxiv.org/pdf/1501.03063)
- What Boogie returns to the frontend: the failed assertion, "the trace through the method to be verified that leads to the failure, and a counterexample with possible values for local variables and heap locations." — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- What Viper adds: native permission reasoning. The Viper paper's abstract argues that existing infrastructures "do not provide direct support for permissions", so that "tool support for these logics is typically developed independently for each technique"; Viper's answer is an intermediate language that "supports an expressive permission model natively", with two backends behind it. — [Viper tutorial](https://viper.ethz.ch/tutorial/); [Viper VMCAI 2016 abstract](https://conf.researchr.org/details/VMCAI-2016/VMCAI-2016-papers/17/Viper-A-Verification-Infrastructure-for-Permission-based-Reasoning)
- What Why3 adds: prover plurality. GNATprove runs cvc5, Z3 and Alt-Ergo side by side through it; Creusot "races" several solvers in parallel. — [How to run GNATprove](https://docs.adacore.com/spark2014-docs/html/ug/en/source/how_to_run_gnatprove.html); [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619)
- The cost side: Verus attributes its speed to sending queries "simpler and smaller by orders of magnitude" than tools built on general encodings; on a doubly linked list the other frameworks take 24 to 61 times longer, and when a proof is broken Creusot's approach "degenerates from one second to twenty". — [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619)
- Solver lock-in is real even behind an intermediate language: cvc5 "cannot even parse the SMT queries" that Dafny and F* produce, and after conversion "could only solve ∼14% of the queries" of one Dafny project. — [Mariposa, FMCAD 2023](https://repositum.tuwien.at/bitstream/20.500.12708/188825/1/Zhou-2023-Mariposa%20Measuring%20SMT%20Instability%20in%20Automated%20Program%20Verific...-vor.pdf)

### Inferences
- Reuse buys four things: VC generation, solver management (timeouts, resource limits, multi-prover or multi-backend), counterexample and trace extraction, and a human-readable debugging artefact between source and SMT. It does not buy good error messages (each frontend must map failures back to source) or a memory model that fits the source language.
- The choice of intermediate language mostly encodes the choice of memory model: Boogie leaves heap modelling to the frontend (Spec# modelled the heap as a two-dimensional array), Viper supplies permissions for aliased mutable state, Why3/Coma and Inox suit value-oriented or ownership-typed programs. Kotlin has unrestricted aliasing of mutable objects and no ownership types, so either the frontend restricts the verified subset (Stainless' route) or it needs a permission-style heap model (Viper's route).
- The Verus result suggests that a frontend which starts on a reusable intermediate language should keep its own translation modular enough to tune or replace the encoding once query size becomes the bottleneck.

### Gaps
- No head-to-head study of the same frontend on two intermediate languages was found, apart from Viper's own two backends.
- The JVM-interoperability of each backend (how a Kotlin compiler plugin would invoke it) was not researched here; it is covered by another researcher.

## How do the tools handle the subset problem (unsupported language features)?

### Takeaway
Three strategies recur: reject code outside a defined subset at extraction time and offer an opt-out annotation (Stainless, Verus, SPARK, Prusti); analyse everything but accept unsoundness or incompleteness with user-supplied assumptions (Code Contracts, bounded model checking in Kani); or avoid the problem by making users write in a dedicated language (Dafny). All of them end up with a trusted-annotation escape hatch whose misuse silently voids the guarantee.

### Cited Findings
- Reject plus opt-out, Stainless: the compiler runs first, then extra checks confirm the program belongs to the subset; `@extern` excludes a body from extraction and its contract is assumed. In the compiler plugin this is a `FragmentChecker` pass over each typed tree, and a unit with errors is not extracted. — [StainlessExtraction.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessExtraction.scala); [Verifiable Scala](https://epfl-lara.github.io/stainless/verifiablescala.html); [Stainless wrap](https://epfl-lara.github.io/stainless/wrap.html)
- Reject plus opt-out, Verus: it "can verify a subset of unsafe Rust features ..., and it rejects usage of features outside that subset"; the guide adds that Verus does not aim to support all Rust features or libraries. Its guide lists the ways an assumption can enter a project (`assume`, `external_body` functions and axioms, `assume_specification`) and offers a `--no-cheating` flag that rejects them everywhere except in code marked as trusted, so that assumptions are "confined to explicitly trusted, auditable code": "Code is untrusted by default. Use `#[verus::trusted]` to permit assumptions in a file, module, or item." — [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619); [Verus guide](https://verus-lang.github.io/verus/guide/); [Calling unverified code](https://verus-lang.github.io/verus/guide/calling-unverified-from-verified.html); [Assumptions and trusted components](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/tcb.md)
- Reject plus opt-out, SPARK: the lowest level ("Stone") only means "the code respects the legality rules that define the SPARK subset"; code outside it is fenced with `SPARK_Mode => Off`, with the specification kept `On` and the body `Off` as a common intermediate state. — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- The boundary then becomes an explicit assumption list: the last step of SPARK's adoption recipe is to justify the assumptions made at the boundary between SPARK and full Ada code, and compiler switches exist to check them dynamically during testing. For calls into non-SPARK code, "SPARK proves that the preconditions hold when a foreign call is made;" while "it's the postconditions that have to be tested, because the foreign code provides no guarantees". — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html); [AdaCore blog on NVIDIA firmware](https://www.adacore.com/blog/proving-safety-at-scale-spark-risc-v-and-nvidias-security-strategy)
- Analyse everything, with assumptions: Clousot reports a false warning when "it does not know some external fact" or because "it is incomplete (as all the static analyses)"; the user answers with `Contract.Assume` or `SuppressMessage`. Code Contracts "intentionally do not (yet) offer a sound treatment for invariants". — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf); [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- Bounded analysis: Kani relies on the small-scope hypothesis and unwinding assertions, and proofs for all input sizes are hard to obtain with it. — [Lessons learned (arXiv 2510.01072)](https://arxiv.org/html/2510.01072v2)
- Dedicated language: AWS found it "more effective to write a new engine in Dafny" than to verify the Java one. — [ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)
- The designers' view of the trade-off: a subset "more easily lets a language designer pick features that mesh well with verification and trivially solves the problem of what to do when the base language evolves. But a subset is also problematical, because it makes it more difficult to apply the verifier to legacy code." — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- Users feel the subset: 9 of 29 interviewed practitioners reported missing language features that forced them to change code, and 8 reported difficulties with unverified components. — [Brugger, Denis, Müller 2025](https://arxiv.org/html/2510.20514v2)
- Trusted specifications are the weak point: Verus warns that "wrong specifications can subvert Verus's guarantees!"; Prusti's guide demonstrates `#[trusted] #[ensures(false)]`; the Rust standard-library effort found and fixed specification bugs in two instances. — [Verus](https://verus-lang.github.io/verus/guide/calling-unverified-from-verified.html); [Prusti push.md](https://github.com/viperproject/prusti-dev/blob/master/docs/user-guide/src/tour/push.md); [Lessons learned (arXiv 2510.01072)](https://arxiv.org/html/2510.01072v2)
- Aliasing is the usual subset boundary for languages without ownership types: Stainless forbids two references to one mutable structure in a scope; Spec# imposed an ownership methodology that was "too restrictive" for complicated patterns and "caused us to lose the interest of one otherwise avid user at Microsoft". — [Stainless imperative](https://epfl-lara.github.io/stainless/imperative.html); [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- Language features can be accepted by the run-time checker and still be outside the static checker's reach: in Code Contracts, "post conditions of async methods are not checked by the static checker", and iterator postconditions cannot be proved. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Some failures stay outside any proof: Stainless documents that "a verified program may crash at run-time due to" stack overflow or heap overflow, because verification assumes unbounded data and sufficient stack. — [Stainless limitations](https://epfl-lara.github.io/stainless/limitations.html)

### Inferences
- For a per-function opt-in tool, rejecting with a precise diagnostic and never silently assuming is the behaviour the sound tools converged on; the opt-out should be an explicit, greppable annotation, ideally with a strict mode that lists or forbids its uses (Verus' no-cheating mode is the model).
- Kotlin's lack of ownership typing puts it on the Scala/C#/Java side of the aliasing problem, where every surveyed tool either restricted mutation (Stainless), imposed an ownership or permission discipline (Spec#, Viper frontends) or gave up soundness for heap properties (Code Contracts). This is likely the central design decision for the Kotlin subset.
- A function that calls an unverified or unspecified callee needs a defined default. The sound tools treat a callee's missing contract as establishing nothing (SPARK's default postcondition `True`) and, for mutation, as possibly changing its arguments (Stainless' default for extern code).

### Gaps
- No quantitative data was found on how much real-world code falls inside each tool's subset. The one pointer is Prusti's evaluation, which its abstract describes only as covering several thousand functions from widely-used crates; the paper's exact counts were not read.

## How do the tools deal with verification time, caching, incrementality, timeouts and proof instability?

### Takeaway
Instability of SMT-based proofs is measured, not anecdotal: 2.6% of 17,043 queries were unstable on a recent Z3, and at AWS most changes broke at least one proof. The working countermeasures are small per-function queries, deterministic resource limits instead of wall-clock timeouts, hiding definitions by default, conservative quantifier triggers, per-VC caching, and stability checks in CI.

### Cited Findings

Measured instability
- Mariposa applied assertion shuffling, symbol renaming and random reseeding to "17,043 SMT queries from six existing program verification projects" (Dafny and F* projects): "the most recent SMT solver version is unstable on 2.6% of the queries. For individual projects, the unstable ratio can grow to 5.0%." — [Mariposa, FMCAD 2023](https://repositum.tuwien.at/bitstream/20.500.12708/188825/1/Zhou-2023-Mariposa%20Measuring%20SMT%20Instability%20in%20Automated%20Program%20Verific...-vor.pdf)
- "Stability may deteriorate with solver upgrades: three out of six projects ... show notably worse stability on newer solver versions." Of 285 queries that regressed between Z3 4.8.5 and 4.8.8, 67% traced to two small commits that changed the ordering of disjunctions. — [Mariposa](https://repositum.tuwien.at/bitstream/20.500.12708/188825/1/Zhou-2023-Mariposa%20Measuring%20SMT%20Instability%20in%20Automated%20Program%20Verific...-vor.pdf)
- "currently employed detection methods based on random seeds only capture a fraction of the problem"; "Increasing the time limit for queries can improve stability, but it offers diminishing returns"; "limiting the use of quantifiers, nonlinear arithmetic, or undecidable theories may help". One system exists in two versions: the Dafny one was 5.01% unstable (4.27% without a component the other version lacks), the one restricted to a decidable logic 0.52%. — [Mariposa](https://repositum.tuwien.at/bitstream/20.500.12708/188825/1/Zhou-2023-Mariposa%20Measuring%20SMT%20Instability%20in%20Automated%20Program%20Verific...-vor.pdf)
- In practice: "most code or environment changes broke at least one proof, causing delays in deployment by up to 14 days." Experienced Dafny users describe brittleness as inducing "existential dread", and report that updating Dafny, changing the Z3 version "or even verifying on a different machine could break a brittle proof." — [AWS ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf); [Mugnier et al., OOPSLA 2025](https://cseweb.ucsd.edu/~mcoblenz/assets/pdf/OOPSLA_2025_Dafny.pdf)
- Modularity does not automatically bound cost: Dafny users saw proof contexts grow "as they moved higher in the proof tree", with "gigabytes of queries sent to the solver". — [Mugnier et al., OOPSLA 2025](https://cseweb.ucsd.edu/~mcoblenz/assets/pdf/OOPSLA_2025_Dafny.pdf)

Dafny's measures
- Dafny names the phenomenon: "Sometimes, verifying a particular assertion succeeds initially but fails after a small change. We refer to this phenomenon as _verification variability_." It measures it with `dafny measure-complexity`, which verifies each definition "multiple times, each time with a different random seed", and with Z3's resource count, because "When running the same build of Z3 on the same platform multiple times, the resource count is deterministic, unlike time." — [Dafny verification optimization](https://dafny.org/latest/VerificationOptimization/VerificationOptimization)
- The measurement can gate a build: "We generally recommend keeping the coefficient of variation (a.k.a. normalized standard deviation) of the resource count under 20%", and with `--max-resource-deviation 20` the command reports an error "for each assertion batch whose relative standard deviation is above 20%". — [Dafny verification optimization](https://dafny.org/latest/VerificationOptimization/VerificationOptimization)
- Recommended practice: verify assertions in isolation (`--isolate-assertions`), make functions `opaque` and `reveal` them where needed, use `assert P by { ... }`, prefer explicit lemmas over quantified postconditions, and treat manual triggers as "a last resort". — [Dafny verification optimization](https://dafny.org/latest/VerificationOptimization/VerificationOptimization)
- AWS applied exactly this: a pinned cloud verification environment, CI checks on the brittleness metric with a report reviewed in pull requests, and refactoring of brittle proofs, which cut flagged VCs "from 41 to 4" and resource counts "by two orders of magnitude" at the price of more proof text (one module went from 800 lines with 300 of proof to 1,200 lines with 1,100 of proof). Parallel cloud verification brought wall-clock time "from 30 to below 10 minutes". — [AWS ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)
- Practitioners' rule: "If you ever get a timeout, stop what you're doing. Don't just try to paper it over"; one participant wished `opaque` "was the default". — [Mugnier et al., OOPSLA 2025](https://cseweb.ucsd.edu/~mcoblenz/assets/pdf/OOPSLA_2025_Dafny.pdf)

Verus's trigger discipline and query hygiene
- "Prior tools, like Dafny, default to selecting broad triggers that match many expressions ... for large systems projects, too many instantiations slow the SMT solver to the point where it times out". "Therefore, Verus uses a more cautious policy that selects as few triggers as possible. ... The result is more initial effort for users writing small projects, but better scalability to large systems projects." — [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619)
- When unsure, Verus tells the user ("note: automatically chose triggers for this expression") and accepts `#[trigger]` or `#![auto]`; invalid triggers are rejected ("trigger must be a function call, a field access, or a bitwise operator"). — [Verus forall and triggers](https://verus-lang.github.io/verus/guide/forall.html)
- Non-linear arithmetic and bit-vector reasoning are isolated into separate queries invoked by annotation (`by (nonlinear_arith)`), "without implicit context": "The extra developer burden provides greater predictability." — [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619)
- Solver granularity: "By default, Verus spawns one SMT solver instance for each Rust module." Inside a module, "the SMT solver is exposed to facts that may not be related to that function, and this may cause the SMT solver to be unstable"; the attribute `#[verifier::spinoff_prover]` verifies one function in a fresh solver instance, which "minimizes the unrelated facts exposed to the SMT solver, hence making it a bit more stable" and also parallelises at function granularity. — [Spinning off separate SMT solver instances](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/spinoff_prover.md)
- Context control: "`opaque` is a mechanism for controlling automation and verification performance, rather than modularity", and "Saying `assert(F) by {P}` restricts the context that `P` affects, so that it's used to establish `F` and nothing else." — [Modules, hiding, opaque, reveal](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/opaque.md); [assert by](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/assert_by.md)
- Measurement: `--time`, `--time-expanded` and `--output-json` report time and SMT resource use (rlimit), which the guide calls "a *very rough* estimate of how hard the SMT solver worked", and a built-in quantifier profiler shows which quantifiers "trigger too often". The advice is to fix slow proofs at once: "Slow verification performance typically has an underlying cause. Diagnosing and fixing the cause is much easier to do as the problems arise". — [Measuring verification performance](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/performance.md); [Quantifier profiling](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/profiling.md); [Managing proof performance](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/smt_perf_overview.md)
- Guidance: "Keeping verification times short also makes it easier to check for regressions." — [Verus performance overview](https://verus-lang.github.io/verus/guide/smt_perf_overview.html)

Avoiding the solver's heuristics altogether
- Clousot's authors chose abstract interpretation partly for this reason: the analysis "does not depend on internals of theorem provers such as random seeding, quantifier instantiation, or matching loops", at the price of forgetting "existentially quantified or arbitrarily universally quantified properties". — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- VeriFast claims "predictable and low" verification time because its symbolic execution needs no significant search. — [VeriFast README](https://github.com/verifast/verifast)

Timeouts and limits
- Defaults vary by two orders of magnitude: Clousot 10 s per method; GNATprove 1 s per check at level 0 up to 60 s at level 4; OpenJML 300 s per solver query. — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf); [GNATprove](https://docs.adacore.com/spark2014-docs/html/ug/en/source/how_to_run_gnatprove.html); [OpenJML limits](https://www.openjml.org/tutorial/TimeAndErrorLimits)
- Deterministic alternatives to wall-clock limits exist in Stainless (`--z3-rlimit`), GNATprove (`--steps`) and Dafny (resource counts). — [Stainless options](https://epfl-lara.github.io/stainless/options.html); [GNATprove](https://docs.adacore.com/spark2014-docs/html/ug/en/source/how_to_run_gnatprove.html); [Dafny](https://dafny.org/latest/VerificationOptimization/VerificationOptimization)
- What an inconclusive result does to the build differs between tools. In Stainless' compiler plugin "An invalid verification condition is a compilation error", whereas a condition it can neither prove nor refute, "for instance because of a timeout, is only a warning, which doesn't fail the compilation". Code Contracts' checker by default ran in the background so that it would not block the build. — [Stainless installation](https://epfl-lara.github.io/stainless/installation.html); [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)

Caching and incrementality
- Stainless: persistent per-VC cache on by default, `--watch` mode, but no incremental compilation in the sbt plugin, which skips sbt's incremental-compiler phases altogether. — [sbt plugin source](https://github.com/epfl-lara/stainless/blob/main/sbt-plugin/src/main/scala/ch/epfl/lara/sbt/stainless/StainlessPlugin.scala); [Stainless options](https://epfl-lara.github.io/stainless/options.html); [Installation](https://epfl-lara.github.io/stainless/installation.html)
- GNATprove: per-unit reuse, shared proof cache, replay. — [GNATprove](https://docs.adacore.com/spark2014-docs/html/ug/en/source/how_to_run_gnatprove.html)
- Clousot: a cache "to re-analyze a small subset of the code that changed between two builds". — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- The Code Contracts manual states the cache rule (a method is skipped when "no contracts, no code, and no relevant metdata has changed") and lets a team share the cache through a SQL server. The authors' motivation: analysis of realistic code "can vary from a few minutes to several hours", and without sharing "the analysis effort is not shared among a team of software engineers working on the same code base". — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex); [Barnett et al., A Case for Static Analyzers in the Cloud (paper source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/Papers/CloudotVision/paper.tex)
- Modular (per-function) verification is the common basis for all of this; the Spec# authors compare it to separate compilation: "each module is verified separately and does not need to be re-verified when the modules are combined". — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)

Scale reference points
- Verus: whole projects verify in 12 to 262 s on one core (6 to 55 s on eight); the IronKV port takes 41 s against 445 s in Dafny. — [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619)
- SPARK: by the User's Guide's own estimate, flow analysis can take up to an hour on large programs and proof of absence of run-time errors can take hours. — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Interactive expectations: one practitioner said that if feedback takes more than ten seconds, "I get annoyed"; 16 of 29 raised performance as a concern. — [Brugger, Denis, Müller 2025](https://arxiv.org/html/2510.20514v2)

### Inferences
- A verifier that runs inside every compilation has a much tighter latency budget than any tool above assumes by default. The data suggests the design that fits: per-function VCs, a persistent content-addressed VC cache, a deterministic resource limit rather than a timeout (so results are the same on a laptop and in CI), and a short default budget with an explicit "unknown" outcome.
- Restricting the default specification language to a fragment the solver decides predictably (linear arithmetic, no user quantifiers unless requested, opaque function bodies) is supported by both Mariposa's decidable-fragment comparison and Verus' isolation of non-linear arithmetic. Automation breadth and stability trade against each other.
- The solver version is part of the proof. Pinning and bundling the solver (as Stainless and GNATprove do) is a correctness-of-experience requirement, not packaging convenience.
- A failed proof and a timed-out proof need different user-facing treatment; practitioners treat a timeout as a defect in the proof structure to be fixed immediately.

### Gaps
- No stability data comparable to Mariposa exists for Viper-, Why3- or Inox-based tools in the sources found.
- No published numbers were found for the latency of Stainless or Liquid Haskell when run as a compiler plugin on a large code base.

## How good are error messages and counterexamples, and what do user studies and experience reports say about usability and adoption?

### Takeaway
Reports and three 2025 studies agree that the hard part is not writing contracts but diagnosing a failed proof: the verifier's state is opaque, messages say what could not be proved but not why, and brittleness makes success non-monotonic. Adoption is growing where the host language already gives strong guarantees and an industrial sponsor pays for tooling (Rust, Ada), and stays low elsewhere.

### Cited Findings

Message styles in the tools
- Location pairs: OpenJML reports the failing return statement and the "Associated declaration" of the violated clause; Verus points at the failed precondition and the call site; Flux reports "refinement type error ... a postcondition cannot be proved" as a compiler diagnostic. — [OpenJML](https://www.openjml.org/tutorial/Postconditions); [Verus](https://verus-lang.github.io/verus/guide/requires_ensures.html); [Flux](https://flux-rs.github.io/flux/tutorial/01-refinements.html)
- Concrete counterexamples: Stainless prints input values and can double-check them with an evaluator (`--check-models`) or turn them into tests (`--testgen`); Kani reports a counterexample whenever it refutes a property, with replay of it as a concrete test ("concrete playback") marked experimental; GNATprove enables counterexamples from level 2. — [Stainless tutorial](https://epfl-lara.github.io/stainless/tutorial.html); [Stainless options](https://epfl-lara.github.io/stainless/options.html); [Kani tutorial](https://model-checking.github.io/kani/tutorial-first-steps.html); [GNATprove](https://docs.adacore.com/spark2014-docs/html/ug/en/source/how_to_run_gnatprove.html)
- Source text of the violated condition: Code Contracts' rewriter stores the expression string so that failures show "the original condition that fails". — [Embedded Contract Languages](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/03/cc.pdf)
- Ranking: Clousot scores warnings so that a failed condition over locals ranks above one over parameters, which more likely signals a missing precondition. — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- Compiler-native reporting: Stainless' plugin converts its positions into compiler source positions and reports through the compiler's reporter, so that errors appear "just like any other error that would be reported during compilation". — [StainlessPlugin.scala](https://github.com/epfl-lara/stainless/blob/main/frontends/dotty/src/main/scala/stainless/frontends/dotc/StainlessPlugin.scala); [Stainless installation](https://epfl-lara.github.io/stainless/installation.html)
- Noise control as a feature set: in Code Contracts, editor underlining was "off by default as the squigglies can be overwhelming if lots of warnings are emitted", a warning-level filter was "set to Low" by default, and a baseline file hid known warnings. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- New surface syntax has an IDE price: "For VS Code, we require `verus-analyzer`, our Verus-specific fork of `rust-analyzer`." — [Verus IDE support](https://github.com/verus-lang/verus/blob/main/source/docs/guide/src/ide_support.md)
- Time to failure matters as much as time to success: Verus, Dafny and Prusti "pinpoint failures as quickly as they report success", while other tools slow down by a factor of four to twenty on a broken proof. — [Verus SOSP 2024 paper](https://par.nsf.gov/servlets/purl/10630619)

User studies
- Interviews with 14 experienced Dafny users (OOPSLA 2025): auto-active verifiers "remain sparsely used in real-world software development"; their automation "places them in an uncanny valley in terms of usability", because when it fails "the user is left to decipher what knowledge the verifier has (and lacks)". — [Mugnier et al., OOPSLA 2025](https://cseweb.ucsd.edu/~mcoblenz/assets/pdf/OOPSLA_2025_Dafny.pdf)
- Same study: an error such as "a postcondition could not be proved on this return path" gives the location but not the missing fact; the core difficulty is "building a mental model of the internal verifier state"; unclear messages "can also lead to mistrust in the tool". Review effort grows because specifications, implementations and generated code all need review, while engineers value that the verifier automates "change impact analysis" and enables aggressive optimisation. — [Mugnier et al., OOPSLA 2025](https://cseweb.ucsd.edu/~mcoblenz/assets/pdf/OOPSLA_2025_Dafny.pdf)
- Interviews with 30 practitioners from 17 institutions (2025): 19 of 29 said verification needs substantial expertise; 12 raised proof maintenance and 8 proof instability ("random proofs breaking CI"); 10 wanted counterexamples; 9 called automated verifiers black boxes; 13 cited immature tooling and 8 wanted better IDEs; one said annotations "are polluting" the code. Finding bugs was the main success signal (12), and 13 combine verification with testing or static analysis. — [Brugger, Denis, Müller 2025](https://arxiv.org/html/2510.20514v2)
- Stack Overflow analysis plus survey of 31 developers (2025): designing proof strategies was the most common problem (64.5% agreed); "Tool Performance Issues" and "Poor Error Messages and Feedback" were the most frequent open-ended complaints; 83.9% considered user-readable counterexamples important; environment setup was not a major obstacle (67.7% had no dependency conflicts). — [What Challenges Do Developers Face ... (arXiv 2506.23696)](https://arxiv.org/html/2506.23696v2)
- AutoProof was studied with "serious non-experts" (graduate students) and on student code written "without full functional verification in mind", on the premise that verifiers built by specialists have usability that "may be severely limited" for ordinary programmers. — [Furia, Poskitt, Tschannen 2015](https://arxiv.org/abs/1508.03895)

Experience reports on adoption
- Spec#: "real developers do appreciate contracts", but demos of static checking produced "a romantic enthusiasm that does not correspond to verification reality", followed by disappointment once developers tried to verify their own programs. — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- Code Contracts: the tool's own manual tells users to read the static-checking section "before embarking on this adventure" and to gain experience with run-time checking first. — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Code Contracts: developers used contracts mostly as argument validation; the authors of the usage study name "annotation burden, tooling, and training" as the primary factors and recommend tooling that reduces annotation burden. — [Schiller et al., ICSE 2014](https://homes.cs.washington.edu/~mernst/pubs/contract-specifications-icse2014.pdf)
- AWS: trust from non-experts came from readable generated code and from testing the specification, not from the proof alone. — [AWS ICSE 2025 paper](https://cdn.amazon.science/bb/40/22ac44f84f6d8eb625ac9666a00f/formally-verified-cloud-scale-authorization.pdf)
- Rust standard library: more than 450 pull requests from at least 21 external contributors, but manual contract writing plateaued after a year and scale came from generated harnesses. — [Rust Foundation, 2026-09-01](https://rustfoundation.org/?p=120341)
- SPARK's own guidance budgets for expertise: contracts and proofs at the Gold level need tool experience, so a few developers should be designated for that work, and maintaining Platinum-level proofs needs a dedicated verification engineer. — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Expectations for AI assistance: 8 of 29 interviewees expected AI to help generate specifications and proofs; the Verus project page lists more than a dozen 2025-2026 papers on LLM-generated Verus proofs. — [Brugger, Denis, Müller 2025](https://arxiv.org/html/2510.20514v2); [Verus publications](https://verus-lang.github.io/verus/publications-and-projects/)

### Inferences
- Counterexamples are the most requested and least consistently delivered feature. For properties over integers, collections sizes and nullability (the likely first targets in Kotlin) solver models are usually concrete enough to print as input values, which is where Stainless and Kani already do well.
- An error message for a failed postcondition should carry three things the studies say are missing: the violated clause with its source text, the path (which branch or return), and the facts the verifier had about the relevant variables at that point.
- A compiler-plugin delivery gets IDE integration "for free" only for red squiggles; none of the plugin-based tools surveyed documents a proof-state inspection facility, and that is the capability practitioners ask for.
- Adoption correlates with what the tool gives a user who writes no specifications at all: Kani and Prusti check panics and overflow by default, SPARK's lower levels need almost no contracts, and Code Contracts' users mostly wanted non-null checking.

### Gaps
- No controlled experiment comparing contract syntaxes (host-code calls versus comments versus clauses) on usability was found.
- No user study of Stainless, Verus, Prusti or SPARK users specifically was found; the 2025 studies are dominated by Dafny users and tool developers.
- Download or user counts for the tools were not found; "adoption" above rests on case studies, contributor counts and publication lists.

## Which incremental-adoption models exist?

### Takeaway
The most developed model is SPARK's five assurance levels, which make a valid subset, correct data flow and absence of run-time errors separately achievable goals before any functional contract is written. Other models are default proof of crash-freedom without annotations (Prusti, Kani, Stainless), test-shaped proof harnesses (Kani), dual-use contracts that run as checks until they are proved (Spec#, Code Contracts, SPARK, JML), per-module opt-in (Liquid Haskell, SPARK_Mode), and gradual verification with runtime fallback.

### Cited Findings

SPARK levels
- Stone: "the code respects the legality rules that define the SPARK subset"; recommended "only as an intermediate target during adoption." — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Bronze: initialization and correct data flow, by flow analysis without proof; recommended "for as large a part of the code as possible." — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Silver: absence of run-time errors, i.e. no unexpected exceptions; benefits include compiling without run-time checks (`-gnatp`); costs include loop invariants and analysis times of up to hours; recommended "as the default target for critical software (subject to costs and limitations)." — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Gold: proof of key integrity properties; recommended "only for a subset of the code subject to specific key integrity (safety/security) properties." — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Platinum: full functional correctness; "only for those parts of the code with the highest integrity (safety/security) constraints." — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- The levels come from the guidance AdaCore co-authored with Thales. — [AdaCore blog](https://www.adacore.com/blog/new-guidance-for-adoption-of-spark); [Implementation Guidance booklet](https://www.adacore.com/uploads/books/pdf/Spark-Guidance-1.2-web.pdf)
- Brown-field recipe: turn the mode on, run in `check` or `flow` mode to list violations, rewrite or fence each violation, then run the analyses needed for the chosen objective. — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)
- Proof and test are combined at contract boundaries: assumptions of proved code are checked dynamically in unit and integration tests; Capgemini Engineering used contracts exercised in integration testing to drop unit testing on UK military projects. — [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html)

Crash-freedom first, no annotations required
- Prusti verifies absence of integer overflows and panics by default; Kani checks panics, arithmetic overflows and many kinds of undefined behaviour without annotations; Creusot "verifies your code is safe from panics, overflows, and assertion failures"; Stainless states that a verified function "is guaranteed to never crash". — [Prusti README](https://github.com/viperproject/prusti-dev); [Kani docs](https://model-checking.github.io/kani/); [Creusot README](https://github.com/creusot-rs/creusot); [Stainless intro](https://epfl-lara.github.io/stainless/intro.html)
- Clousot ordered it the other way round to limit noise: explicit contracts first, with non-null and bounds checking as opt-in, "to avoid overwhelming the user with too many warning messages." — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)

Run-time checks first, static checking last (Code Contracts' documented path)
- The manual orders adoption as follows: mark existing argument validation so that the tools recognise it; enable run-time checking in test and debug builds; add invariants, `Requires` and `Ensures`, which "are enforced in your testing builds with runtime checking enabled, but disappear from your shipping code"; and only then the static checker: "Once you feel comfortable writing contracts and understand what they do, you may want to start using the static contract checker." — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- For the static checker it recommends focus-then-grow: turn verification off for the assembly, switch it on for chosen types or methods, and "Once you are happy with the contract checking in the small set of methods you focused on, you can grow the set incrementally", with the caveat that "you may need to write contracts on methods *called* from your set of checked methods, even if the called methods themselves are not in your focus set." A baseline file serves brown-field code: "To make it easier to use contracts on existing code bases, and to focus warnings introduced by new code or code changes". — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)
- Boundary-based run-time checking existed in two forms: an option that keeps contracts only on methods callable from outside the assembly, and insertion of a library's preconditions at the caller's call sites from a contract reference assembly. The manual documents the holes of the first (delegates created from internal methods, validation delegated to internal helpers). — [Code Contracts user manual (LaTeX source)](https://github.com/microsoft/CodeContracts/blob/master/Documentation/User%20Documentation/UserDoc.tex)

Proofs shaped like tests
- A Kani harness looks like a unit test with symbolic inputs, and contracts are optional; a generator produced 16,748 such harnesses for the Rust standard library. The report cautions that harnesses for unsafe functions which pass only on unconstrained inputs, with no stated precondition, are a triage signal and not a complete safety proof. — [Kani tutorial](https://model-checking.github.io/kani/tutorial-first-steps.html); [Rust Foundation, 2026-09-01](https://rustfoundation.org/?p=120341)

Dual-use contracts (run now, prove later)
- Spec#: "To give users immediate benefit for any specification they write, however partial, we decided to provide dynamic checking of specifications." `assume e` is "blindly assumed by the static verifier, but is checked at run time." — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)
- Code Contracts: `Contract.Assume` documents a reviewed warning, behaves as a runtime assertion, and is reported once it becomes provable. — [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)
- OpenJML: its home page describes the "runtime assertion checking features" as often easier to write specifications for than static verification. — [openjml.org](https://www.openjml.org/)
- Limit on erasing proved checks: sound only if "the whole program is forced to undergo verfication [sic]". — [Spec# paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2011/06/krml196.pdf)

Scoped opt-in
- Liquid Haskell is enabled module by module with a pragma; SPARK with `SPARK_Mode` per unit or subprogram; Stainless per sbt module or per function (`--functions`); Clousot per type or method (`ContractVerification`). — [LH install](https://ucsd-progsys.github.io/liquidhaskell/install/); [Applying SPARK in practice](https://docs.adacore.com/spark2014-docs/html/ug/en/usage_scenarios.html); [Stainless options](https://epfl-lara.github.io/stainless/options.html); [Clousot paper](https://www.microsoft.com/en-us/research/wp-content/uploads/2010/10/Main.pdf)

Gradual verification
- Gradual verification "handles complete, partial, or missing specifications by soundly combining static and dynamic checking"; Gradual C0 is presented as "the first practicable gradual verifier for recursive heap data structures" and "decreases run-time overhead between 11-34% compared to the fully-dynamic approach". — [Gradual C0 (arXiv 2210.02428)](https://arxiv.org/abs/2210.02428)

Guarding against hollow success
- Stainless checks that preconditions are satisfiable, since otherwise a function "verifies vacuously"; OpenJML's tutorial has a "Feasibility" topic; the Rust effort distinguishes fully contracted functions (989) from merely harnessed ones. — [Stainless verification conditions](https://epfl-lara.github.io/stainless/verification.html); [OpenJML tutorial index](https://www.openjml.org/tutorial/); [Rust Foundation, 2026-09-01](https://rustfoundation.org/?p=120341)

Advice on where to start
- Stainless: "It is best to deploy formal verification when starting to develop software", on well-modularised code. Practitioners likewise recommend early integration and designing code for verifiability, with criticality as the main justification for the cost (22 of 29). — [Stainless FAQ](https://epfl-lara.github.io/stainless/faq.html); [Brugger, Denis, Müller 2025](https://arxiv.org/html/2510.20514v2)

### Inferences
- The SPARK ladder translates naturally to a Kotlin plugin: (1) the function is inside the supported subset; (2) calls respect callees' `requires`, and built-in failure points (`!!`, index access, division, `require`/`check`, casts) are proved unreachable; (3) selected `ensures` properties; (4) full functional specifications. Making level 2 useful without any user-written postconditions is what the adoption evidence says matters most.
- Keeping `requires` executable at module boundaries while erasing proved internal checks reconciles the goal of stripping all contract calls with the Spec# soundness warning: calls from unverified Kotlin or Java code cannot be assumed to respect preconditions. Code Contracts' public-surface option is prior art for this split, and its documented holes translate directly: function references and lambdas created from internal functions, and public functions that delegate their validation to private helpers.
- Gradual verification is the one model that would let unproved contracts degrade to runtime checks automatically instead of failing the build; it is research-grade and tied to a specific verifier architecture, so it is an option to keep open, not a foundation.
- A vacuity check (satisfiable preconditions, reachable postconditions) is cheap insurance against the failure mode in which users "fix" a failing proof by writing a contradictory `requires`.

### Gaps
- The Thales/AdaCore booklet itself was not read in full (only its table of contents surfaced); level definitions are quoted from the SPARK User's Guide, which reproduces them.
- No data was found on how many SPARK users stop at each level, or on the measured cost of moving between levels.
- Details of the NVIDIA adoption (team size, training, lines of SPARK) are in a PDF that was not retrieved; the claims cited are vendor-reported.
