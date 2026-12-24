# Feasibility spike: `requires { }` / `ensures { }` + SMT + K2 compiler plugin

Status: complete. Experiments A and B ran completely. Experiment C reached the minimum goal and
both stretch goals. Everything that failed or was not verified is labelled where it occurs and
collected again in "Not verified, failed, or blocked" near the end.

## Results at a glance

| Experiment | Outcome |
|---|---|
| A. Inline-lambda DSL | No call, no allocation, no lambda class and no predicate code is left in the caller. What remains per spec call is 3 bytes of dead bytecode (`iconst_0; istore; nop`) plus debugger metadata. Identical across modules and jars. A non-inline DSL leaves `invokedynamic` + a call per spec. |
| B. SMT proof loop | KSMT 0.6.7 (bundled Z3 5.0.0.0) works in-process from Kotlin on macOS arm64 with nothing installed. All expected answers were reproduced: `abs` proved over mathematical integers, counterexample `x = -2147483648` over 32-bit bit-vectors, proved with the precondition; the three loop obligations of `sumTo` proved in 0.5 to 3.7 ms each over mathematical integers. The bit-vector encoding of `sumTo` is brittle: a counterexample comes back in 15 ms, but two trivially valid obligations time out at 30 s and one valid obligation flips between 26 ms and more than 60 s when the two sides of one equation are swapped. First-solver start-up is 1.2 s, of which all but about 36 ms is the loading of a freshly unpacked native library. |
| C. K2 compiler plugin | Works on Kotlin 2.5.0 with the Kotlin Toolchain 0.15.0, no Gradle involved. A FIR checker reports each spec call with source text and FIR rendering (minimum goal), translates a toy integer fragment to SMT and reports "verified" / "counterexample: x = -2147483648" as compiler diagnostics (stretch 1), and an IR extension deletes the spec calls (byte-identical to a function without specs) or rewrites them into runtime checks (stretch 2). The toolchain cannot apply a plugin that is a module of the same project: the plugin has to be referenced by Maven coordinates (published to a redirected Maven Local in this spike). |

Environment for all experiments (measured on 2026-12-19):

| Item | Value |
|---|---|
| Machine | macOS 26.7.3, Apple Silicon (arm64) |
| Build tool | Kotlin Toolchain 0.15.0 (`./kotlin --version` prints `Kotlin Toolchain version 0.15.0 (cfb9126, 2026-12-09)`) |
| Kotlin compiler | 2.5.0 for every result in this file (see "Compiler version per result") |
| JDK | Temurin 25.0.5.1+2 provisioned by the toolchain (default `jvm.release: 25`, class file major version 69) |
| SMT | KSMT 0.6.7 (`io.ksmt:ksmt-core`, `io.ksmt:ksmt-z3`), which bundles Z3 5.0.0.0 as native libraries |

Paths in this file are relative to the spike directory listed at the very end, written `<SPIKE>`
in tool output. `<CACHE>` stands for the toolchain's cache directory
(`~/Library/Caches/JetBrains/Kotlin`).

### Compiler version per result

Every compilation in A, B and C used Kotlin 2.5.0, the newest version on Maven Central on the day
of the spike (`maven-metadata.xml` of `org.jetbrains.kotlin:kotlin-compiler-embeddable` lists
`<latest>2.5.0</latest>`). No result was obtained with any other Kotlin version, so nothing had
to be re-run.

| Result | How 2.5.0 was selected | Evidence |
|---|---|---|
| A, toolchain builds | toolchain default (the `module.yaml` files of A do not set `settings.kotlin.version`) | class files carry `kotlin.Metadata(mv=[2,5,0])`; `./kotlin show settings` prints `version: 2.5.0  # default` under `kotlin:` |
| A, jar / JVM-target / `InlineOnly` / benchmark variants | `K2JVMCompiler` run directly from `kotlin-compiler-embeddable-2.5.0.jar` (script `tools/kotlinc-embeddable.sh`) | `-version` prints `kotlinc-jvm 2.5.0 (JRE 25.0.5.1+2-LTS)` |
| B | toolchain default | build log: `kotlin-build-tools-impl-2.5.0`, `kotlin-stdlib-2.5.0.jar` on the classpath |
| C, plugin, spec library and consumer | pinned: `settings.kotlin.version: 2.5.0` in all three `module.yaml` files; plugin compiled against `kotlin-compiler-embeddable:2.5.0` | build log: `kotlin-build-tools-impl-2.5.0`, `kotlin-compiler-embeddable-2.5.0.jar` |
| C, "several compilations in one JVM" harness | `K2JVMCompiler` from `kotlin-compiler-embeddable-2.5.0.jar` | same jar as above |

No effort went into supporting any other compiler version.

## Experiment A: does an inline-lambda DSL really cost nothing?

### Result in one paragraph

Almost, but not exactly nothing. With `inline fun requires(predicate: () -> Boolean) {}` the
predicate lambda is never compiled into the caller at all (no lambda class, no `invokedynamic`,
no call, not even the code of an "expensive" predicate). What remains per spec call is a
3-byte debugger marker: `iconst_0; istore_N; nop`, one fake local variable
(`$i$f$requires` / `$i$f$ensures`) in the `LocalVariableTable`, two extra `LineNumberTable`
entries and an SMAP (`SourceDebugExtension`) entry. The result is byte-for-byte the same when
the DSL lives in another module (class directory) or in a jar. HotSpot inlines both versions and a
naive timing loop shows no difference. A non-inline DSL, in contrast, leaves real work behind
(lambda object creation plus a call per spec).

### What was run

Project: `a-inline/` (multi-module Kotlin Toolchain project, `./kotlin build`). Compiler: Kotlin 2.5.0 for every
result of this experiment (see "Compiler version per result" above).

`project.yaml`:

```yaml
modules:
  - speclib
  - same-module
  - cross-module
  - non-inline
```

`same-module/src/main.kt` (`module.yaml`: `product: jvm/app`):

```kotlin
inline fun requires(predicate: () -> Boolean) {}
inline fun <T> ensures(predicate: (T) -> Boolean) {}

fun abs(x: Int): Int {
    requires { x > Int.MIN_VALUE }
    ensures<Int> { it >= 0 }
    return if (x < 0) -x else x
}

fun absPlain(x: Int): Int = if (x < 0) -x else x

// A predicate that calls another function and does "expensive" work:
// is any of it left in the caller's bytecode?
fun expensive(x: Int): Boolean { var s = 0L; for (i in 0..x) s += i; return s >= 0 }

fun absExpensiveSpec(x: Int): Int {
    requires { expensive(x) && listOf(1, 2, 3).sum() == 6 }
    ensures<Int> { r -> expensive(r) }
    return if (x < 0) -x else x
}

fun main() {
    println(abs(-5) + absPlain(-5) + absExpensiveSpec(-5))
}
```

`speclib/src/Spec.kt` (`module.yaml`: `product: jvm/lib`):

```kotlin
package spec

inline fun requires(predicate: () -> Boolean) {}
inline fun <T> ensures(predicate: (T) -> Boolean) {}
```

`cross-module/src/main.kt` (`module.yaml`: `product: jvm/app`, `dependencies: - //speclib`):
same `abs` / `absPlain`, with `import spec.requires` / `import spec.ensures`.

`non-inline/src/main.kt`: same as `same-module` but the two DSL functions are declared without
`inline`.

Disassembly: `javap -c -p -l <class>` and `javap -v -p <class>` from the JDK 25 that the toolchain
provisioned (the system JDK 24 `javap` refuses class file version 69).

### Evidence

Same module, inline DSL (`javap -c -p -l`, trimmed to the two functions):

```
  public static final int abs(int);
    Code:
         0: iconst_0
         1: istore_1
         2: nop
         3: iconst_0
         4: istore_1
         5: nop
         6: iload_0
         7: ifge          15
        10: iload_0
        11: ineg
        12: goto          16
        15: iload_0
        16: ireturn
      LineNumberTable:
        line 5: 0
        line 26: 2
        line 6: 3
        line 27: 5
        line 7: 6
      LocalVariableTable:
        Start  Length  Slot  Name   Signature
            2       1     1 $i$f$requires   I
            5       1     1 $i$f$ensures   I
            0      17     0     x   I

  public static final int absPlain(int);
    Code:
         0: iload_0
         1: ifge          9
         4: iload_0
         5: ineg
         6: goto          10
         9: iload_0
        10: ireturn
      LineNumberTable:
        line 10: 0
      LocalVariableTable:
        Start  Length  Slot  Name   Signature
            0      11     0     x   I
```

`javap -v` adds: `abs` has `stack=1, locals=2` (`absPlain`: `locals=1`), and the class carries

```
SourceDebugExtension:
  SMAP
  main.kt
  Kotlin
  *S Kotlin
  *F
  + 1 main.kt
  MainKt
  *L
  1#1,15:1
  1#1:16
  2#1:17
  *S KotlinDebug
  ...
```

(the synthetic line numbers 26/27, 16/17 in the single-file version, map the `nop` back to the
body of the inline function for the debugger).

Residue per spec call, exactly:

| Residue | Present? |
|---|---|
| Call instruction (`invokestatic`, `invokedynamic`, ...) | no |
| Lambda class / synthetic lambda method | no (the output directory contains only `MainKt.class`) |
| Code of the predicate | no. `absExpensiveSpec` (predicate calls `expensive(x)` and `listOf(1,2,3).sum()`) compiles to exactly the same 17 bytes as `abs` |
| Fake debugger local `$i$f$requires` / `$i$f$ensures` | yes: `iconst_0; istore_1` (2 bytes), one shared extra local slot, one `LocalVariableTable` entry each |
| `nop` | yes: 1 byte each (line-number anchor for the empty inlined body) |
| Extra `LineNumberTable` entries | yes: 2 per call (call line + synthetic line of the inline function body) |
| `SourceDebugExtension` (SMAP) entries | yes |
| Fake local `$i$a$-requires-...` for the lambda | no (the lambda is never invoked inside the inline function, so it is never inlined) |

Total: 6 bytes of bytecode for the two spec calls (`abs` = 17 bytes, `absPlain` = 11 bytes).

Cross-module (class directory on the classpath; the toolchain passed
`-classpath .../speclibjvm/kotlin-output:...kotlin-stdlib-2.5.0.jar:...`): `abs` is identical,
instruction for instruction, to the same-module version above (only the synthetic line numbers
differ: 16/17).

Jar variant (`K2JVMCompiler -Xjdk-release=25 -cp speclib-jvm.jar:kotlin-stdlib-2.5.0.jar -d out cross-module/src/main.kt`,
compiler run from `kotlin-compiler-embeddable-2.5.0.jar`): identical again.

Other JVM targets (`-jvm-target 1.8` and `-jvm-target 17`): identical `abs` bytecode.

Non-inline DSL, for contrast:

```
  public static final int abs(int);
    Code:
         0: iload_0
         1: invokedynamic #43,  0             // InvokeDynamic #0:invoke:(I)Lkotlin/jvm/functions/Function0;
         6: invokestatic  #45                 // Method requires:(Lkotlin/jvm/functions/Function0;)V
         9: invokedynamic #56,  0             // InvokeDynamic #1:invoke:()Lkotlin/jvm/functions/Function1;
        14: invokestatic  #58                 // Method ensures:(Lkotlin/jvm/functions/Function1;)V
        17: iload_0
        18: ifge          26
        21: iload_0
        22: ineg
        23: goto          27
        26: iload_0
        27: ireturn
  ...
  private static final boolean abs$lambda$0(int);     // x > Int.MIN_VALUE
  private static final boolean abs$lambda$1(int);     // it >= 0
```

That is: two `invokedynamic` lambda creations (the first one captures `x`, so it allocates a
`Function0` per call unless the JIT removes it), two real calls (each runs
`Intrinsics.checkNotNullParameter`), and two synthetic methods holding the predicate code.

Run-time sanity check (naive loop, not JMH; `extras/bench.kt`, 10^9 calls per round, JDK 25, C2):

```
round 3: abs(spec) 230 ms, absPlain 231 ms (sums equal: true)
round 4: abs(spec) 231 ms, absPlain 230 ms (sums equal: true)
round 5: abs(spec) 230 ms, absPlain 232 ms (sums equal: true)
```

`-XX:+PrintInlining` shows both being inlined into the loop, with the size HotSpot uses for its
inlining heuristics:

```
@ 12   BenchKt::abs (17 bytes)   inline (hot)
@ 12   BenchKt::absPlain (11 bytes)   inline (hot)
```

### Extra observations made on the way

1. **`ensures { it >= 0 }` does not compile.** Without the explicit type argument the compiler
   reports `error: cannot infer type for type parameter 'T'. Specify it explicitly.` Both
   `ensures<Int> { it >= 0 }` and `ensures { r: Int -> r >= 0 }` compile. A plugin could not fix
   this from a FIR checker (it is a resolution error); the DSL shape has to live with it or use a
   different shape (for example a `result` placeholder property).
2. **Inline functions tie the library to the consumer's JVM target.** Compiling a consumer with the
   compiler's default target against the library built by the toolchain (JVM 25) fails with
   `error: cannot inline bytecode built with JVM target 25 into bytecode that is being built with JVM target 1.8. Specify proper '-jvm-target' option.`
   A published spec library with inline functions must therefore be built for the lowest JVM
   target it wants to support.
3. **The floor for a pure library is one `nop` per call.** With the unsupported hack
   `@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")` + `@kotlin.internal.InlineOnly`
   the fake locals disappear and `abs` starts with `nop; nop; iload_0; ...`. Kotlin 2.5.0 still
   accepts this but warns: `suppression of error 'INVISIBLE_REFERENCE' might compile and work, but the compiler behavior is UNSPECIFIED and WILL NOT BE PRESERVED`.
   Not a route to build on. Removing the calls in an IR plugin (experiment C) is the clean way to
   get to literally zero.

### What this proves, and caveats

- Proves: on Kotlin 2.5.0 / JVM, an empty `inline` function taking a lambda erases the predicate
  completely; the leftover is debugger metadata plus 3 bytes of dead bytecode per call; no
  allocation, no call, in or across modules.
- The 3 bytes are not free in every sense: they count towards HotSpot's bytecode-size based
  inlining thresholds (`MaxInlineSize` = 35 bytes for cold call sites) and they are executed by the
  interpreter before JIT compilation. Not measured beyond the naive loop above.
- Not verified: Android (D8/R8), Kotlin/Native, Kotlin/JS and Wasm back ends. The experiment is
  JVM only.
- Because the lambda body is never compiled, the predicate has no run-time meaning at all in this
  design: a "debug build that asserts" cannot be produced by the library alone; it needs either a
  different function body (`if (!predicate()) throw ...`, selected at build time) or the compiler
  plugin rewrite of experiment C.

## Experiment B: the SMT proof loop, driven from Kotlin

### Result in one paragraph

The loop "build a verification condition, ask the solver whether its negation is satisfiable,
print PROVED or a counterexample" is a 25-line helper function on top of KSMT, and it runs
in-process on macOS arm64 without installing a solver (KSMT ships Z3 as native libraries inside
its jars). All answers the task expected came back: `abs` is proved over mathematical integers,
refuted over 32-bit bit-vectors with exactly `x = -2147483648`, and proved again with
`requires x > Int.MIN_VALUE`. The three loop obligations of `sumTo` are proved over mathematical
integers in 0.5 to 3.7 ms each, with the division and with the division-free invariant; the
nonlinear term caused no trouble there. Over bit-vectors the same loop is a different story: the
solver finds an overflow counterexample in 15 ms, but two obligations that are valid for a
trivial reason run into the 30 s timeout, a bounded version of the proof needs 7.7 s, and one
valid obligation takes either 26 ms or more than 60 s depending on which side of an equation is
written first. Solver start-up costs 1.2 s per JVM in KSMT's default configuration; 36 ms is
achievable (measured) when the native libraries sit at a stable location on disk.

### What was run

- Project `b-smt/`, a single Kotlin Toolchain module. `module.yaml`:

  ```yaml
  product: jvm/app

  dependencies:
    - io.ksmt:ksmt-core:0.6.7
    - io.ksmt:ksmt-z3:0.6.7
  ```

- Build: `./kotlin build` (Kotlin 2.5.0, JDK 25). The toolchain resolved these jars (sizes on
  disk): `ksmt-core` 1.5 MB, `ksmt-z3-core` 0.4 MB (contains the `com.microsoft.z3` Java
  bindings), `ksmt-z3-native-mac-arm` 9.8 MB, `ksmt-z3-native-mac-x64` 10.7 MB,
  `ksmt-z3-native-linux-x64` 16.1 MB, `ksmt-z3-native-windows-x64` 7.9 MB, `fastutil-core` 6.3 MB,
  `kotlinx-collections-immutable-jvm` 0.2 MB. Together about 53 MB; all four native jars are
  always resolved. A Linux arm64 native jar (`ksmt-z3-native-linux-arm:0.6.7`) exists on Maven
  Central but is not among the dependencies of `ksmt-z3:0.6.7`; not tested.
- Run: `./run.sh 30`, which starts `MainKt` directly on the JDK
  (`java --enable-native-access=ALL-UNNAMED -cp <output dir>:<the jars above> MainKt 30`), so no
  build tool is inside the measured time. The argument is the timeout in seconds for the
  bit-vector queries.
- The program prints the Z3 version itself: `Z3 5.0.0.0`.
- Timing method: `kotlin.time.measureTimedValue` around "create solver, assert, check, read
  model, close solver", one fresh `KZ3Solver` per query. Every query runs twice in the same JVM
  ("pass 1" cold, "pass 2" warm). Single machine, one run per configuration, other build
  processes were running on the machine at times: read the numbers as orders of magnitude.

### How the verification conditions were encoded by hand

`abs`: the body `if (x < 0) -x else x` becomes the term `result = ite(x < 0, -x, x)`. The
obligation is `pre ==> post(result)`. The solver is asked whether `pre && !post(result)` is
satisfiable: "unsat" means proved, "sat" yields a model, which is the counterexample.

`sumTo` (`var i = 0; var s = 0; while (i < n) { i++; s += i }; return s`, with
`requires n >= 0`, `ensures result == n * (n + 1) / 2`, invariant
`0 <= i && i <= n && s == i * (i + 1) / 2`) becomes three separate queries:

1. entry: `pre ==> Inv(0, 0)`
2. preservation: `pre && Inv(i, s) && i < n ==> Inv(i + 1, s + i + 1)`
3. exit: `pre && Inv(i, s) && !(i < n) ==> s == n * (n + 1) / 2`

Each encoding exists twice: over mathematical integers (`KIntSort`) and over 32-bit bit-vectors
(`KBv32Sort`, signed comparisons, `bvsdiv`). One detail needs care in the integer encoding:
Kotlin's `/` truncates toward zero while SMT-LIB's `div` rounds toward minus infinity for a
positive divisor, so `/` is encoded as `ite(a >= 0, a div b, -((-a) div b))`.

### The program

`b-smt/src/main.kt`, complete. Blocks 1 to 4 are what the task asked for; blocks 5, 6 and 7 are
additions made while investigating the bit-vector results. The environment variables `DUMP`,
`TAG`, `SKIP6` and `LAZYPOST` exist only for the instability investigation described below.

```kotlin
import io.ksmt.KContext
import io.ksmt.expr.KBitVec32Value
import io.ksmt.expr.KExpr
import io.ksmt.solver.KSolverStatus
import io.ksmt.solver.z3.KZ3Solver
import io.ksmt.solver.z3.KZ3SolverConfiguration
import io.ksmt.sort.KBoolSort
import io.ksmt.sort.KBv32Sort
import io.ksmt.sort.KIntSort
import io.ksmt.utils.getValue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.time.measureTime
import kotlin.time.measureTimedValue

typealias Bool = KExpr<KBoolSort>
typealias MInt = KExpr<KIntSort>   // mathematical (unbounded) integer
typealias BInt = KExpr<KBv32Sort>  // Kotlin Int: 32-bit two's complement

fun ms(d: Duration) = "%.1f ms".format(d.inWholeMicroseconds / 1000.0)
fun show(v: KExpr<*>) = if (v is KBitVec32Value) "${v.intValue}" else "$v"
val gaveUp = mutableSetOf<String>() // queries that timed out in pass 1 are not repeated in pass 2

/**
 * Proves `hyps ==> goal` by asking the solver whether `hyps && !goal` is satisfiable.
 * Returns the counterexample (values of [vars]) or null.
 */
fun KContext.prove(
    name: String, hyps: List<Bool>, goal: Bool, vars: List<KExpr<*>>,
    timeout: Duration = 30.seconds, z3: (KZ3SolverConfiguration.() -> Unit)? = null,
): List<KExpr<*>>? {
    if (name in gaveUp) return null.also { println("  %-66s %10s  (not repeated)".format(name, "")) }
    var cex: List<KExpr<*>>? = null
    val (answer, time) = measureTimedValue {
        KZ3Solver(this).use { solver ->
            z3?.let { solver.configure(it) }
            hyps.forEach { solver.assert(it) }
            solver.assert(!goal)
            System.getenv("DUMP")?.let { if (name.startsWith(it)) java.io.File("dump-${it}-${System.getenv("TAG") ?: "x"}.smt2").writeText(solver.nativeSolver().toString()) }
            when (solver.check(timeout)) {
                KSolverStatus.UNSAT -> "PROVED (negated VC is unsat)"
                KSolverStatus.SAT -> solver.model().let { m ->
                    val values = vars.map { m.eval(it, true) }.also { cex = it }
                    "COUNTEREXAMPLE " + vars.zip(values).joinToString { (v, value) -> "$v = ${show(value)}" }
                }
                KSolverStatus.UNKNOWN -> "UNKNOWN (${solver.reasonOfUnknown()})".also { gaveUp += name }
            }
        }
    }
    println("  %-66s %10s  %s".format(name, ms(time), answer))
    return cex
}

fun KContext.queries(bvTimeout: Duration) {
    // ---- 1. abs over mathematical integers, no precondition -------------------------------------
    run {
        val x by intSort
        val result = mkIte(x lt 0.expr, -x, x)
        prove("1  abs, math ints, no precondition: result >= 0", emptyList(), result ge 0.expr, listOf(x))
    }
    // ---- 2. abs over 32-bit bitvectors (real Kotlin Int semantics) ------------------------------
    run {
        val x by bv32Sort
        val result = mkIte(mkBvSignedLessExpr(x, mkBv(0)), mkBvNegationExpr(x), x)
        val post = mkBvSignedGreaterOrEqualExpr(result, mkBv(0))
        val pre = mkBvSignedGreaterExpr(x, mkBv(Int.MIN_VALUE))
        prove("2a abs, bv32, no precondition: result >= 0", emptyList(), post, listOf(x))
        prove("2b abs, bv32, requires x > Int.MIN_VALUE: result >= 0", listOf(pre), post, listOf(x))
    }
    // ---- 3. sumTo over mathematical integers ----------------------------------------------------
    run {
        val n by intSort; val i by intSort; val s by intSort
        val vars = listOf(n, i, s)
        // Kotlin's `/` truncates toward zero, SMT-LIB `div` rounds toward -infinity (for a positive divisor).
        fun kdiv(a: MInt, b: MInt): MInt = mkIte(a ge 0.expr, a / b, -(-a / b))
        fun tri(k: MInt): MInt = kdiv(k * (k + 1.expr), 2.expr)
        val pre = n ge 0.expr
        val guard = i lt n
        val i1 = i + 1.expr           // i++
        val s1 = s + i1               // s += i

        fun inv(i: MInt, s: MInt): Bool = (0.expr le i) and (i le n) and (s eq tri(i))
        prove("3a sumTo, math ints, with '/': invariant holds on entry", listOf(pre), inv(0.expr, 0.expr), vars)
        prove("3b sumTo, math ints, with '/': invariant preserved", listOf(pre, inv(i, s), guard), inv(i1, s1), vars)
        prove("3c sumTo, math ints, with '/': inv && !guard ==> post", listOf(pre, inv(i, s), !guard), s eq tri(n), vars)

        fun inv2(i: MInt, s: MInt): Bool = (0.expr le i) and (i le n) and (2.expr * s eq i * (i + 1.expr))
        prove("3d sumTo, math ints, 2*s == i*(i+1): entry", listOf(pre), inv2(0.expr, 0.expr), vars)
        prove("3e sumTo, math ints, 2*s == i*(i+1): preserved", listOf(pre, inv2(i, s), guard), inv2(i1, s1), vars)
        prove("3f sumTo, math ints, 2*s == i*(i+1): exit ==> 2*s == n*(n+1)", listOf(pre, inv2(i, s), !guard), 2.expr * s eq n * (n + 1.expr), vars)

        // Extra (6): keep mathematical integers, but add "no overflow" obligations for the Int operations of the body.
        val max = Int.MAX_VALUE.expr
        val ints = mkAnd(vars.map { (Int.MIN_VALUE.expr le it) and (it le max) }) // n, i and s are Kotlin Ints
        if (System.getenv("SKIP6") == null) {
        prove("6a sumTo, math ints + overflow VCs: i + 1 <= Int.MAX", listOf(pre, ints, inv(i, s), guard), i1 le max, vars)
        prove("6b sumTo, math ints + overflow VCs: s + i <= Int.MAX", listOf(pre, ints, inv(i, s), guard), s1 le max, vars)
        prove("6c   same as 6b, with requires n <= 65535", listOf(pre, ints, n le 65535.expr, inv(i, s), guard), s1 le max, vars)
        }
    }
    // ---- 4. sumTo over 32-bit bitvectors --------------------------------------------------------
    run {
        val n by bv32Sort; val i by bv32Sort; val s by bv32Sort
        val vars = listOf(n, i, s)
        infix fun BInt.sle(o: BInt) = mkBvSignedLessOrEqualExpr(this, o)
        infix fun BInt.slt(o: BInt) = mkBvSignedLessExpr(this, o)
        fun tri(k: BInt): BInt = mkBvSignedDivExpr(mkBvMulExpr(k, mkBvAddExpr(k, mkBv(1))), mkBv(2)) // bvsdiv truncates like Kotlin
        val pre = mkBv(0) sle n
        val guard = i slt n
        val i1 = mkBvAddExpr(i, mkBv(1))
        val s1 = mkBvAddExpr(s, i1)

        fun inv(i: BInt, s: BInt): Bool = (mkBv(0) sle i) and (i sle n) and (s eq tri(i))
        prove("4a sumTo, bv32, with '/': invariant holds on entry", listOf(pre), inv(mkBv(0), mkBv(0)), vars, bvTimeout)
        prove("4b sumTo, bv32, with '/': invariant preserved", listOf(pre, inv(i, s), guard), inv(i1, s1), vars, bvTimeout)?.let { cex ->
            val (nv, iv, sv) = cex.map { (it as KBitVec32Value).intValue }
            fun invK(i: Int, s: Int) = 0 <= i && i <= nv && s == i * (i + 1) / 2 // the invariant, executed with Kotlin Ints
            println("       replayed in Kotlin: invariant before = ${invK(iv, sv)}, guard = ${iv < nv}, invariant after i++; s += i = ${invK(iv + 1, sv + iv + 1)}")
        }
        prove("4c sumTo, bv32, with '/': inv && !guard ==> post", listOf(pre, inv(i, s), !guard), s eq tri(n), vars, bvTimeout)

        fun inv2(i: BInt, s: BInt): Bool = (mkBv(0) sle i) and (i sle n) and (mkBvMulExpr(mkBv(2), s) eq mkBvMulExpr(i, mkBvAddExpr(i, mkBv(1))))
        val post2 by lazy { mkBvMulExpr(mkBv(2), s) eq mkBvMulExpr(n, mkBvAddExpr(n, mkBv(1))) }
        if (System.getenv("LAZYPOST") == null) post2.hashCode() // create the expression now (default) or only when 4f needs it
        prove("4d sumTo, bv32, 2*s == i*(i+1): entry", listOf(pre), inv2(mkBv(0), mkBv(0)), vars, bvTimeout)
        prove("4e sumTo, bv32, 2*s == i*(i+1): preserved", listOf(pre, inv2(i, s), guard), inv2(i1, s1), vars, bvTimeout)
        prove("4f sumTo, bv32, 2*s == i*(i+1): exit ==> 2*s == n*(n+1)", listOf(pre, inv2(i, s), !guard), post2, vars, bvTimeout)

        // Extra (5): repair the overflow with a bound. 46340 is the largest n for which n * (n + 1) fits in an Int.
        val bounded = n sle mkBv(46340)
        prove("5  sumTo, bv32, with '/', requires n <= 46340: preserved", listOf(pre, bounded, inv(i, s), guard), inv(i1, s1), vars, bvTimeout)

        // Extra (7): the queries that time out, with Z3's int-blasting bit-vector solver instead of bit-blasting.
        val intBlast: KZ3SolverConfiguration.() -> Unit = { setZ3Option("smt.bv.solver", 2) }
        prove("7c = 4c with smt.bv.solver=2 (int-blasting)", listOf(pre, inv(i, s), !guard), s eq tri(n), vars, bvTimeout, intBlast)
        prove("7e = 4e with smt.bv.solver=2 (int-blasting)", listOf(pre, inv2(i, s), guard), inv2(i1, s1), vars, bvTimeout, intBlast)
        prove("7f = 4f with smt.bv.solver=2 (int-blasting)", listOf(pre, inv2(i, s), !guard), post2, vars, bvTimeout, intBlast)
        prove("7g = 5  with smt.bv.solver=2 (int-blasting)", listOf(pre, bounded, inv(i, s), guard), inv(i1, s1), vars, bvTimeout, intBlast)
    }
}

// Ground truth by execution, with real Kotlin Int semantics.
fun abs(x: Int): Int = if (x < 0) -x else x
fun sumTo(n: Int): Int { var i = 0; var s = 0; while (i < n) { i++; s += i }; return s }

fun main(args: Array<String>) {
    val bvTimeout = (args.firstOrNull()?.toInt() ?: 30).seconds
    val start = TimeSource.Monotonic.markNow()
    val ctx = KContext()
    println("KContext()                                   ${ms(start.elapsedNow())}")
    println("first KZ3Solver(ctx) (unpacks + loads libz3)  ${ms(measureTime { KZ3Solver(ctx).close() })}")
    println("second KZ3Solver(ctx) + trivial check()       ${ms(measureTime { KZ3Solver(ctx).use { it.check() } })}")
    println("Z3 version: ${com.microsoft.z3.Version.getFullVersion()}, BV timeout: $bvTimeout")
    for (pass in listOf("pass 1 (cold JVM)", "pass 2 (same JVM, warm)")) {
        println(pass)
        println("  total for this pass: ${ms(measureTime { ctx.queries(bvTimeout) })}")
    }
    println("total since start of main: ${ms(start.elapsedNow())}")
    println("ground truth by execution:")
    println("  abs(Int.MIN_VALUE) = ${abs(Int.MIN_VALUE)}")
    for (n in listOf(46340, 46341)) println("  sumTo($n) = ${sumTo(n)}, n * (n + 1) / 2 = ${n * (n + 1) / 2}")
}
```

### Raw output

`./run.sh 30` (file `b-smt/result-default-30s.txt`; the last four lines come from `time` and the
shell):

```
KContext()                                   3.9 ms
first KZ3Solver(ctx) (unpacks + loads libz3)  1209.3 ms
second KZ3Solver(ctx) + trivial check()       5.4 ms
Z3 version: Z3 5.0.0.0, BV timeout: 30s
pass 1 (cold JVM)
  1  abs, math ints, no precondition: result >= 0                       10.0 ms  PROVED (negated VC is unsat)
  2a abs, bv32, no precondition: result >= 0                            16.9 ms  COUNTEREXAMPLE x = -2147483648
  2b abs, bv32, requires x > Int.MIN_VALUE: result >= 0                  4.7 ms  PROVED (negated VC is unsat)
  3a sumTo, math ints, with '/': invariant holds on entry                0.7 ms  PROVED (negated VC is unsat)
  3b sumTo, math ints, with '/': invariant preserved                     2.5 ms  PROVED (negated VC is unsat)
  3c sumTo, math ints, with '/': inv && !guard ==> post                  3.7 ms  PROVED (negated VC is unsat)
  3d sumTo, math ints, 2*s == i*(i+1): entry                             0.6 ms  PROVED (negated VC is unsat)
  3e sumTo, math ints, 2*s == i*(i+1): preserved                         2.0 ms  PROVED (negated VC is unsat)
  3f sumTo, math ints, 2*s == i*(i+1): exit ==> 2*s == n*(n+1)           2.2 ms  PROVED (negated VC is unsat)
  6a sumTo, math ints + overflow VCs: i + 1 <= Int.MAX                   1.0 ms  PROVED (negated VC is unsat)
  6b sumTo, math ints + overflow VCs: s + i <= Int.MAX                   3.3 ms  COUNTEREXAMPLE n = 65537, i = 65535, s = 2147450880
  6c   same as 6b, with requires n <= 65535                              2.5 ms  PROVED (negated VC is unsat)
  4a sumTo, bv32, with '/': invariant holds on entry                     0.5 ms  PROVED (negated VC is unsat)
  4b sumTo, bv32, with '/': invariant preserved                         14.8 ms  COUNTEREXAMPLE n = 1263423327, i = 1245987421, s = 812657683
       replayed in Kotlin: invariant before = true, guard = true, invariant after i++; s += i = false
  4c sumTo, bv32, with '/': inv && !guard ==> post                   30012.0 ms  UNKNOWN (timeout)
  4d sumTo, bv32, 2*s == i*(i+1): entry                                  0.8 ms  PROVED (negated VC is unsat)
  4e sumTo, bv32, 2*s == i*(i+1): preserved                             23.4 ms  PROVED (negated VC is unsat)
  4f sumTo, bv32, 2*s == i*(i+1): exit ==> 2*s == n*(n+1)            30008.6 ms  UNKNOWN (timeout)
  5  sumTo, bv32, with '/', requires n <= 46340: preserved            7667.1 ms  PROVED (negated VC is unsat)
  7c = 4c with smt.bv.solver=2 (int-blasting)                        30008.1 ms  UNKNOWN (timeout)
  7e = 4e with smt.bv.solver=2 (int-blasting)                           21.6 ms  PROVED (negated VC is unsat)
  7f = 4f with smt.bv.solver=2 (int-blasting)                        30014.5 ms  UNKNOWN (timeout)
  7g = 5  with smt.bv.solver=2 (int-blasting)                         7359.4 ms  PROVED (negated VC is unsat)
  total for this pass: 135199.8 ms
pass 2 (same JVM, warm)
  1  abs, math ints, no precondition: result >= 0                        1.4 ms  PROVED (negated VC is unsat)
  2a abs, bv32, no precondition: result >= 0                             3.7 ms  COUNTEREXAMPLE x = -2147483648
  2b abs, bv32, requires x > Int.MIN_VALUE: result >= 0                  4.0 ms  PROVED (negated VC is unsat)
  3a sumTo, math ints, with '/': invariant holds on entry                0.5 ms  PROVED (negated VC is unsat)
  3b sumTo, math ints, with '/': invariant preserved                     1.4 ms  PROVED (negated VC is unsat)
  3c sumTo, math ints, with '/': inv && !guard ==> post                  3.0 ms  PROVED (negated VC is unsat)
  3d sumTo, math ints, 2*s == i*(i+1): entry                             0.5 ms  PROVED (negated VC is unsat)
  3e sumTo, math ints, 2*s == i*(i+1): preserved                         1.8 ms  PROVED (negated VC is unsat)
  3f sumTo, math ints, 2*s == i*(i+1): exit ==> 2*s == n*(n+1)           2.3 ms  PROVED (negated VC is unsat)
  6a sumTo, math ints + overflow VCs: i + 1 <= Int.MAX                   0.8 ms  PROVED (negated VC is unsat)
  6b sumTo, math ints + overflow VCs: s + i <= Int.MAX                   2.8 ms  COUNTEREXAMPLE n = 65537, i = 65535, s = 2147450880
  6c   same as 6b, with requires n <= 65535                              2.4 ms  PROVED (negated VC is unsat)
  4a sumTo, bv32, with '/': invariant holds on entry                     0.5 ms  PROVED (negated VC is unsat)
  4b sumTo, bv32, with '/': invariant preserved                         13.9 ms  COUNTEREXAMPLE n = 1263423327, i = 1245987421, s = 812657683
       replayed in Kotlin: invariant before = true, guard = true, invariant after i++; s += i = false
  4c sumTo, bv32, with '/': inv && !guard ==> post                               (not repeated)
  4d sumTo, bv32, 2*s == i*(i+1): entry                                  0.6 ms  PROVED (negated VC is unsat)
  4e sumTo, bv32, 2*s == i*(i+1): preserved                             20.5 ms  PROVED (negated VC is unsat)
  4f sumTo, bv32, 2*s == i*(i+1): exit ==> 2*s == n*(n+1)                        (not repeated)
  5  sumTo, bv32, with '/', requires n <= 46340: preserved            7361.5 ms  PROVED (negated VC is unsat)
  7c = 4c with smt.bv.solver=2 (int-blasting)                                    (not repeated)
  7e = 4e with smt.bv.solver=2 (int-blasting)                           21.2 ms  PROVED (negated VC is unsat)
  7f = 4f with smt.bv.solver=2 (int-blasting)                                    (not repeated)
  7g = 5  with smt.bv.solver=2 (int-blasting)                         7337.3 ms  PROVED (negated VC is unsat)
  total for this pass: 14783.1 ms
total since start of main: 151209.1 ms
ground truth by execution:
  abs(Int.MIN_VALUE) = -2147483648
  sumTo(46340) = 1073720970, n * (n + 1) / 2 = 1073720970
  sumTo(46341) = 1073767311, n * (n + 1) / 2 = -1073716337
real 151.27
user 149.69
sys 0.49
exit: 0
```

### Findings

**1. Start-up.** In KSMT's default setup the first `KZ3Solver` of a JVM costs about 1.2 s (1.1 to
1.9 s over all runs of this spike), later solvers cost about 5 ms. Almost all of the 1.2 s is
the operating system loading a native library file it has not seen before:

- KSMT unpacks `libz3.dylib` (27 MB) and `libz3java.dylib` from its jar into a temporary
  directory each time its solver class is initialised (once per JVM here) and removes them again
  (after a run, `$TMPDIR/ksmt-unpacked-libraries` exists and is empty).
- A plain `System.load` of the two files, measured separately (`b-smt/nativeload/LoadTime.java`):

  ```
  first load of the extracted files:   System.load(libz3.dylib) 846.6 ms, System.load(libz3java.dylib) 705.9 ms
  same files, next JVM:                System.load(libz3.dylib) 4.2 ms, System.load(libz3java.dylib) 0.6 ms
  same files, next JVM:                System.load(libz3.dylib) 3.4 ms, System.load(libz3java.dylib) 0.5 ms
  fresh copy of the files (new path):  System.load(libz3.dylib) 796.2 ms, System.load(libz3java.dylib) 463.7 ms
  fresh copy of the files (new path):  System.load(libz3.dylib) 603.4 ms, System.load(libz3java.dylib) 462.8 ms
  ```

- When the content of `ksmt-z3-native-mac-arm-0.6.7.jar` is extracted once into a directory and
  that directory is put on the classpath instead of the jar, KSMT loads the libraries in place.
  `b-smt/nativeload/Startup.kt` (KContext, first solver, one real query), three runs each:

  ```
  native libraries inside the jar (default):
    KContext():                 16.8 ms
    first KZ3Solver(ctx):       1204.7 ms
    abs bv32 with precondition: 29.4 ms -> PROVED
    real 1.29                                   (runs 2 and 3: 1236.9 ms / 1199.3 ms, real 1.32 / 1.28)
  native jar extracted to a directory on the classpath:
    run 1 (files new on disk):  first KZ3Solver(ctx) 1145.4 ms, real 1.22
    run 2:                      KContext() 15.1 ms, first KZ3Solver(ctx) 36.2 ms, abs query 17.5 ms, real 0.10
    run 3:                      KContext() 15.4 ms, first KZ3Solver(ctx) 35.4 ms, abs query 17.9 ms, real 0.10
  ```

  So a whole JVM process that starts, loads Z3, proves `abs` and exits takes 0.10 s wall-clock
  once the libraries are at a stable path. Why the first load of a new file is slow was not
  investigated (it looks like a one-time check by macOS per binary; it may be specific to this
  machine's configuration). The stable-path variant has a serious catch inside a compiler
  process, see experiment C, "Solver inside the compiler".

**2. Query times.** Cold = first pass in a fresh JVM, warm = second pass in the same JVM.

| # | Query | Answer | Cold | Warm |
|---|---|---|---|---|
| 1 | `abs`, mathematical integers, no precondition | PROVED | 10.0 ms | 1.4 ms |
| 2a | `abs`, bv32, no precondition | COUNTEREXAMPLE `x = -2147483648` | 16.9 ms | 3.7 ms |
| 2b | `abs`, bv32, `requires x > Int.MIN_VALUE` | PROVED | 4.7 ms | 4.0 ms |
| 3a-3c | `sumTo`, mathematical integers, invariant with `/`: entry, preservation, exit | PROVED x3 | 0.7 / 2.5 / 3.7 ms | 0.5 / 1.4 / 3.0 ms |
| 3d-3f | `sumTo`, mathematical integers, `2 * s == i * (i + 1)`: entry, preservation, exit | PROVED x3 | 0.6 / 2.0 / 2.2 ms | 0.5 / 1.8 / 2.3 ms |
| 6a | mathematical integers + overflow obligation `i + 1 <= Int.MAX_VALUE` | PROVED | 1.0 ms | 0.8 ms |
| 6b | mathematical integers + overflow obligation `s + i <= Int.MAX_VALUE` | COUNTEREXAMPLE `n = 65537, i = 65535, s = 2147450880` | 3.3 ms | 2.8 ms |
| 6c | 6b with `requires n <= 65535` | PROVED | 2.5 ms | 2.4 ms |
| 4a | `sumTo`, bv32, with `/`: entry | PROVED | 0.5 ms | 0.5 ms |
| 4b | `sumTo`, bv32, with `/`: preservation | COUNTEREXAMPLE `n = 1263423327, i = 1245987421, s = 812657683` | 14.8 ms | 13.9 ms |
| 4c | `sumTo`, bv32, with `/`: exit | UNKNOWN (timeout 30 s) | 30012 ms | not repeated |
| 4d | `sumTo`, bv32, division-free: entry | PROVED | 0.8 ms | 0.6 ms |
| 4e | `sumTo`, bv32, division-free: preservation | PROVED (but see finding 5) | 23.4 ms | 20.5 ms |
| 4f | `sumTo`, bv32, division-free: exit | UNKNOWN (timeout 30 s) | 30009 ms | not repeated |
| 5 | `sumTo`, bv32, with `/`, `requires n <= 46340`: preservation | PROVED | 7667 ms | 7362 ms |
| 7c, 7f | 4c and 4f with `smt.bv.solver=2` | UNKNOWN (timeout 30 s) | 30 s each | not repeated |
| 7e, 7g | 4e and 5 with `smt.bv.solver=2` | PROVED | 21.6 ms / 7359 ms | 21.2 ms / 7337 ms |

**3. Nonlinear term over mathematical integers: no trouble in this example.** Both formulations
(with Kotlin's truncating `/` and the division-free `2 * s == i * (i + 1)`) are proved in at most
3.7 ms per obligation. This says nothing general: nonlinear integer arithmetic is undecidable,
and this example is easy because every goal becomes a polynomial identity after the invariant is
substituted.

**4. Bit-vectors: exact semantics, expensive and unpredictable proofs.**

- 4b is the expected overflow counterexample. The program replays it with real Kotlin `Int`
  arithmetic: the invariant holds before the iteration, the guard holds, and the invariant is
  false afterwards. Note what kind of counterexample it is: a state that satisfies the invariant
  and breaks it in one step (a counterexample to inductiveness), not a run of the program from
  its start. The values are arbitrary and change with the order of terms in the query (an earlier
  version of the same program printed `n = 2098053114, i = 1611661306, s = -274202609` after
  39 ms). The solver does not report the smallest failing input.
- Ground truth by execution (last lines of the output): `sumTo(46340) = 1073720970` equals
  `n * (n + 1) / 2`, while for 46341 the loop returns `1073767311` and the specification
  expression, evaluated with `Int` arithmetic, yields `-1073716337`. Here it is the
  specification expression that overflows first, not the loop.
- 4c and 4f are valid for a simple reason (`i <= n` and `!(i < n)` give `i == n`, and then the
  goal is the invariant), yet Z3 does not finish within 30 s. A plausible explanation, not
  verified: the 32-bit multiplications (and in 4c the division) are turned into bit-level
  circuits before the equality `i == n` is exploited.
- With the bound `n <= 46340` (the largest `n` for which `n * (n + 1)` fits into an `Int`) the
  preservation obligation is proved, in 7.7 s (query 5).
- `smt.bv.solver=2` (Z3's alternative bit-vector solver, set through
  `KZ3SolverConfiguration.setZ3Option`) made no observable difference (block 7). The same was
  tried on SMT-LIB dumps with Z3's global parameters `smt.bv.solver=2`, `smt.bv.solver=1` and
  `sat.smt=true smt.bv.solver=2`: no answer within 20 s either. Not verified: whether the option
  takes effect when set through KSMT.

**5. Proof instability, isolated to one flipped equation.** In the first version of the program
query 4e ran into the 30 s timeout (twice). In the final version, the same Kotlin code for 4e is
proved in 23 ms. The only change in between was that other queries had been added before it.
Dumping the solver input as SMT-LIB (`DUMP=4e`; files `b-smt/dump-4e-v1.smt2` and
`b-smt/dump-4e-full.smt2`) showed that the two versions sent the same formula with the conjuncts
in a different order and with the two sides of one equation swapped. So the order that KSMT gives
to the arguments of commutative operations depends on which other expressions were created
earlier in the same `KContext` (only this effect was observed; the mechanism inside KSMT was not
inspected). The old order can be brought back with `SKIP6=1 LAZYPOST=1 ./run.sh 30`, and 4e then
times out again. Narrowing down on the SMT-LIB text:

- all 36 orders of the conjuncts of hypothesis and goal: UNSAT in 18 to 24 ms each
  (`b-smt/perm/`, results in `b-smt/perm/results-10s.txt`);
- swapping the two sides of one equation in the goal: 26 ms versus more than 60 s.

`b-smt/eqflip/4e-goal-lhs-is-product.smt2`:

```
(declare-fun n () (_ BitVec 32))
(declare-fun i () (_ BitVec 32))
(declare-fun s () (_ BitVec 32))
(assert (bvsle #x00000000 n))
(assert (and (bvsle #x00000000 i) (= (bvmul #x00000002 s) (bvmul i (bvadd i #x00000001))) (bvsle i n)))
(assert (not (bvsle n i)))
(assert (not (and (= (bvmul (bvadd i #x00000001) (bvadd #x00000002 i)) (bvmul #x00000002 (bvadd s (bvadd i #x00000001))))
                  (bvsle #x00000000 (bvadd i #x00000001))
                  (bvsle (bvadd i #x00000001) n))))
```

`4e-goal-lhs-is-2s.smt2` differs in one line (`diff` output):

```
7c7
< (assert (not (and (= (bvmul (bvadd i #x00000001) (bvadd #x00000002 i)) (bvmul #x00000002 (bvadd s (bvadd i #x00000001))))
---
> (assert (not (and (= (bvmul #x00000002 (bvadd s (bvadd i #x00000001))) (bvmul (bvadd i #x00000001) (bvadd #x00000002 i)))
```

Both files through the Z3 inside KSMT, 60 s timeout (`./runclass.sh Smt2Kt 60 eqflip/*.smt2`,
runner source in `b-smt/src/smt2.kt`; output in `b-smt/eqflip/result-60s.txt`):

```
4e-goal-lhs-is-product.smt2       26.1 ms  UNSATISFIABLE
4e-goal-lhs-is-2s.smt2         60006.5 ms  UNKNOWN
```

**6. Mathematical integers plus explicit overflow obligations behave much better.** Block 6
keeps `n`, `i`, `s` as mathematical integers constrained to the `Int` range and adds one
obligation per arithmetic operation of the loop body ("the result fits into an `Int`"). All three
queries answer in 1 to 3.3 ms. The counterexample of 6b, `n = 65537, i = 65535, s = 2147450880`,
is the real overflow boundary of the loop: `s` is the correct sum of 1..65535 and adding 65536
exceeds `Int.MAX_VALUE`. With `requires n <= 65535` the obligation is proved. Note the two
different bounds: 46340 when the specification expression is itself evaluated with `Int`
arithmetic (query 5), 65535 when the specification is read mathematically and only the code must
not overflow (query 6c). Which of the two readings the DSL gives to `n * (n + 1) / 2` inside
`ensures { }` is a design decision with visible consequences.

### What this proves, and caveats

- Proves: an SMT proof loop can be driven from Kotlin/JVM with one library dependency and no
  installed solver; simple obligations over integers and booleans are answered in single-digit
  milliseconds once the solver is loaded; counterexamples come back as readable values.
- Proves: "unknown / timeout" is a real third outcome even for tiny programs, and whether a
  valid obligation is proved quickly can depend on syntactic accidents (finding 5). A tool has to
  report three outcomes and needs a policy for the third.
- Caveat: one machine, wall-clock times of single runs, other processes running. The orders of
  magnitude are solid (they repeated over several runs), the digits are not.
- Caveat: the verification conditions were written by hand. Nothing here says how hard it is to
  generate them from Kotlin code in general (experiment C does it for a toy fragment only).
- Failed attempt: the first program version ran through `./kotlin run` and looked hung; three
  queries were waiting for their 30 s timeout in each of the two passes. The final version does
  not repeat timed-out queries in pass 2 and is started with `run.sh`.
- API detail that cost time: the Kotlin name of the assert function is `solver.assert(expr)`
  (the JVM name is `assertExpr`; `Unresolved reference 'assertExpr'`).
- Not measured: an external `z3` process (SMT-LIB over a pipe) as an alternative to the in-process
  library. The official `z3-5.5.0-arm64-osx-13.3.zip` (release of 2026-12-05) was downloaded to
  `downloads/z3-release/`, but running a freshly downloaded binary was denied by the permission
  system of the session in which the spike ran, so it was never executed. The closest data point
  is the 0.10 s whole-process time of the helper JVM in finding 1.
- Not tried: other solvers. KSMT publishes bindings for Bitwuzla, cvc5 and Yices (`ksmt-bitwuzla`,
  `ksmt-cvc5`, `ksmt-yices` on Maven Central, each with a `-native-mac-arm` companion); whether a
  bit-vector specialist does better on block 4 is open.
- Not tried: running the solver in a separate process through KSMT. The KSMT README advertises
  this (for stability against solver crashes and ignored timeouts, plus a portfolio mode), and
  `io.ksmt:ksmt-runner:0.6.7` exists on Maven Central (it depends on JetBrains' `rd` RPC
  framework; presumably the module behind that feature). It is the obvious candidate for the
  classloader problem found in experiment C.
- Not tried: Linux, Windows, and the z3-turnkey / JavaSMT fallbacks (not needed, KSMT worked at
  the first attempt).
- Version note: KSMT 0.6.7 bundles Z3 5.0.0.0; the current Z3 release is 5.5.0. The instability
  result was not re-checked on the newer Z3.

## Experiment C: K2 compiler plugin

### Result in one paragraph

A K2 compiler plugin for Kotlin 2.5.0 can do all three things the design needs, and it can be
built and applied with the Kotlin Toolchain 0.15.0 alone. (1) A `FirAdditionalCheckersExtension`
finds the `requires` / `ensures` calls and reports a warning at the call, containing the source
text of the lambda and its resolved FIR. (2) A second checker translates the specs and the body
of `abs` (a toy fragment of `Int` expressions) into a KSMT query, runs Z3 inside the compiler
process and reports `verified: ...` or `counterexample: x = -2147483648 ...` as compiler
diagnostics; with the plugin option `strict=true` the counterexample is an error and the build
fails. (3) An `IrGenerationExtension` deletes the spec calls, after which `abs` is byte-for-byte
the function without specs (11 bytes, no fake locals, no SMAP), or, with `mode=debug`, turns them
into `if (!p) throw ...` checks that fire at run time. The one thing the toolchain cannot do is
apply a plugin that is a module of the same project; the plugin has to be published and
referenced by Maven coordinates. No move to Gradle was necessary. Three findings from the
side experiments matter more for the design than the API work itself: specs written inside
function bodies are invisible to incremental compilation (callers are not re-checked when a
callee's `requires` changes), a changed plugin does not re-verify unchanged files, and a solver
loaded through JNI inside the compiler either costs about 1.2 s per compile iteration or crashes
the second iteration.

### Layout

```
c-plugin/
  project.yaml       modules: consumer, plugin, spec
  spec/              jvm/lib   the DSL (two empty inline functions, package spec)
  plugin/            jvm/lib   the compiler plugin
  consumer/          jvm/app   code with specs; applies the plugin
  m2local/           the redirected "Maven Local" repository the plugin is published to
  evidence.sh        regenerates evidence/*.txt (the outputs quoted from evidence/ below)
  daemon-sim/        harness that runs several compilations in one JVM
```

`spec/module.yaml` and `spec/src/Spec.kt`:

```yaml
product: jvm/lib

settings:
  kotlin:
    version: 2.5.0
```

```kotlin
package spec

inline fun requires(predicate: () -> Boolean) {}
inline fun <T> ensures(predicate: (T) -> Boolean) {}
```

`plugin/module.yaml`:

```yaml
product: jvm/lib

dependencies:
  - org.jetbrains.kotlin:kotlin-compiler-embeddable:2.5.0: compile-only
  - io.ksmt:ksmt-core:0.6.7
  - io.ksmt:ksmt-z3:0.6.7

repositories:
  - url: mavenLocal
    publish: true

settings:
  kotlin:
    version: 2.5.0
    optIns:
      - org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
      - org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
  publishing:
    enabled: true
    group: spike.spec
    artifactId: spec-plugin
    version: 0.1.0
```

The plugin is an ordinary JVM library. What makes it a compiler plugin:

- the compile-only dependency on `kotlin-compiler-embeddable` (it becomes scope `provided` in the
  published POM, KSMT becomes `runtime`);
- two service files in `plugin/resources/META-INF/services/`:
  `org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar` containing
  `specplugin.SpecPluginRegistrar`, and `org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor`
  containing `specplugin.SpecCommandLineProcessor`;
- two opt-ins, because the whole plugin API is marked experimental
  (`This API is experimental. There are no stability guarantees for it` without the first one).

`consumer/module.yaml` (final form; the other variants tried are described under "Kotlin
Toolchain 0.15.0: what it can and cannot do"):

```yaml
product: jvm/app

dependencies:
  - //spec

repositories:
  - mavenLocal

settings:
  kotlin:
    version: 2.5.0
    compilerPlugins:
      - id: spike.spec
        dependency: spike.spec:spec-plugin:0.1.0
        options:
          mode: keep
          verify: true
          echo: false
```

`consumer/src/main.kt`:

```kotlin
import spec.ensures
import spec.requires

fun abs(x: Int): Int {
    requires { x > Int.MIN_VALUE }
    ensures<Int> { it >= 0 }
    return if (x < 0) -x else x
}

// Same function without the precondition: abs(Int.MIN_VALUE) == Int.MIN_VALUE, so the postcondition is false.
fun absNoPrecondition(x: Int): Int {
    ensures<Int> { it >= 0 }
    return if (x < 0) -x else x
}

fun absPlain(x: Int): Int = if (x < 0) -x else x

fun main(args: Array<String>) {
    println("abs(-5) = ${abs(-5)}, absPlain(-5) = ${absPlain(-5)}")
    if (args.isNotEmpty()) println("abs(${args[0]}) = ${abs(args[0].toInt())}")
    println("absNoPrecondition(Int.MIN_VALUE) = ${absNoPrecondition(Int.MIN_VALUE)}")
}
```

`consumer/src/caller.kt` (used for the incremental-compilation experiment):

```kotlin
import spec.ensures

// A caller in another file: a modular verifier would use the contract of `abs` here.
fun distance(a: Int, b: Int): Int {
    ensures<Int> { it >= 0 }
    return abs(a - b)
}
```

`consumer/src/more.kt` (more inputs for the toy verifier):

```kotlin
import spec.ensures
import spec.requires

// Wrong body (returns x instead of -x): the precondition does not help.
fun absWrong(x: Int): Int {
    requires { x > Int.MIN_VALUE }
    ensures<Int> { it >= 0 }
    return if (x < 0) x else x
}

// Two parameters, two postconditions joined with &&.
fun max(a: Int, b: Int): Int {
    ensures<Int> { it >= a && it >= b }
    ensures<Int> { it == a || it == b }
    return if (a > b) a else b
}

// True over mathematical integers, false for Kotlin's Int: overflow.
fun inc(x: Int): Int {
    ensures<Int> { it > x }
    return x + 1
}

// Outside the toy fragment: a local variable and a loop.
fun sumTo(n: Int): Int {
    requires { n >= 0 }
    ensures<Int> { it == n * (n + 1) / 2 }
    var i = 0
    var s = 0
    while (i < n) { i++; s += i }
    return s
}
```

### Commands

```
cd c-plugin
export KOTLIN_CLI_JAVA_OPTIONS="-Dmaven.repo.local=$PWD/m2local"   # keeps "Maven Local" inside the spike, ~/.m2 is not touched
./kotlin publish mavenLocal -m plugin     # compiles the plugin, publishes spike.spec:spec-plugin:0.1.0
./kotlin build -m consumer                # compiles the consumer with the plugin
```

`./kotlin publish`:

```
✓ Compilation successful for 'plugin' [jvm]
✓ Module 'plugin' published to Maven local
Publication successful
```

What the toolchain passes to the compiler for the consumer (from `build/logs/<run>/debug.log`,
line "Kotlin compiler args", plugin part only; the two comma-separated lists are shown one entry
per line):

```
-Xplugin=<SPIKE>/c-plugin/m2local/spike/spec/spec-plugin/0.1.0/spec-plugin-0.1.0.jar
<CACHE>/.m2.cache/io/ksmt/ksmt-core/0.6.7/ksmt-core-0.6.7.jar
<CACHE>/.m2.cache/io/ksmt/ksmt-z3/0.6.7/ksmt-z3-0.6.7.jar
<CACHE>/.m2.cache/org/jetbrains/kotlin/kotlin-stdlib/2.5.0/kotlin-stdlib-2.5.0.jar
<CACHE>/.m2.cache/it/unimi/dsi/fastutil-core/8.5.11/fastutil-core-8.5.11.jar
<CACHE>/.m2.cache/org/jetbrains/kotlin/kotlin-stdlib-jdk8/1.8.0/kotlin-stdlib-jdk8-1.8.0.jar
<CACHE>/.m2.cache/io/ksmt/ksmt-z3-native-linux-x64/0.6.7/ksmt-z3-native-linux-x64-0.6.7.jar
<CACHE>/.m2.cache/io/ksmt/ksmt-z3-native-mac-arm/0.6.7/ksmt-z3-native-mac-arm-0.6.7.jar
<CACHE>/.m2.cache/io/ksmt/ksmt-z3-native-mac-x64/0.6.7/ksmt-z3-native-mac-x64-0.6.7.jar
<CACHE>/.m2.cache/io/ksmt/ksmt-z3-native-windows-x64/0.6.7/ksmt-z3-native-windows-x64-0.6.7.jar
<CACHE>/.m2.cache/io/ksmt/ksmt-z3-core/0.6.7/ksmt-z3-core-0.6.7.jar
<CACHE>/.m2.cache/org/jetbrains/annotations/13.0/annotations-13.0.jar
<CACHE>/.m2.cache/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/0.3.5/kotlinx-collections-immutable-jvm-0.3.5.jar
<CACHE>/.m2.cache/org/jetbrains/kotlin/kotlin-stdlib-jdk7/1.8.0/kotlin-stdlib-jdk7-1.8.0.jar
-P plugin:spike.spec:mode=keep
   plugin:spike.spec:verify=true
   plugin:spike.spec:echo=false
```

So the toolchain resolves the plugin and its transitive runtime dependencies (the solver
included) onto the plugin classpath and turns the `options:` map into `-P plugin:<id>:<key>=<value>`.

### Plugin source, part 1: registration, options, diagnostics, minimum-goal checker

`plugin/src/SpecPlugin.kt`:

```kotlin
package specplugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactoryToRendererMap
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.error1
import org.jetbrains.kotlin.diagnostics.rendering.BaseDiagnosticRendererFactory
import org.jetbrains.kotlin.diagnostics.rendering.CommonRenderers
import org.jetbrains.kotlin.diagnostics.reportOn
import org.jetbrains.kotlin.diagnostics.warning1
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.DeclarationCheckers
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirDeclarationChecker
import org.jetbrains.kotlin.fir.analysis.checkers.expression.ExpressionCheckers
import org.jetbrains.kotlin.fir.analysis.checkers.expression.FirFunctionCallChecker
import org.jetbrains.kotlin.fir.analysis.extensions.FirAdditionalCheckersExtension
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.expressions.FirAnonymousFunctionExpression
import org.jetbrains.kotlin.fir.expressions.FirFunctionCall
import org.jetbrains.kotlin.fir.expressions.arguments
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter
import org.jetbrains.kotlin.fir.references.toResolvedCallableSymbol
import org.jetbrains.kotlin.fir.renderer.FirRenderer
import org.jetbrains.kotlin.text

const val PLUGIN_ID = "spike.spec"

/** Plugin options, filled from `-P plugin:spike.spec:<name>=<value>`. */
data class SpecOptions(
    val mode: String = "keep",      // keep | strip | debug : what the IR extension does with the spec calls
    val verify: Boolean = false,    // run the SMT check in the FIR checker
    val strict: Boolean = false,    // report counterexamples as errors instead of warnings
    val echo: Boolean = true,       // minimum goal: echo every spec call as a warning
)

val OPTIONS = CompilerConfigurationKey<Map<String, String>>("spec plugin options")

class SpecCommandLineProcessor : CommandLineProcessor {
    override val pluginId = PLUGIN_ID
    override val pluginOptions = listOf("mode" to "<keep|strip|debug>", "verify" to "<true|false>", "strict" to "<true|false>", "echo" to "<true|false>")
        .map { (name, values) -> CliOption(name, values, "spec plugin option $name", required = false) }

    override fun processOption(option: AbstractCliOption, value: String, configuration: CompilerConfiguration) {
        configuration.put(OPTIONS, (configuration.get(OPTIONS) ?: emptyMap()) + (option.optionName to value))
    }
}

class SpecPluginRegistrar : CompilerPluginRegistrar() {
    override val pluginId = PLUGIN_ID
    override val supportsK2 = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        val raw = configuration.get(OPTIONS) ?: emptyMap()
        val options = SpecOptions(
            mode = raw["mode"] ?: "keep",
            verify = raw["verify"] == "true",
            strict = raw["strict"] == "true",
            echo = raw["echo"] != "false",
        )
        FirExtensionRegistrarAdapter.registerExtension(SpecFirRegistrar(options))
        IrGenerationExtension.registerExtension(SpecIrExtension(options))
    }
}

class SpecFirRegistrar(private val options: SpecOptions) : FirExtensionRegistrar() {
    override fun ExtensionRegistrarContext.configurePlugin() {
        +{ session: FirSession -> SpecCheckers(session, options) }
        registerDiagnosticContainers(SpecDiagnostics)
    }
}

object SpecDiagnostics : KtDiagnosticsContainer() {
    val SPEC_FOUND by warning1<PsiElement, String>()
    val SPEC_VERIFIED by warning1<PsiElement, String>()
    val SPEC_COUNTEREXAMPLE by warning1<PsiElement, String>()
    val SPEC_COUNTEREXAMPLE_ERROR by error1<PsiElement, String>()
    val SPEC_UNSUPPORTED by warning1<PsiElement, String>()

    override fun getRendererFactory(): BaseDiagnosticRendererFactory = Renderers

    object Renderers : BaseDiagnosticRendererFactory() {
        override val MAP by KtDiagnosticFactoryToRendererMap("Spec") { map ->
            map.put(SPEC_FOUND, "{0}", CommonRenderers.STRING)
            map.put(SPEC_VERIFIED, "verified: {0}", CommonRenderers.STRING)
            map.put(SPEC_COUNTEREXAMPLE, "counterexample: {0}", CommonRenderers.STRING)
            map.put(SPEC_COUNTEREXAMPLE_ERROR, "counterexample: {0}", CommonRenderers.STRING)
            map.put(SPEC_UNSUPPORTED, "not verified, unsupported construct: {0}", CommonRenderers.STRING)
        }
    }
}

class SpecCheckers(session: FirSession, options: SpecOptions) : FirAdditionalCheckersExtension(session) {
    override val expressionCheckers = object : ExpressionCheckers() {
        override val functionCallCheckers: Set<FirFunctionCallChecker> =
            if (options.echo) setOf(SpecCallChecker) else emptySet()
    }
    override val declarationCheckers = object : DeclarationCheckers() {
        override val namedFunctionCheckers: Set<FirDeclarationChecker<FirNamedFunction>> =
            if (options.verify) setOf(SpecVerifyingChecker(options)) else emptySet()
    }
}

/** "requires" or "ensures" if this is a call of `spec.requires` / `spec.ensures`, else null. */
fun specKind(call: FirFunctionCall): String? {
    val id = call.calleeReference.toResolvedCallableSymbol()?.callableId ?: return null
    return id.callableName.asString().takeIf { id.packageName.asString() == "spec" && id.className == null && it in setOf("requires", "ensures") }
}

/** Minimum goal: find `spec.requires { }` / `spec.ensures { }` calls and report what the plugin can see. */
object SpecCallChecker : FirFunctionCallChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: FirFunctionCall) {
        val kind = specKind(expression) ?: return
        val lambda = expression.arguments.singleOrNull() as? FirAnonymousFunctionExpression ?: return
        val message = buildString {
            append("spec call '").append(kind).append("' in ").append(context.containingDeclarations.lastOrNull())
            append(" | source text: ").append(lambda.source?.text)
            append(" | FIR: ").append(FirRenderer().renderElementAsString(lambda.anonymousFunction).replace(Regex("\\s+"), " "))
        }
        reporter.reportOn(expression.source, SpecDiagnostics.SPEC_FOUND, message)
    }
}
```

### Minimum goal: evidence

`consumer/module.yaml` with `echo: true`, `verify: false` (output of `./kotlin build -m consumer`,
file `c-plugin/evidence/1-echo.txt`; shown: the two calls in `abs`, and of the other ten
warnings the two for `sumTo`, without the source-frame lines):

```
    ╭─ WARNING: spec call 'requires' in FirNamedFunctionSymbol /abs | source text: { x > Int.MIN_VALUE } | FIR: requires@fun <anonymous>(): R|kotlin/Boolean| <inline=Inline, kind=UNKNOWN> { ^ CMP(>, R|<local>/x|.R|kotlin/Int.compareTo|(Q|kotlin/Int|.R|kotlin/Int.Companion.MIN_VALUE|)) }
    │ → consumer/src/main.kt:5:5 (consumer)
    │
  5 │     requires { x > Int.MIN_VALUE }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ WARNING: spec call 'ensures' in FirNamedFunctionSymbol /abs | source text: { it >= 0 } | FIR: ensures@fun <anonymous>(it: R|kotlin/Int|): R|kotlin/Boolean| <inline=Inline, kind=UNKNOWN> { ^ CMP(>=, R|<local>/it|.R|kotlin/Int.compareTo|(Int(0))) }
    │ → consumer/src/main.kt:6:5 (consumer)
    │
  6 │     ensures<Int> { it >= 0 }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
WARNING: spec call 'requires' in FirNamedFunctionSymbol /sumTo | source text: { n >= 0 } | FIR: requires@fun <anonymous>(): R|kotlin/Boolean| <inline=Inline, kind=UNKNOWN> { ^ CMP(>=, R|<local>/n|.R|kotlin/Int.compareTo|(Int(0))) }
WARNING: spec call 'ensures' in FirNamedFunctionSymbol /sumTo | source text: { it == n * (n + 1) / 2 } | FIR: ensures@fun <anonymous>(it: R|kotlin/Int|): R|kotlin/Boolean| <inline=Inline, kind=UNKNOWN> { ^ ==(R|<local>/it|, R|<local>/n|.R|kotlin/Int.times|(R|<local>/n|.R|kotlin/Int.plus|(Int(1))).R|kotlin/Int.div|(Int(2))) }
✓ Compilation successful for 'consumer' [jvm]
Build successful
exit code of ./kotlin build: 0
```

What this shows about the information available to a checker: the call is resolved (the checker
matches the callee by package and name, not by text), the lambda's source text is available
through `KtSourceElement.text`, and the FIR of the predicate is fully resolved and typed:
operators are already calls of `kotlin/Int.compareTo`, `kotlin/Int.times`, `kotlin/Int.div`,
locals and the implicit `it` are symbols, literals carry their type. The checker also sees the
enclosing declaration (`context.containingDeclarations`).

### Stretch goal 1: SMT check inside the compiler

`plugin/src/SpecVerifier.kt`:

```kotlin
package specplugin

import io.ksmt.KContext
import io.ksmt.expr.KBitVec32Value
import io.ksmt.expr.KExpr
import io.ksmt.solver.KSolverStatus
import io.ksmt.solver.z3.KZ3Solver
import io.ksmt.sort.KBoolSort
import io.ksmt.sort.KBv32Sort
import org.jetbrains.kotlin.contracts.description.LogicOperationKind
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.reportOn
import org.jetbrains.kotlin.fir.FirElement
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirDeclarationChecker
import org.jetbrains.kotlin.fir.declarations.FirAnonymousFunction
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.expressions.FirAnonymousFunctionExpression
import org.jetbrains.kotlin.fir.expressions.FirBlock
import org.jetbrains.kotlin.fir.expressions.FirBooleanOperatorExpression
import org.jetbrains.kotlin.fir.expressions.FirComparisonExpression
import org.jetbrains.kotlin.fir.expressions.FirEqualityOperatorCall
import org.jetbrains.kotlin.fir.expressions.FirFunctionCall
import org.jetbrains.kotlin.fir.expressions.FirLiteralExpression
import org.jetbrains.kotlin.fir.expressions.FirOperation
import org.jetbrains.kotlin.fir.expressions.FirPropertyAccessExpression
import org.jetbrains.kotlin.fir.expressions.FirReturnExpression
import org.jetbrains.kotlin.fir.expressions.FirSmartCastExpression
import org.jetbrains.kotlin.fir.expressions.FirWhenExpression
import org.jetbrains.kotlin.fir.expressions.arguments
import org.jetbrains.kotlin.fir.expressions.impl.FirElseIfTrueCondition
import org.jetbrains.kotlin.fir.references.toResolvedCallableSymbol
import org.jetbrains.kotlin.fir.symbols.FirBasedSymbol
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.isInt
import org.jetbrains.kotlin.types.ConstantValueKind
import kotlin.time.Duration.Companion.seconds

class Unsupported(val element: FirElement, message: String) : Exception(message)

/** One KContext per plugin classloader; remembers how long the first solver (native library load) took. */
object SmtRuntime {
    var startupMs = -1.0
    val ctx: KContext by lazy {
        val start = System.nanoTime()
        KContext().also { KZ3Solver(it).close(); startupMs = (System.nanoTime() - start) / 1e6 }
    }
}

/**
 * Translates the toy fragment to SMT with Kotlin's real Int semantics (32-bit two's complement bit-vectors):
 * Int parameters and literals, unary minus, + - *, comparisons, == !=, && || !, if/else expressions.
 */
class FirToSmt(private val ctx: KContext) {
    val env = HashMap<FirBasedSymbol<*>, KExpr<KBv32Sort>>()

    private fun single(block: FirBlock): FirElement =
        block.statements.singleOrNull() ?: throw Unsupported(block, "block with ${block.statements.size} statements")

    private fun receiver(call: FirFunctionCall): FirElement =
        call.dispatchReceiver ?: call.explicitReceiver ?: throw Unsupported(call, "call without receiver")

    fun int(e: FirElement): KExpr<KBv32Sort> = with(ctx) {
        when (e) {
            is FirSmartCastExpression -> int(e.originalExpression)
            is FirBlock -> int(single(e))
            is FirReturnExpression -> int(e.result)
            is FirLiteralExpression ->
                if (e.kind == ConstantValueKind.Int) mkBv((e.value as Long).toInt()) else throw Unsupported(e, "literal of kind ${e.kind}")
            is FirWhenExpression ->
                if (e.subjectVariable == null) ifChain(e, 0) else throw Unsupported(e, "when with subject")
            is FirFunctionCall -> when (val id = e.calleeReference.toResolvedCallableSymbol()?.callableId?.toString()) {
                "kotlin/Int.unaryMinus" -> mkBvNegationExpr(int(receiver(e)))
                "kotlin/Int.plus" -> mkBvAddExpr(int(receiver(e)), int(e.arguments[0]))
                "kotlin/Int.minus" -> mkBvSubExpr(int(receiver(e)), int(e.arguments[0]))
                "kotlin/Int.times" -> mkBvMulExpr(int(receiver(e)), int(e.arguments[0]))
                else -> throw Unsupported(e, "call of $id")
            }
            is FirPropertyAccessExpression -> {
                val symbol = e.calleeReference.toResolvedCallableSymbol() ?: throw Unsupported(e, "unresolved reference")
                env[symbol] ?: when (val id = symbol.callableId?.toString()) {
                    "kotlin/Int.Companion.MIN_VALUE" -> mkBv(Int.MIN_VALUE)
                    "kotlin/Int.Companion.MAX_VALUE" -> mkBv(Int.MAX_VALUE)
                    else -> throw Unsupported(e, "reference to $id")
                }
            }
            else -> throw Unsupported(e, "${e::class.simpleName} as Int expression")
        }
    }

    private fun ifChain(w: FirWhenExpression, i: Int): KExpr<KBv32Sort> {
        val branch = w.branches.getOrNull(i) ?: throw Unsupported(w, "if without else")
        return if (branch.condition is FirElseIfTrueCondition) int(branch.result)
        else ctx.mkIte(bool(branch.condition), int(branch.result), ifChain(w, i + 1))
    }

    fun bool(e: FirElement): KExpr<KBoolSort> = with(ctx) {
        when (e) {
            is FirSmartCastExpression -> bool(e.originalExpression)
            is FirBlock -> bool(single(e))
            is FirReturnExpression -> bool(e.result)
            is FirLiteralExpression -> (e.value as? Boolean)?.expr ?: throw Unsupported(e, "literal of kind ${e.kind}")
            is FirComparisonExpression -> {
                val left = int(receiver(e.compareToCall))
                val right = int(e.compareToCall.arguments[0])
                when (e.operation) {
                    FirOperation.LT -> mkBvSignedLessExpr(left, right)
                    FirOperation.LT_EQ -> mkBvSignedLessOrEqualExpr(left, right)
                    FirOperation.GT -> mkBvSignedGreaterExpr(left, right)
                    FirOperation.GT_EQ -> mkBvSignedGreaterOrEqualExpr(left, right)
                    else -> throw Unsupported(e, "comparison ${e.operation}")
                }
            }
            is FirEqualityOperatorCall -> {
                val equal = int(e.arguments[0]) eq int(e.arguments[1])
                when (e.operation) {
                    FirOperation.EQ -> equal
                    FirOperation.NOT_EQ -> !equal
                    else -> throw Unsupported(e, "operator ${e.operation}")
                }
            }
            is FirBooleanOperatorExpression ->
                if (e.kind == LogicOperationKind.AND) bool(e.leftOperand) and bool(e.rightOperand)
                else bool(e.leftOperand) or bool(e.rightOperand)
            is FirFunctionCall -> when (val id = e.calleeReference.toResolvedCallableSymbol()?.callableId?.toString()) {
                "kotlin/Boolean.not" -> !bool(receiver(e))
                else -> throw Unsupported(e, "call of $id")
            }
            else -> throw Unsupported(e, "${e::class.simpleName} as Boolean expression")
        }
    }
}

/**
 * Stretch goal 1: for functions of the shape
 * `fun f(x: Int, ...): Int { requires { .. }*  ensures<Int> { .. }*  return <expr> }`
 * build the verification condition `pre ==> post[it := <expr>]` and ask Z3 whether its negation is satisfiable.
 */
class SpecVerifyingChecker(private val options: SpecOptions) : FirDeclarationChecker<FirNamedFunction>(MppCheckerKind.Common) {
    private fun lambdaOf(call: FirFunctionCall): FirAnonymousFunction =
        (call.arguments.singleOrNull() as? FirAnonymousFunctionExpression)?.anonymousFunction
            ?: throw Unsupported(call, "spec argument is not a lambda literal")

    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: FirNamedFunction) {
        val statements = declaration.body?.statements ?: return
        val specs = statements.filterIsInstance<FirFunctionCall>().filter { specKind(it) != null }
        if (specs.isEmpty()) return
        val anchor = specs.last().source
        try {
            val start = System.nanoTime()
            val ctx = SmtRuntime.ctx
            val afterStartup = System.nanoTime()
            val smt = FirToSmt(ctx)
            for (parameter in declaration.valueParameters) {
                if (!parameter.returnTypeRef.coneType.isInt) throw Unsupported(parameter, "parameter '${parameter.name}' is not an Int")
                smt.env[parameter.symbol] = ctx.mkConst(parameter.name.asString(), ctx.bv32Sort)
            }
            if (!declaration.returnTypeRef.coneType.isInt) throw Unsupported(declaration, "return type is not Int")
            val code = statements.filter { it !in specs }
            val result = smt.int(code.singleOrNull() as? FirReturnExpression ?: throw Unsupported(declaration, "body is not a single return statement"))
            val pre = specs.filter { specKind(it) == "requires" }.map { smt.bool(lambdaOf(it).body ?: throw Unsupported(it, "no body")) }
            val post = specs.filter { specKind(it) == "ensures" }.map { call ->
                val lambda = lambdaOf(call)
                smt.env[lambda.valueParameters.single().symbol] = result // `it` (or the named parameter) is the result
                smt.bool(lambda.body ?: throw Unsupported(call, "no body"))
            }
            val translated = System.nanoTime()
            KZ3Solver(ctx).use { solver ->
                pre.forEach { solver.assert(it) }
                solver.assert(ctx.mkNot(ctx.mkAnd(post)))
                val status = solver.check(timeout = 10.seconds)
                val solved = System.nanoTime()
                val timing = "[first solver start-up %.0f ms (once per plugin classloader @%x, %s), FIR->SMT %.1f ms, Z3 %.1f ms]".format(
                    SmtRuntime.startupMs, System.identityHashCode(SmtRuntime::class.java.classLoader),
                    if (afterStartup - start > 1_000_000) "paid by this function" else "already paid",
                    (translated - afterStartup) / 1e6, (solved - translated) / 1e6,
                )
                val what = "'${declaration.name}': ${post.size} postcondition(s) under ${pre.size} precondition(s), Int = 32-bit bit-vector"
                when (status) {
                    KSolverStatus.UNSAT -> reporter.reportOn(anchor, SpecDiagnostics.SPEC_VERIFIED, "$what $timing")
                    KSolverStatus.SAT -> {
                        val model = solver.model()
                        val inputs = declaration.valueParameters.joinToString { p ->
                            "${p.name} = ${(model.eval(smt.env.getValue(p.symbol), true) as KBitVec32Value).intValue}"
                        }
                        val output = (model.eval(result, true) as KBitVec32Value).intValue
                        val factory = if (options.strict) SpecDiagnostics.SPEC_COUNTEREXAMPLE_ERROR else SpecDiagnostics.SPEC_COUNTEREXAMPLE
                        reporter.reportOn(anchor, factory, "$inputs (result = $output) violates $what $timing")
                    }
                    KSolverStatus.UNKNOWN -> reporter.reportOn(anchor, SpecDiagnostics.SPEC_UNSUPPORTED, "solver answered unknown (${solver.reasonOfUnknown()})")
                }
            }
        } catch (e: Unsupported) {
            reporter.reportOn(e.element.source ?: anchor, SpecDiagnostics.SPEC_UNSUPPORTED, e.message ?: "?")
        }
    }
}
```

What it covers: functions whose parameters and return type are `Int` and whose body, apart from
the spec calls, is a single `return <expression>`; expressions built from parameters, `Int`
literals, `Int.MIN_VALUE` / `Int.MAX_VALUE`, unary minus, `+ - *`, comparisons, `== !=`,
`&& || !` and `if / else`. `Int` is modelled as a 32-bit bit-vector, so the answers respect
overflow. Everything else is reported as "not verified, unsupported construct" at the offending
element: no local variables, no assignments, no loops, no calls of other functions (not even of
functions that have specs), no other types.

Output with `verify: true`, `echo: false` (`c-plugin/evidence/2-verify.txt`, complete):

```
    ╭─ WARNING: not verified, unsupported construct: call of /abs
    │ → consumer/src/caller.kt:6:12 (consumer)
    │
  6 │     return abs(a - b)
    │            ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ WARNING: verified: 'abs': 1 postcondition(s) under 1 precondition(s), Int = 32-bit bit-vector [first solver start-up 1243 ms (once per plugin classloader @67ae3f5f, already paid), FIR->SMT 6.2 ms, Z3 12.7 ms]
    │ → consumer/src/main.kt:6:5 (consumer)
    │
  6 │     ensures<Int> { it >= 0 }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ WARNING: counterexample: x = -2147483648 (result = -2147483648) violates 'absNoPrecondition': 1 postcondition(s) under 0 precondition(s), Int = 32-bit bit-vector [first solver start-up 1243 ms (once per plugin classloader @67ae3f5f, already paid), FIR->SMT 0.1 ms, Z3 3.9 ms]
    │ → consumer/src/main.kt:12:5 (consumer)
    │
 12 │     ensures<Int> { it >= 0 }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ WARNING: counterexample: x = -1073741824 (result = -1073741824) violates 'absWrong': 1 postcondition(s) under 1 precondition(s), Int = 32-bit bit-vector [first solver start-up 1243 ms (once per plugin classloader @67ae3f5f, already paid), FIR->SMT 0.1 ms, Z3 1.1 ms]
    │ → consumer/src/more.kt:7:5 (consumer)
    │
  7 │     ensures<Int> { it >= 0 }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ WARNING: verified: 'max': 2 postcondition(s) under 0 precondition(s), Int = 32-bit bit-vector [first solver start-up 1243 ms (once per plugin classloader @67ae3f5f, already paid), FIR->SMT 0.4 ms, Z3 5.8 ms]
    │ → consumer/src/more.kt:14:5 (consumer)
    │
 14 │     ensures<Int> { it == a || it == b }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ WARNING: counterexample: x = 2147483647 (result = -2147483648) violates 'inc': 1 postcondition(s) under 0 precondition(s), Int = 32-bit bit-vector [first solver start-up 1243 ms (once per plugin classloader @67ae3f5f, already paid), FIR->SMT 0.1 ms, Z3 1.4 ms]
    │ → consumer/src/more.kt:20:5 (consumer)
    │
 20 │     ensures<Int> { it > x }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ WARNING: not verified, unsupported construct: body is not a single return statement
    │ → consumer/src/more.kt:25:1 (consumer)
    │
    │ ⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄⌄
 25 │ fun sumTo(n: Int): Int {
 26 │     requires { n >= 0 }
 27 │     ensures<Int> { it == n * (n + 1) / 2 }
 28 │     var i = 0
 29 │     var s = 0
 30 │     while (i < n) { i++; s += i }
 31 │     return s
 32 │ }
    │ ⌃
    ╰─
✓ Compilation successful for 'consumer' [jvm]
Build successful
exit code of ./kotlin build: 0
```

With `strict: true` in addition (`c-plugin/evidence/3-strict.txt`, complete):

```
    ╭─ ERROR: counterexample: x = -2147483648 (result = -2147483648) violates 'absNoPrecondition': 1 postcondition(s) under 0 precondition(s), Int = 32-bit bit-vector [first solver start-up 1177 ms (once per plugin classloader @4691d50d, already paid), FIR->SMT 0.1 ms, Z3 3.8 ms]
    │ → consumer/src/main.kt:12:5 (consumer)
    │
 12 │     ensures<Int> { it >= 0 }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ ERROR: counterexample: x = -1073741824 (result = -1073741824) violates 'absWrong': 1 postcondition(s) under 1 precondition(s), Int = 32-bit bit-vector [first solver start-up 1177 ms (once per plugin classloader @4691d50d, already paid), FIR->SMT 0.1 ms, Z3 1.2 ms]
    │ → consumer/src/more.kt:7:5 (consumer)
    │
  7 │     ensures<Int> { it >= 0 }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─
    ╭─ ERROR: counterexample: x = 2147483647 (result = -2147483648) violates 'inc': 1 postcondition(s) under 0 precondition(s), Int = 32-bit bit-vector [first solver start-up 1177 ms (once per plugin classloader @4691d50d, already paid), FIR->SMT 0.2 ms, Z3 1.3 ms]
    │ → consumer/src/more.kt:20:5 (consumer)
    │
 20 │     ensures<Int> { it > x }
    │     ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─

ERROR: Task ':consumer:compileJvm' failed: Kotlin compilation failed with 3 errors (see above)
exit code of ./kotlin build: 1
```

Observations:

- `abs` with its precondition is verified; `absNoPrecondition` yields the counterexample
  `x = -2147483648`, the same value Z3 returned in experiment B; the wrong body in `absWrong` and
  the overflow in `inc` are found; `max` with two postconditions is verified.
- In strict mode the build fails with exit code 1. The warnings ("verified", "unsupported") are
  no longer printed once there is an error.
- The counterexample is positioned at the last spec call of the function, an unsupported
  construct at the construct itself.
- Time inside the compiler, per function: FIR to SMT 0.1 to 0.4 ms (6 to 16 ms for the first
  function, which pays for class loading), Z3 1.1 to 17 ms. The solver start-up is the dominating
  cost: 1.1 to 1.7 s, once per plugin classloader (see "Solver inside the compiler").

### Stretch goal 2: removing or rewriting the spec calls in IR

`plugin/src/SpecIr.kt`:

```kotlin
package specplugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.backend.common.lower.irNot
import org.jetbrains.kotlin.backend.common.lower.irThrow
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irIfThen
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irTemporary
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.patchDeclarationParents
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import java.io.File

/**
 * Stretch goal 2.
 * mode=strip: delete the `spec.requires { }` / `spec.ensures { }` calls from the IR (nothing reaches the back end).
 * mode=debug: `requires { p }`  becomes `if (!p) throw IllegalArgumentException("Precondition failed: ...")`,
 *             `ensures<T> { q }` wraps every `return e` of the function:
 *             `return { val result = e; if (!q[it := result]) throw IllegalStateException("Postcondition failed: ..."); result }`.
 */
class SpecIrExtension(private val options: SpecOptions) : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        if (options.mode == "keep") return
        for (file in moduleFragment.files) file.transformChildrenVoid(SpecTransformer(file, pluginContext, debug = options.mode == "debug"))
    }
}

private fun specKind(call: IrCall): String? =
    when (call.symbol.owner.kotlinFqName.asString()) {
        "spec.requires" -> "requires"
        "spec.ensures" -> "ensures"
        else -> null
    }

private class SpecTransformer(val file: IrFile, val context: IrPluginContext, val debug: Boolean) : IrElementTransformerVoid() {
    private val sourceText by lazy { runCatching { File(file.fileEntry.name).readText() }.getOrNull() }

    private fun describe(call: IrCall): String {
        val lambda = call.arguments[0]!!
        val text = sourceText?.substring(lambda.startOffset, lambda.endOffset) ?: "<predicate>"
        return "$text (${File(file.fileEntry.name).name}:${file.fileEntry.getLineNumber(call.startOffset) + 1})"
    }

    private fun exceptionConstructor(className: String): IrConstructorSymbol =
        context.finderForSource(file).findConstructors(ClassId.topLevel(FqName(className))).single { constructor ->
            val parameters = constructor.owner.parameters.filter { it.kind == IrParameterKind.Regular }
            parameters.size == 1 && parameters[0].type.classOrNull == context.irBuiltIns.stringClass
        }

    /** The lambda passed to a spec call and the expression it returns (single-expression lambdas only). */
    private fun predicate(call: IrCall): Pair<IrSimpleFunction, IrExpression> {
        val lambda = (call.arguments[0] as IrFunctionExpression).function
        val single = (lambda.body as IrBlockBody).statements.singleOrNull() as? IrReturn
            ?: error("spec plugin toy: only single-expression predicates are supported in debug mode")
        return lambda to single.value
    }

    private fun IrBuilderWithScope.failUnless(condition: IrExpression, exception: String, message: String): IrExpression =
        irIfThen(
            context.irBuiltIns.unitType,
            irNot(condition),
            irThrow(irCall(exceptionConstructor(exception)).apply { arguments[0] = irString(message) }),
        )

    override fun visitFunction(declaration: IrFunction): IrStatement {
        declaration.transformChildrenVoid(this) // nested functions and lambdas first
        val body = declaration.body as? IrBlockBody ?: return declaration
        val specCalls = body.statements.filterIsInstance<IrCall>().filter { specKind(it) != null }
        if (specCalls.isEmpty()) return declaration
        body.statements.removeAll(specCalls)
        if (!debug) return declaration

        val ensures = specCalls.filter { specKind(it) == "ensures" }
        if (ensures.isNotEmpty()) {
            body.transformChildrenVoid(object : IrElementTransformerVoid() {
                override fun visitReturn(expression: IrReturn): IrExpression {
                    expression.transformChildrenVoid(this)
                    if (expression.returnTargetSymbol != declaration.symbol) return expression
                    val builder = DeclarationIrBuilder(context, declaration.symbol, expression.startOffset, expression.endOffset)
                    expression.value = builder.irBlock(resultType = expression.value.type) {
                        val result = irTemporary(expression.value, nameHint = "result")
                        for (call in ensures) {
                            val (lambda, value) = predicate(call)
                            val parameter = lambda.parameters.single()
                            val condition = value.deepCopyWithSymbols(declaration).transform(object : IrElementTransformerVoid() {
                                override fun visitGetValue(expression: IrGetValue): IrExpression =
                                    if (expression.symbol == parameter.symbol) irGet(result) else expression
                            }, null)
                            +failUnless(condition, "java.lang.IllegalStateException", "Postcondition failed: ${describe(call)}")
                        }
                        +irGet(result)
                    }
                    return expression
                }
            })
        }
        val checks = specCalls.filter { specKind(it) == "requires" }.map { call ->
            val condition = predicate(call).second.patchDeclarationParents(declaration)
            DeclarationIrBuilder(context, declaration.symbol, call.startOffset, call.endOffset)
                .failUnless(condition, "java.lang.IllegalArgumentException", "Precondition failed: ${describe(call)}")
        }
        body.statements.addAll(0, checks)
        return declaration
    }
}
```

`mode: keep` (the IR extension does nothing; this is the residue from experiment A;
`c-plugin/evidence/4-keep.txt`):

```
--- mode=keep: javap -c -p -l MainKt.class (function abs)
  public static final int abs(int);
    Code:
         0: iconst_0
         1: istore_1
         2: nop
         3: iconst_0
         4: istore_1
         5: nop
         6: iload_0
         7: ifge          15
        10: iload_0
        11: ineg
        12: goto          16
        15: iload_0
        16: ireturn
      LineNumberTable:
        line 5: 0
        line 24: 2
        line 6: 3
        line 25: 5
        line 7: 6
      LocalVariableTable:
        Start  Length  Slot  Name   Signature
            2       1     1 $i$f$requires   I
            5       1     1 $i$f$ensures   I
            0      17     0     x   I
```

`mode: strip` (`c-plugin/evidence/5-strip.txt`):

```
--- mode=strip: javap -c -p -l MainKt.class (function abs)
  public static final int abs(int);
    Code:
         0: iload_0
         1: ifge          9
         4: iload_0
         5: ineg
         6: goto          10
         9: iload_0
        10: ireturn
      LineNumberTable:
        line 7: 0
      LocalVariableTable:
        Start  Length  Slot  Name   Signature
            0      11     0     x   I

--- mode=strip: javap -c -p MainKt.class (function absPlain)
  public static final int absPlain(int);
    Code:
         0: iload_0
         1: ifge          9
         4: iload_0
         5: ineg
         6: goto          10
         9: iload_0
        10: ireturn

--- mode=strip: javap -v -p MainKt.class | grep -c -i -E 'spec|SMAP|SourceDebugExtension|requires|ensures'
0
--- mode=strip: java -cp <consumer classes>:kotlin-stdlib-2.5.0.jar MainKt -2147483648   (spec library not on the classpath)
abs(-5) = 5, absPlain(-5) = 5
abs(-2147483648) = -2147483648
absNoPrecondition(Int.MIN_VALUE) = -2147483648
```

`abs` now has the same 11 bytes as `absPlain`, one line-number entry, one local; the class file
no longer mentions the spec library in any form, and the program runs without the spec library
on the classpath. The spec library is then a compile-time-only dependency.

`mode: debug` (`c-plugin/evidence/6-debug.txt`):

```
--- mode=debug: javap -c -p -l MainKt.class (function abs)
  public static final int abs(int);
    Code:
         0: iload_0
         1: ldc           #7                  // int -2147483648
         3: if_icmpgt     16
         6: new           #9                  // class java/lang/IllegalArgumentException
         9: dup
        10: ldc           #11                 // String Precondition failed: { x > Int.MIN_VALUE } (main.kt:5)
        12: invokespecial #15                 // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
        15: athrow
        16: iload_0
        17: ifge          25
        20: iload_0
        21: ineg
        22: goto          26
        25: iload_0
        26: istore_1
        27: iload_1
        28: nop
        29: ifge          42
        32: new           #17                 // class java/lang/IllegalStateException
        35: dup
        36: ldc           #19                 // String Postcondition failed: { it >= 0 } (main.kt:6)
        38: invokespecial #20                 // Method java/lang/IllegalStateException."<init>":(Ljava/lang/String;)V
        41: athrow
        42: iload_1
        43: ireturn
      LineNumberTable:
        line 5: 0
        line 7: 16
        line 6: 27
        line 7: 27
        line 6: 28
        line 7: 29
        line 6: 29
        line 7: 32
      LocalVariableTable:
        Start  Length  Slot  Name   Signature
            0      44     0     x   I

--- mode=debug: java -cp <consumer classes>:kotlin-stdlib-2.5.0.jar MainKt 7
abs(-5) = 5, absPlain(-5) = 5
abs(7) = 7
Exception in thread "main" java.lang.IllegalStateException: Postcondition failed: { it >= 0 } (main.kt:12)
	at MainKt.absNoPrecondition(main.kt:13)
	at MainKt.main(main.kt:21)
--- mode=debug: java -cp <consumer classes>:kotlin-stdlib-2.5.0.jar MainKt -2147483648
abs(-5) = 5, absPlain(-5) = 5
Exception in thread "main" java.lang.IllegalArgumentException: Precondition failed: { x > Int.MIN_VALUE } (main.kt:5)
	at MainKt.abs(main.kt:5)
	at MainKt.main(main.kt:20)
```

The precondition became `if (!(x > Int.MIN_VALUE)) throw IllegalArgumentException(...)` at the
top, the postcondition a check on a temporary holding the return value. Both runs behave as the
solver predicted at compile time: `absNoPrecondition(Int.MIN_VALUE)` fails its postcondition, and
`abs(Int.MIN_VALUE)` is rejected by its precondition. The message text is taken from the source
file by offsets.

That the three modes produce three different class files from the same sources also shows that
the option values from `module.yaml` reach the plugin.

Limits of this IR extension (it is a demonstration, not a design): only spec calls that are
direct statements of a function body are handled; `debug` supports single-expression predicates
only and was exercised with functions that have exactly one `return`; the predicate is copied
into every `return` of the function.

### Kotlin Toolchain 0.15.0: what it can and cannot do

| Need | Result | Evidence |
|---|---|---|
| Build the plugin module against the compiler | Works | Plain `jvm/lib` module with `- org.jetbrains.kotlin:kotlin-compiler-embeddable:2.5.0: compile-only`, two `optIns`, service files under `resources/`. Context parameters in the checker signatures compile without an extra flag. |
| Apply a plugin that is a module of the same project | Does not work | `dependency: //plugin` and `dependency: ../build/tasks/_plugin_jarJvm/plugin-jvm.jar` are both rejected, see below. |
| Apply a plugin by Maven coordinates | Works | `settings.kotlin.compilerPlugins` with `id`, `dependency`, `options`. Transitive dependencies of the plugin are resolved onto `-Xplugin` (list above). |
| A local repository to resolve it from | Only "Maven Local" | `repositories: - mavenLocal` works. A `file://` URL is skipped with `WARN Non-https repositories are not supported, skipping url: file:///...`. |
| Publish the plugin locally | Works, to Maven Local only | `settings.publishing` plus `repositories: - url: mavenLocal` / `publish: true`, then `./kotlin publish mavenLocal -m plugin`. Publishing to a `file://` repository fails: `Cannot access file:///... with type default using the available connector factories: BasicRepositoryConnectorFactory`. Maven Local can be redirected with `KOTLIN_CLI_JAVA_OPTIONS=-Dmaven.repo.local=<dir>` (checked: nothing appeared under `~/.m2/repository/spike`). |
| Pass plugin options | Works | `options:` map becomes `-P plugin:spike.spec:<key>=<value>`; the values arrive (`strict`, `mode`, `verify`, `echo` all change the plugin's behaviour). |
| Raw compiler arguments instead | Works, with three catches | `freeCompilerArgs: [-Xplugin=<jar>, -P, plugin:spike.spec:echo=true]`. See below. |
| One command that builds plugin and consumer from a clean checkout | Does not work | The consumer needs the plugin to be published already. Two commands, in order. |
| Consumer is rebuilt when the plugin changes | Only without incremental compilation | See "Incremental compilation". |

Evidence for the second row:

```
    ╭─ ERROR: Dependencies on local modules are not supported here
    │ → consumer/module.yaml:14:21
    │
 14 │         dependency: //plugin
    │                     ⌃⌃⌃⌃⌃⌃⌃⌃
    ╰─

ERROR: failed to read Kotlin project model, refer to the errors above
```

(the same error for `dependency: ../build/tasks/_plugin_jarJvm/plugin-jvm.jar`).

Clean checkout with the Maven-coordinates route, `./kotlin build` before anything was published:

```
✓ Compilation successful for 'spec' [jvm]
✓ Compilation successful for 'plugin' [jvm]
ERROR: Unable to resolve dependency spike.spec:spec-plugin:0.1.0
         Unable to download checksums of file spec-plugin-0.1.0.pom
         Unable to download checksums of file spec-plugin-0.1.0.module
ERROR: Task ':consumer:downloadCompilerPluginsMain' failed: Unable to resolve dependencies for spike.spec:spec-plugin:0.1.0, see the errors above.
```

`./kotlin publish mavenLocal -m plugin` works in that state (the unresolvable plugin of the
consumer does not block it), and `./kotlin build` succeeds afterwards.

The `freeCompilerArgs` route (`consumer/module.yaml.freeargs`) was the first one that worked and
has three catches:

1. A relative `-Xplugin` path is resolved against the working directory of the `./kotlin`
   process. From the project root it works; from `consumer/` the same build fails with
   `ERROR: Plugin classpath entry points to a non-existent location: build/tasks/_plugin_jarJvm/plugin-jvm.jar`.
2. There is no task dependency between the consumer and the plugin jar. After `./kotlin clean`,
   `./kotlin build` fails with the same "non-existent location" error, also on a second attempt;
   `./kotlin build -m plugin` has to be run first.
3. The plugin's own dependencies are not resolved. With only the plugin jar on `-Xplugin` and
   `verify=true`: `java.lang.NoClassDefFoundError: io/ksmt/KContext`. Every jar has to be listed
   by hand (`consumer/module.yaml.preextracted` does that).

Bottom line for the toolchain: building a compiler plugin is unproblematic; applying a plugin
that is developed in the same project needs the publish-to-Maven-Local step between the two
builds. That is a workable development loop for a spike and an acceptable setup for users (who
would consume a published plugin anyway), but plugin and consumer cannot share one build
invocation, and nothing specific to testing compiler plugins was found in the toolchain's
documentation. Not checked: how IntelliJ treats a third-party compiler plugin in a toolchain
project (the toolchain documentation calls IDE support for such plugins best-effort).

### Solver inside the compiler: measurements

Wall-clock of `./kotlin build -m consumer` after touching `main.kt` (three runs each, then
repeated; the consumer had two source files at that point):

```
verify=false: 4.13 s, 2.63 s, 3.19 s        verify=true: 3.87 s, 3.84 s, 3.83 s
verify=false: 3.23 s, 2.64 s, 3.22 s        verify=true: 3.87 s, 3.97 s, 3.89 s
```

Roughly 0.7 to 1.2 s more per build with verification, which is the solver start-up; the two
queries themselves take about 20 ms together.

To separate compiler time from toolchain start-up, and to imitate a long-lived compiler process
(a daemon), `daemon-sim/Twice.kt` calls `K2JVMCompiler().exec(...)` several times in one JVM with
the plugin on `-Xplugin` (`daemon-sim/run.sh <runs> <verify>`; two source files):

```
verify=false (plugin loaded, no solver):
>>> compilation 1 in the same JVM: OK after 1282 ms
>>> compilation 2 in the same JVM: OK after 202 ms
>>> compilation 3 in the same JVM: OK after 154 ms
>>> compilation 4 in the same JVM: OK after 141 ms

verify=true, KSMT default (native libraries inside the jar):
verified: 'abs': ... [first solver start-up 1236 ms (once per plugin classloader @1e636ea3, already paid), FIR->SMT 5.9 ms, Z3 12.2 ms]
>>> compilation 1 in the same JVM: OK after 2571 ms
verified: 'abs': ... [first solver start-up 1178 ms (once per plugin classloader @7ad8c23d, already paid), FIR->SMT 6.7 ms, Z3 12.5 ms]
>>> compilation 2 in the same JVM: OK after 1405 ms
verified: 'abs': ... [first solver start-up 1176 ms (once per plugin classloader @1d08cd76, already paid), FIR->SMT 7.0 ms, Z3 12.5 ms]
>>> compilation 3 in the same JVM: OK after 1363 ms
verified: 'abs': ... [first solver start-up 1171 ms (once per plugin classloader @9fd6a42, already paid), FIR->SMT 6.8 ms, Z3 12.5 ms]
>>> compilation 4 in the same JVM: OK after 1338 ms

verify=true, native libraries pre-extracted to a directory on the plugin classpath (NATIVE=<dir> ./run.sh 4 true):
verified: 'abs': ... [first solver start-up 27 ms (once per plugin classloader @1e636ea3, already paid), FIR->SMT 4.7 ms, Z3 9.5 ms]
>>> compilation 1 in the same JVM: OK after 1351 ms
exception: org.jetbrains.kotlin.util.FileAnalysisException: While analysing <SPIKE>/c-plugin/consumer/src/caller.kt:3:1: java.lang.UnsatisfiedLinkError: Native Library <SPIKE>/b-smt/nativeload/extracted-full/lib/mac/arm/z3/libz3.dylib already loaded in another classloader
>>> compilation 2 in the same JVM: INTERNAL_ERROR after 124 ms
>>> compilation 3 in the same JVM: INTERNAL_ERROR after 104 ms
>>> compilation 4 in the same JVM: INTERNAL_ERROR after 88 ms
```

Reading:

- The compiler creates a new classloader for the plugin in every compilation (the identity hash
  after `@` differs each time). Static state of the plugin, including "the solver is loaded",
  does not survive from one compilation to the next.
- With KSMT's default (unpack a fresh copy of the native library each time) this works, and
  every compilation pays the start-up again: a warm compilation of the two files takes about
  1.35 s instead of about 0.15 s.
- With the native library at a stable path the start-up is 27 ms, and the second compilation in
  the same JVM crashes, because a JVM refuses to load the same native library file into a second
  classloader while the first one is still alive.
- This is not limited to daemons. The toolchain compiles in its own process ("Compiling using the
  in-process strategy") and exits afterwards, but one incremental build can consist of several
  compile iterations in that process, each with its own plugin classloader. Changing the signature
  of `abs` leads to two iterations (log: `compile iteration: consumer/src/main.kt`, then
  `compile iteration: consumer/src/caller.kt, consumer/src/main.kt` with
  `consumer/src/caller.kt <- dirty member #abs`):

  ```
  KSMT default (lines shortened, position moved to the end of each line):
  WARNING: verified: 'abs': 1 post, 1 pre [first solver start-up 1117 ms (once per plugin classloader @351efcf6, paid by this function), FIR->SMT 12.5 ms, Z3 13.0 ms]      → consumer/src/main.kt:6:5
  WARNING: counterexample: x = -2147483648 ... (once per plugin classloader @351efcf6, already paid) ...                                                                    → consumer/src/main.kt:12:5
  WARNING: not verified, unsupported construct: call of /abs                                                                                                                → consumer/src/caller.kt:6:12
  WARNING: verified: 'abs': 1 post, 1 pre [first solver start-up 1093 ms (once per plugin classloader @75cd0560, already paid), FIR->SMT 4.0 ms, Z3 8.3 ms]                → consumer/src/main.kt:6:5
  WARNING: counterexample: x = -2147483648 ... (once per plugin classloader @75cd0560, already paid) ...                                                                    → consumer/src/main.kt:12:5

  pre-extracted native libraries (consumer/module.yaml.preextracted), same change:
  WARNING: verified: 'abs': 1 post, 1 pre [first solver start-up 20 ms (once per plugin classloader @5dae3fab, paid by this function), FIR->SMT 7.5 ms, Z3 10.6 ms]
  WARNING: counterexample: x = -2147483648 ...
  ERROR: org.jetbrains.kotlin.util.FileAnalysisException: While analysing <SPIKE>/c-plugin/consumer/src/caller.kt:3:1: java.lang.UnsatisfiedLinkError: Native Library <SPIKE>/b-smt/nativeload/extracted-full/lib/mac/arm/z3/libz3.dylib already loaded in another classloader
  ```

  So in one build the start-up was paid twice, `main.kt` was verified twice and its diagnostics
  were printed twice; and the fast variant crashed the real build tool, not only the harness.

Consequence: a JNI solver that is loaded through the plugin's classloader forces a choice between
a start-up cost per compile iteration and a crash (unless the native library is loaded by a
classloader that outlives the plugin's; not explored). A solver in a separate process (one helper
process per build or a long-lived one) avoids both. That route was not built in this spike; the
data points available are the 0.10 s whole-process time from experiment B, finding 1, and the
existence of `ksmt-runner`.

### Incremental compilation

The toolchain compiles incrementally by default (`compileIncrementally: true  # default, based on
${version}: enabled for Kotlin compiler >= 2.4.0` in `./kotlin show settings`). A FIR checker only
runs on the files the incremental compiler decides to recompile. Four builds in a row with
`echo: true` (each `→` line is one reported spec call, so it shows which files were analysed):

```
=== build 1 (both files new/changed)
    │ → consumer/src/caller.kt:5:5 (consumer)
    │ → consumer/src/main.kt:5:5 (consumer)
    │ → consumer/src/main.kt:6:5 (consumer)
    │ → consumer/src/main.kt:12:5 (consumer)
✓ Compilation successful for 'consumer' [jvm]
=== build 2 (nothing changed)
    │ → consumer/src/caller.kt:5:5 (consumer)
    │ → consumer/src/main.kt:5:5 (consumer)
    │ → consumer/src/main.kt:6:5 (consumer)
    │ → consumer/src/main.kt:12:5 (consumer)
Build successful
=== build 3 (only the requires predicate inside the body of abs in main.kt changed)
    │ → consumer/src/main.kt:5:5 (consumer)
    │ → consumer/src/main.kt:6:5 (consumer)
    │ → consumer/src/main.kt:12:5 (consumer)
✓ Compilation successful for 'consumer' [jvm]
=== build 4 (signature of abs changed: parameter renamed)
    │ → consumer/src/main.kt:5:5 (consumer)
    │ → consumer/src/main.kt:6:5 (consumer)
    │ → consumer/src/main.kt:12:5 (consumer)
    │ → consumer/src/caller.kt:5:5 (consumer)
✓ Compilation successful for 'consumer' [jvm]
```

- Build 2: nothing is compiled; the toolchain replays the stored diagnostics of the up-to-date
  task.
- Build 3: the precondition of `abs` changed from `x > Int.MIN_VALUE` to `x > Int.MIN_VALUE + 1`.
  Only `main.kt` is analysed. `caller.kt`, which calls `abs`, is not. A verifier that checks at a
  call site that the callee's precondition holds would not have been asked again, although the
  precondition got stronger. The compiler tracks changes of signatures, and a spec in the body is
  not part of the signature.
- Build 4: a signature change does reach the caller.
- With `settings.kotlin.compileIncrementally: false` the same body-only change leads to all files
  being analysed again (all four `→` lines appear).

A changed plugin (same version republished to Maven Local, consumer untouched) with incremental
compilation on:

```
=== step 1: build again, nothing changed
    ╭─ WARNING: verified (plugin build 2): 'abs': ...
    ... (all five stored warnings replayed)
Build successful
=== step 2: change the plugin only and republish the SAME version 0.1.0
✓ Module 'plugin' published to Maven local
=== step 3: build consumer, consumer sources and settings untouched
Build successful
```

In step 3 no diagnostics at all are printed. The debug log shows why: the task does run again
(the plugin jar is an input), and the incremental compiler then finds no changed source and
compiles nothing:

```
DEBUG :consumer:compileJvm  IncrementalCache       [inc] building ':consumer:compileJvm'
DEBUG :consumer:compileJvm  KotlinBuildToolsApiKt  Compiling using the in-process strategy
DEBUG :consumer:compileJvm  KotlinBuildToolsApiKt  [ClasspathSnapshot] Changed set = ProgramSymbolSet(classes = [], classMembers = {}, packageMembers = {})
DEBUG :consumer:compileJvm  KotlinBuildToolsApiKt  Incremental compilation completed
DEBUG :consumer:compileJvm  JvmCompileTask         Up-to-date compilation result for fragment 'main' of module 'consumer'
```

Afterwards (step 4, nothing changed) the build still prints nothing; after adding a comment to
`caller.kt` (step 5) only the warning of `caller.kt` appears; only `./kotlin clean` plus a full
build shows all results from the new plugin. With `compileIncrementally: false` the same plugin
change does lead to a full re-analysis (checked: the new message text appeared for all functions
without touching the consumer).

What follows from these observations:

1. With incremental compilation, "no warning was printed" does not mean "everything was
   verified", and a printed "verified" may come from an older plugin or solver.
2. Specs in function bodies do not take part in the compiler's change tracking. If verification
   of a caller uses the callee's contract, the tool needs its own invalidation (or it has to make
   the contract part of what the compiler tracks, or it has to run outside the incremental
   compiler).
3. One file can be analysed more than once per build (two compile iterations), which doubles
   solver work and duplicates diagnostics.

### Notes on the compiler API as of 2.5.0

Collected while making the three source files compile; each of these cost at least one
compile-fix round.

- The base class is `CompilerPluginRegistrar` with an abstract `pluginId` and `supportsK2`;
  extensions are registered inside `ExtensionStorage.registerExtensions(configuration)`.
- FIR checkers take their context through context parameters:
  `context(context: CheckerContext, reporter: DiagnosticReporter) override fun check(expression: FirFunctionCall)`.
- The declaration type for a named function is `FirNamedFunction` in 2.5.0 (older material calls
  it `FirSimpleFunction`), registered through `DeclarationCheckers.namedFunctionCheckers`.
- Diagnostics need a `KtDiagnosticsContainer` with factories (`warning1<PsiElement, String>()`,
  `error1`), a `BaseDiagnosticRendererFactory` with a `KtDiagnosticFactoryToRendererMap`, and the
  container has to be registered in the `FirExtensionRegistrar`
  (`registerDiagnosticContainers(SpecDiagnostics)`). `PsiElement` is the shaded
  `org.jetbrains.kotlin.com.intellij.psi.PsiElement` of the embeddable compiler jar.
- In FIR, `if / else` is a `FirWhenExpression` whose last branch has a `FirElseIfTrueCondition`;
  `x > y` is a `FirComparisonExpression` wrapping a `compareTo` call; `==` is a
  `FirEqualityOperatorCall`; `&&` / `||` are `FirBooleanOperatorExpression`. The translator also
  unwraps `FirSmartCastExpression` (defensively; not observed in these examples).
- IR: `IrPluginContext.referenceConstructors` is already deprecated in 2.5.0 (`Please use
  finderForBuiltins() or finderForSource(fromFile) instead`); reading `symbol.owner` needs the
  opt-in `UnsafeDuringIrConstructionAPI`; value arguments are accessed through
  `IrMemberAccessExpression.arguments`.
- Only warnings and errors were used. Whether a less intrusive severity exists for "verified" was
  not explored.

### What this proves, and caveats

- Proves: the plan "FIR checker that reads specs and body, SMT solver at compile time, result as
  compiler diagnostic, IR step that removes or rewrites the spec calls" is implementable on
  Kotlin 2.5.0, end to end, in about 460 lines for a toy fragment, with the Kotlin Toolchain as
  the only build tool.
- Does not prove: that verification-condition generation for real Kotlin (local variables,
  loops, calls, heap, nullability, generics) is tractable in a FIR checker. The verifier here
  handles single-expression `Int` functions only.
- Not verified: behaviour in the IDE (whether IntelliJ's K2 mode loads the plugin and shows the
  diagnostics, and what running a solver during editor analysis would cost).
- Not verified: Gradle and Maven as build tools for the consumer, a real Kotlin daemon (the
  harness only imitates one), non-JVM targets, test compilations, multi-module projects where a
  spec lives in another module.
- Not done: the fallbacks. Gradle and plain `kotlinc` were not needed as build routes. The
  compiler's command-line entry point was used directly only inside the "several compilations in
  one JVM" harness.
- All plugin APIs used are marked experimental by JetBrains. The spike targets 2.5.0 only; no
  claim is made about other versions.

## The Kotlin compiler-plugin-dev-kit

Source: README and `docs/spec.md` of https://github.com/Kotlin/compiler-plugin-dev-kit and the
`devkit` branch of https://github.com/Kotlin/compiler-plugin-template (read on 2026-12-19; copies
of README and spec in `downloads/devkit/`). **It was not tried.** Everything in this section
comes from its documentation and from the template's build files, not from running it.

What it is: a set of Gradle plugins (a settings plugin plus `compiler-plugin`,
`compiler-library` and a base class for the Gradle support plugin) with a small runtime, marked
"Kotlin Experimental" and "JetBrains incubator". Its README opens with the warning "The DevKit
is very experimental!".

What it offers, according to the README:

- Multi-versioning: one plugin source tree is compiled, tested and published against a range of
  compiler and IDE versions; each compiler version is treated like a Kotlin Multiplatform target,
  so version-specific code goes into `expect` / `actual`.
- Testing: the Kotlin compiler's internal test framework is set up for the plugin (box tests,
  diagnostics tests with golden files, Gradle functional tests).
- IDE support: the plugin is loaded by IntelliJ-based IDEs "out of the box" from 2026.3 on.
- Packaging: the plugin's dependencies are embedded into the plugin jar
  (`META-INF/kotlin/plugin/<classloader-id>/dependencies`) and loaded by the dev kit's own
  classloaders, so that plugins do not see each other's dependencies; the published POM declares
  no dependencies. The plugin implements `DevKitComponentRegistrar` and the dev kit generates
  the real entry point.
- For development it recommends the KEFS IDE plugin (Kotlin External FIR Support), which
  reloads a compiler plugin in the IDE without a restart.

Supported versions and build tools:

- "The DevKit supports Kotlin 2.2.0+, Gradle 9.2+, and IntelliJ 2025.1+" (README). The template
  branch currently uses Gradle 9.6.1, `kotlin = "2.5.0"`, `kotlinMin = "2.2.0"`,
  `devkit = "0.2.3"`. Kotlin 2.5 is therefore covered.
- Gradle only. Neither README nor spec describes building a plugin with plain `kotlinc` or with
  the Kotlin Toolchain / Amper. The single mention of other build tools is in the spec's list of
  what a typical plugin consists of: "Support plugins for other build tools, for example Maven or
  Amper", meaning that the plugin author provides those.
- Getting started is "use the `devkit` branch of the template"; the template has three modules
  (`compiler-plugin`, `plugin-annotations`, `gradle-plugin`) plus two convention-plugin builds.

Why it was not used in this spike:

1. The Kotlin Toolchain route already worked when the dev kit came up, and the instruction was
   not to restart in that case.
2. It is Gradle-only, and the preference order for this spike puts the Kotlin Toolchain first.
3. Its main feature, support for several compiler versions, is out of scope (only Kotlin 2.5).

Would it have shortened the spike? Not for the minimum goal: registration, option parsing and
the first checker are about 130 lines with or without it, and the toolchain needed nothing
beyond a `module.yaml`. It does address three things this spike had to work around or leave
open:

- Tests. The spike verified the plugin by building a consumer and reading the output. A
  diagnostics test with golden files is the right tool once the translator grows.
- IDE. Whether the diagnostics show up in IntelliJ is untested here; the dev kit claims to make
  that work.
- Dependencies of the plugin. The spike relies on the toolchain resolving KSMT from the plugin's
  POM. A dev-kit plugin carries its dependencies inside its jar. Open question, not tested:
  whether KSMT's way of locating and unpacking its native libraries works from inside that nested
  layout.

A mixed setup looks possible from what was measured: the plugin built and published with Gradle
and the dev kit, the consuming project staying on the Kotlin Toolchain and referencing the
published coordinates (the toolchain consumed a plugin by coordinates in this spike). Not tested.

## What the measurements suggest for the design

This section is interpretation, not measurement.

1. DSL carrier. Empty `inline` functions taking a lambda are a sound carrier: resolved and
   type-checked by the normal compiler, visible to FIR checkers with full type information, and
   nearly free even without a plugin (A). The IR step removes the remaining 3 bytes per call and
   makes the spec library compile-time only (C). The `ensures` shape needs a decision because
   `ensures { it >= 0 }` does not infer its type argument (A).
2. Arithmetic model. The default encoding should be mathematical integers plus explicit
   "fits into the type" obligations, not bit-vectors: it was fast in every case tried, its
   counterexample was the real overflow boundary, and it made the two possible meanings of a
   specification expression visible (B, findings 4 and 6). Bit-vectors stay available for code
   that relies on wrap-around.
3. Three outcomes. "Proved", "counterexample" and "unknown / timeout" all occurred on a ten-line
   function. The tool needs a per-obligation time limit, a defined behaviour for "unknown", and
   some protection against proofs that flip with harmless edits (B, finding 5).
4. Solver placement. Inside the compiler process a JNI solver costs about 1.2 s per compile
   iteration or crashes on the second one (C). A separate solver process is the design to
   evaluate next.
5. Incrementality and trust. Inside the incremental compiler, callers are not re-checked when a
   callee's body-level spec changes, and a changed plugin does not re-check anything (C). Either
   the tool keeps its own record of what was proved with which inputs, or verification runs as a
   separate non-incremental step (the CLI idea from the original question), or both: plugin for
   fast feedback, separate full check as the gate.
6. Build tooling. The Kotlin Toolchain is enough to build the plugin and to consume it by
   coordinates. The dev kit becomes interesting when tests, IDE support and more than one Kotlin
   version are needed, at the price of Gradle for the plugin's own build.

## Not verified, failed, or blocked

Not verified:

- A: Android (D8 / R8), Kotlin/Native, JS and Wasm back ends; the timing loop is not a JMH
  benchmark.
- B: other solvers than Z3 5.0.0.0; the newer Z3 5.5.0; whether `smt.bv.solver=2` takes effect
  through KSMT; Linux and Windows; `ksmt-runner`.
- C: IDE behaviour; Gradle or Maven as the consumer's build tool; a real Kotlin daemon; non-JVM
  targets; test compilations; specs that live in another module; the dev kit.
- C: the toy verifier covers single-expression `Int` functions only. Nothing was learned about
  verification-condition generation for statements, loops, calls, objects or nullability.

Blocked:

- Running an external `z3` binary. The official release archive was downloaded to
  `downloads/z3-release/`, but executing it was denied by the permission system of the session.
  It was not executed in any other way.

Failed attempts and dead ends (all described where they occurred):

- Kotlin Toolchain: `compilerPlugins.dependency` pointing to a local module or a local jar
  (`Dependencies on local modules are not supported here`); a `file://` Maven repository for
  resolving (`Non-https repositories are not supported`) and for publishing (`Cannot access
  file:///... using the available connector factories`); a clean build through the
  `freeCompilerArgs` route (`Plugin classpath entry points to a non-existent location`).
- Solver: pre-extracted native libraries inside the compiler
  (`UnsatisfiedLinkError: ... already loaded in another classloader`); `smt.bv.solver` settings
  for the bit-vector timeouts (no effect).
- DSL: `ensures { it >= 0 }` without a type argument (`cannot infer type for type parameter 'T'`);
  a consumer with a lower JVM target than the inline spec library (`cannot inline bytecode built
  with JVM target 25 into bytecode that is being built with JVM target 1.8`).
- Tooling: the system `javap` (JDK 24) cannot read class files of JDK 25
  (`Unsupported class file version: 69`); the `javap` of the toolchain's JDK was used.

## Appendix: helper sources

Small files that the sections above refer to. Paths inside the shell scripts point into the
Kotlin Toolchain's caches on the machine of the spike (JDK 25 and the downloaded jars).

`tools/kotlinc-embeddable.sh` (Kotlin 2.5.0 command-line compiler without a `kotlinc`
distribution):

```sh
#!/bin/sh
# Runs the Kotlin 2.5.0 command-line compiler (K2JVMCompiler) straight from the
# kotlin-compiler-embeddable jar that the Kotlin Toolchain already downloaded into its cache.
C="$HOME/Library/Caches/JetBrains/Kotlin/.m2.cache"
JDK="$HOME/Library/Caches/JetBrains/Kotlin/extract.cache/67b36827e0-OpenJDK25U-jdk_aarch64_mac_hotspot_25.0.5.1_2.tar.gz.7e131d.d/jdk-25.0.5.1+2/Contents/Home"
STDLIB="$C/org/jetbrains/kotlin/kotlin-stdlib/2.5.0/kotlin-stdlib-2.5.0.jar"
CP="$C/org/jetbrains/kotlin/kotlin-compiler-embeddable/2.5.0/kotlin-compiler-embeddable-2.5.0.jar:$STDLIB:$C/org/jetbrains/kotlin/kotlin-reflect/1.6.10/kotlin-reflect-1.6.10.jar:$C/org/jetbrains/kotlin/kotlin-daemon-embeddable/2.5.0/kotlin-daemon-embeddable-2.5.0.jar:$C/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.0/kotlinx-coroutines-core-jvm-1.8.0.jar:$C/org/jetbrains/annotations/13.0/annotations-13.0.jar"
exec "$JDK/bin/java" -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jdk-home "$JDK" "$@"
```

Experiment A, `a-inline/extras/infer.kt` (the `ensures { it >= 0 }` inference error),
`inlineonly.kt` (the `InlineOnly` hack) and `bench.kt` (timing loop):

```kotlin
inline fun requires(predicate: () -> Boolean) {}
inline fun <T> ensures(predicate: (T) -> Boolean) {}

fun abs(x: Int): Int {
    requires { x > Int.MIN_VALUE }
    ensures { it >= 0 }          // no explicit type argument
    return if (x < 0) -x else x
}
fun abs2(x: Int): Int {
    ensures { r: Int -> r >= 0 } // type given on the lambda parameter instead
    return if (x < 0) -x else x
}
```

```kotlin
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

@kotlin.internal.InlineOnly
inline fun requires(predicate: () -> Boolean) {}
@kotlin.internal.InlineOnly
inline fun <T> ensures(predicate: (T) -> Boolean) {}

fun abs(x: Int): Int {
    requires { x > Int.MIN_VALUE }
    ensures<Int> { it >= 0 }
    return if (x < 0) -x else x
}
```

```kotlin
inline fun requires(predicate: () -> Boolean) {}
inline fun <T> ensures(predicate: (T) -> Boolean) {}

fun abs(x: Int): Int {
    requires { x > Int.MIN_VALUE }
    ensures<Int> { it >= 0 }
    return if (x < 0) -x else x
}

fun absPlain(x: Int): Int = if (x < 0) -x else x

fun loopSpec(n: Int): Long { var s = 0L; var i = -n; while (i < n) { s += abs(i); i++ }; return s }
fun loopPlain(n: Int): Long { var s = 0L; var i = -n; while (i < n) { s += absPlain(i); i++ }; return s }

fun main() {
    val n = 500_000_000
    repeat(6) { round ->
        val t0 = System.nanoTime(); val a = loopSpec(n); val t1 = System.nanoTime()
        val b = loopPlain(n); val t2 = System.nanoTime()
        println("round $round: abs(spec) ${(t1 - t0) / 1_000_000} ms, absPlain ${(t2 - t1) / 1_000_000} ms (sums equal: ${a == b})")
    }
}
```

Experiment B, `b-smt/run.sh` (`runclass.sh` is the same script with the main class taken from
the arguments):

```sh
#!/bin/sh
# Runs the compiled experiment directly on the JDK (no build tool in the measured path).
# usage: ./run.sh [bv-timeout-seconds]
C="$HOME/Library/Caches/JetBrains/Kotlin/.m2.cache"
JDK="$HOME/Library/Caches/JetBrains/Kotlin/extract.cache/67b36827e0-OpenJDK25U-jdk_aarch64_mac_hotspot_25.0.5.1_2.tar.gz.7e131d.d/jdk-25.0.5.1+2/Contents/Home"
HERE="$(cd "$(dirname "$0")" && pwd)"
CP="$HERE/build/artifacts/CompiledJvmArtifact/b-smtjvm/kotlin-output"
for j in io/ksmt/ksmt-core/0.6.7/ksmt-core-0.6.7.jar io/ksmt/ksmt-z3/0.6.7/ksmt-z3-0.6.7.jar io/ksmt/ksmt-z3-core/0.6.7/ksmt-z3-core-0.6.7.jar \
         io/ksmt/ksmt-z3-native-mac-arm/0.6.7/ksmt-z3-native-mac-arm-0.6.7.jar it/unimi/dsi/fastutil-core/8.5.11/fastutil-core-8.5.11.jar \
         org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/0.3.5/kotlinx-collections-immutable-jvm-0.3.5.jar \
         org/jetbrains/kotlin/kotlin-stdlib/2.5.0/kotlin-stdlib-2.5.0.jar; do CP="$CP:$C/$j"; done
exec "$JDK/bin/java" --enable-native-access=ALL-UNNAMED -cp "$CP" MainKt "$@"
```

`b-smt/src/smt2.kt` (runs SMT-LIB files through the Z3 inside KSMT):

```kotlin
import io.ksmt.KContext
import io.ksmt.solver.z3.KZ3Solver
import kotlin.time.measureTimedValue

/**
 * Runs SMT-LIB 2 files through the Z3 library that ships inside KSMT (no z3 binary needed).
 * usage: Smt2Kt <timeout-seconds> [key=value global Z3 params ...] file.smt2 ...
 */
fun main(args: Array<String>) {
    KZ3Solver(KContext()).close() // makes KSMT unpack and load libz3
    val timeoutMs = args[0].toInt() * 1000
    val (params, files) = args.drop(1).partition { '=' in it && !it.endsWith(".smt2") }
    params.forEach { val (k, v) = it.split('=', limit = 2); com.microsoft.z3.Global.setParameter(k, v) }
    for (file in files) {
        val z3 = com.microsoft.z3.Context()
        val solver = z3.mkSolver()
        solver.add(*z3.parseSMTLIB2File(file, null, null, null, null))
        solver.setParameters(z3.mkParams().apply { add("timeout", timeoutMs) })
        val (status, time) = measureTimedValue { solver.check() }
        println("%-28s %9.1f ms  %s".format(file.substringAfterLast('/'), time.inWholeMicroseconds / 1000.0, status))
        z3.close()
    }
}
```

`b-smt/nativeload/Startup.kt` and `LoadTime.java` (start-up measurements):

```kotlin
import io.ksmt.KContext
import io.ksmt.solver.KSolverStatus
import io.ksmt.solver.z3.KZ3Solver
import kotlin.time.Duration.Companion.seconds

fun ms(start: Long) = "%.1f ms".format((System.nanoTime() - start) / 1e6)

/** Start-up cost only: KContext, first KZ3Solver (native library load), one real query (abs, bv32, with precondition). */
fun main() {
    var t = System.nanoTime()
    val ctx = KContext()
    println("KContext():                 ${ms(t)}")
    t = System.nanoTime()
    val solver = KZ3Solver(ctx)
    println("first KZ3Solver(ctx):       ${ms(t)}")
    t = System.nanoTime()
    with(ctx) {
        val x = mkConst("x", bv32Sort)
        val result = mkIte(mkBvSignedLessExpr(x, mkBv(0)), mkBvNegationExpr(x), x)
        solver.assert(mkBvSignedGreaterExpr(x, mkBv(Int.MIN_VALUE)))
        solver.assert(!mkBvSignedGreaterOrEqualExpr(result, mkBv(0)))
        val status = solver.check(timeout = 10.seconds)
        println("abs bv32 with precondition: ${ms(t)} -> ${if (status == KSolverStatus.UNSAT) "PROVED" else status.toString()}")
    }
    solver.close()
}
```

```java
public class LoadTime {
    public static void main(String[] a) {
        long t0 = System.nanoTime();
        System.load(a[0] + "/libz3.dylib");
        long t1 = System.nanoTime();
        System.load(a[0] + "/libz3java.dylib");
        long t2 = System.nanoTime();
        System.out.printf("System.load(libz3.dylib) %.1f ms, System.load(libz3java.dylib) %.1f ms%n", (t1 - t0) / 1e6, (t2 - t1) / 1e6);
    }
}
```

Experiment C, `c-plugin/consumer/module.yaml.freeargs` (the `freeCompilerArgs` route, minimum
goal only):

```yaml
product: jvm/app

dependencies:
  - //spec

settings:
  kotlin:
    version: 2.5.0
    freeCompilerArgs:
      - -Xplugin=build/tasks/_plugin_jarJvm/plugin-jvm.jar
      - -P
      - plugin:spike.spec:echo=true
```

`c-plugin/daemon-sim/Twice.kt` and `run.sh` (several compilations in one JVM):

```kotlin
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler

/** Runs the same compilation several times in ONE JVM, like a compiler daemon would. */
fun main(args: Array<String>) {
    val runs = args[0].toInt()
    val compilerArgs = args.drop(1).toTypedArray()
    repeat(runs) { i ->
        val start = System.nanoTime()
        val exitCode = K2JVMCompiler().exec(System.err, *compilerArgs)
        println(">>> compilation ${i + 1} in the same JVM: $exitCode after ${(System.nanoTime() - start) / 1_000_000} ms")
    }
}
```

```sh
#!/bin/sh
# usage: [NATIVE=<dir or jar with the Z3 native libraries>] ./run.sh <runs> <verify true|false>
C="$HOME/Library/Caches/JetBrains/Kotlin/.m2.cache"
JDK="$HOME/Library/Caches/JetBrains/Kotlin/extract.cache/67b36827e0-OpenJDK25U-jdk_aarch64_mac_hotspot_25.0.5.1_2.tar.gz.7e131d.d/jdk-25.0.5.1+2/Contents/Home"
HERE="$(cd "$(dirname "$0")" && pwd)"
STDLIB="$C/org/jetbrains/kotlin/kotlin-stdlib/2.5.0/kotlin-stdlib-2.5.0.jar"
COMPILERCP="$C/org/jetbrains/kotlin/kotlin-compiler-embeddable/2.5.0/kotlin-compiler-embeddable-2.5.0.jar:$STDLIB:$C/org/jetbrains/kotlin/kotlin-reflect/1.6.10/kotlin-reflect-1.6.10.jar:$C/org/jetbrains/kotlin/kotlin-daemon-embeddable/2.5.0/kotlin-daemon-embeddable-2.5.0.jar:$C/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.0/kotlinx-coroutines-core-jvm-1.8.0.jar:$C/org/jetbrains/annotations/13.0/annotations-13.0.jar"
PLUGINCP="$HERE/../m2local/spike/spec/spec-plugin/0.1.0/spec-plugin-0.1.0.jar,$C/io/ksmt/ksmt-core/0.6.7/ksmt-core-0.6.7.jar,$C/io/ksmt/ksmt-z3/0.6.7/ksmt-z3-0.6.7.jar,$C/io/ksmt/ksmt-z3-core/0.6.7/ksmt-z3-core-0.6.7.jar,${NATIVE:-$C/io/ksmt/ksmt-z3-native-mac-arm/0.6.7/ksmt-z3-native-mac-arm-0.6.7.jar},$C/it/unimi/dsi/fastutil-core/8.5.11/fastutil-core-8.5.11.jar,$C/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/0.3.5/kotlinx-collections-immutable-jvm-0.3.5.jar"
SPEC="$HERE/../build/artifacts/CompiledJvmArtifact/specjvm/kotlin-output"
exec "$JDK/bin/java" --enable-native-access=ALL-UNNAMED -cp "$COMPILERCP:$HERE/out" TwiceKt "$1" \
  -no-stdlib -no-reflect -jdk-home "$JDK" -Xjdk-release=25 -cp "$SPEC:$STDLIB" -d "$HERE/classes" \
  "-Xplugin=$PLUGINCP" -P plugin:spike.spec:echo=false -P "plugin:spike.spec:verify=$2" \
  "$HERE/../consumer/src/main.kt" "$HERE/../consumer/src/caller.kt"
```

`c-plugin/evidence.sh` (produces the files in `c-plugin/evidence/`):

```sh
#!/bin/zsh
# Regenerates the evidence files in evidence/ with the current plugin sources.
# usage: ./evidence.sh        (run from anywhere)
cd "$(dirname "$0")" || exit 1
ROOT="$PWD"
SPIKE="$(dirname "$ROOT")"
export KOTLIN_CLI_JAVA_OPTIONS="-Dmaven.repo.local=$ROOT/m2local"
C="$HOME/Library/Caches/JetBrains/Kotlin/.m2.cache"
JDK="$HOME/Library/Caches/JetBrains/Kotlin/extract.cache/67b36827e0-OpenJDK25U-jdk_aarch64_mac_hotspot_25.0.5.1_2.tar.gz.7e131d.d/jdk-25.0.5.1+2/Contents/Home"
STDLIB="$C/org/jetbrains/kotlin/kotlin-stdlib/2.5.0/kotlin-stdlib-2.5.0.jar"
OUT="$ROOT/build/artifacts/CompiledJvmArtifact/consumerjvm/kotlin-output"
mkdir -p evidence

clean() { sed "s#$SPIKE#<SPIKE>#g; s#$HOME/Library/Caches/JetBrains/Kotlin#<CACHE>#g"; }

# cfg <mode> <verify> <echo> <strict>
cfg() {
  cat > consumer/module.yaml <<EOF
product: jvm/app

dependencies:
  - //spec

repositories:
  - mavenLocal

settings:
  kotlin:
    version: 2.5.0
    compilerPlugins:
      - id: spike.spec
        dependency: spike.spec:spec-plugin:0.1.0
        options:
          mode: $1
          verify: $2
          echo: $3
          strict: $4
EOF
}

build() { ./kotlin build -m consumer 2>&1; echo "exit code of ./kotlin build: $?"; }
abs_code() { "$JDK/bin/javap" -c -p -l "$OUT/MainKt.class" | sed -n '/public static final int abs(int)/,/public static final int absNoPrecondition/p' | sed '$d'; }

./kotlin clean > /dev/null 2>&1
./kotlin publish mavenLocal -m plugin 2>&1 | clean > evidence/0-publish.txt

cfg keep false true false;  build | clean > evidence/1-echo.txt
cfg keep true false false;  build | clean > evidence/2-verify.txt
cfg keep true false true;   build | clean > evidence/3-strict.txt

cfg keep false false false; build > /dev/null
{ echo "--- mode=keep: javap -c -p -l MainKt.class (function abs)"; abs_code; } > evidence/4-keep.txt

cfg strip false false false; build > /dev/null
{ echo "--- mode=strip: javap -c -p -l MainKt.class (function abs)"; abs_code
  echo "--- mode=strip: javap -c -p MainKt.class (function absPlain)"
  "$JDK/bin/javap" -c -p "$OUT/MainKt.class" | sed -n '/public static final int absPlain(int)/,/public static final void main/p' | sed '$d'
  echo "--- mode=strip: javap -v -p MainKt.class | grep -c -i -E 'spec|SMAP|SourceDebugExtension|requires|ensures'"
  "$JDK/bin/javap" -v -p "$OUT/MainKt.class" | grep -c -i -E 'spec|SMAP|SourceDebugExtension|requires|ensures'
  echo "--- mode=strip: java -cp <consumer classes>:kotlin-stdlib-2.5.0.jar MainKt -2147483648   (spec library not on the classpath)"
  "$JDK/bin/java" -cp "$OUT:$STDLIB" MainKt -2147483648 2>&1
} | clean > evidence/5-strip.txt

cfg debug false false false; build > /dev/null
{ echo "--- mode=debug: javap -c -p -l MainKt.class (function abs)"; abs_code
  echo "--- mode=debug: java -cp <consumer classes>:kotlin-stdlib-2.5.0.jar MainKt 7"
  "$JDK/bin/java" -cp "$OUT:$STDLIB" MainKt 7 2>&1
  echo "--- mode=debug: java -cp <consumer classes>:kotlin-stdlib-2.5.0.jar MainKt -2147483648"
  "$JDK/bin/java" -cp "$OUT:$STDLIB" MainKt -2147483648 2>&1
} | clean > evidence/6-debug.txt

# leave the consumer in its documented default state
cp consumer/module.yaml.mavenlocal consumer/module.yaml
build | tail -2
```

## Spike projects

The scratchpad is a temporary, session-specific directory; a reboot or a routine cleanup can
delete it. For that reason the sources of all three experiments are inline above and the helper
scripts are in the appendix.

Nothing was installed globally, and nothing was created in the repository except this file. Side
effects outside the scratchpad: the Kotlin Toolchain downloaded the dependencies of the spike
(KSMT, `kotlin-compiler-embeddable` 2.5.0 and their dependencies) into its own cache under
`~/Library/Caches/JetBrains/Kotlin`, and KSMT left an empty directory
`$TMPDIR/ksmt-unpacked-libraries`.

```
/private/tmp/claude-501/s/048714507555/scratchpad/spike/a-inline      experiment A
/private/tmp/claude-501/s/048714507555/scratchpad/spike/b-smt         experiment B
/private/tmp/claude-501/s/048714507555/scratchpad/spike/c-plugin      experiment C
/private/tmp/claude-501/s/048714507555/scratchpad/spike/tools         kotlinc-embeddable.sh (compiler 2.5.0 from the toolchain cache), javap index of IR helper functions
/private/tmp/claude-501/s/048714507555/scratchpad/spike/downloads     dev kit README and spec, template file list, Z3 5.5.0 release archive (never executed)
/private/tmp/claude-501/s/048714507555/scratchpad/spike/notes-build   the parts this file was assembled from
```
