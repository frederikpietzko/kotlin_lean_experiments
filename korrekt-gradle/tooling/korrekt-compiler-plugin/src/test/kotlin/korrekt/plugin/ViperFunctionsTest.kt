package korrekt.plugin

import korrekt.pipeline.remove
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Function values through the whole compiler, with the Viper translator and Silicon: what is false on the JVM is rejected, for the
 * one check that sees it, and the same code with a true claim is proved.
 *
 * A call of a function value is a check that it returns, and a value that depends on the function and on the arguments only. A
 * lambda is a function of its own, and the code that creates its value learns what the lambda promises, for the values that it
 * captured. Everybody else knows a function value by its type.
 *
 * Twelve places of that translation were made wrong, one at a time: what is taken for the call of a function value, what the
 * creation of a lambda checks and demands, for which arguments its promise holds and in which order it names them, the check and
 * the claim that a call returns, the order of the arguments of a call, the claim that a creation in a clause returns, the two
 * refusals of a function of another type, and which contract the fact about a lambda is. Each makes a test here fail. A thirteenth
 * does not, and cannot: the translator's own refusal to compare two functions, which the check of ownership makes before it.
 */
class ViperFunctionsTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String, val work: File)

    /** Compiles [code] with the Viper backend, and with [more] options of the plugin. The errors as `line: first line of the message`; the first function is in line 3. */
    private fun compile(into: String, code: String, vararg more: String): Compiled {
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.line}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        File(sources, "Core.kt").writeText(head + code.trimIndent())
        val options = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core") + more
        K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(sources.path)
            destination = File(out, "$into/classes").path
            classpath = System.getProperty("korrekt.api")
            noStdlib = true; jvmTarget = "17"
            pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
            pluginOptions = options.map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
        })
        return Compiled(errors, File(out, "$into/report.txt").takeIf { it.exists() }?.readText() ?: "", File(out, "$into/viper"))
    }

    @Test fun `true claims about function values are proved`() {
        // What the JVM returns: f(1); 7; k + 1; x / 2; f(x) or x; f(x); true; 1. Each lambda that is a value is a function of its
        // own in the report: the one of `adder`, of `passes`, of `reference` (the reference is a lambda that calls `half`), of
        // `viaInvoke` and of `minus`. The lambda of `adder` is proved for every k, so it has to demand what it needs of k itself.
        val c = compile("functions-true", """
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun calls(f: (Int) -> Int): Int { ensures { r: Int -> r == f(1) }; return f(1) }
            fun adder(k: Int): (Int) -> Int { requires { k in 0..10 }; return { x -> requires { k in 0..10 }; if (x in 0..100) x + k else 0 } }
            fun usesAdder(): Int { ensures { r: Int -> r == 7 }; return adder(4)(3) }
            fun passes(k: Int): Int { requires { k in 0..100 }; ensures { r: Int -> r == k + 1 }; return apply({ a -> if (a in 0..100) a + 1 else 0 }, k) }
            fun half(x: Int): Int = x / 2
            fun reference(x: Int): Int { ensures { r: Int -> r == x / 2 }; return apply(::half, x) }
            fun optional(f: ((Int) -> Int)?, x: Int): Int { ensures { r: Int -> f != null || r == x }; return if (f != null) f(x) else x }
            fun viaInvoke(f: (Int) -> Int, x: Int): Int { ensures { r: Int -> r == f(x) }; return apply(f::invoke, x) }
            fun law(k: Int): Boolean { requires { k in 0..10 }; ensures { r: Boolean -> r && adder(k)(1) == k + 1 }; return true }
            fun minus(): (Int, Int) -> Int = { a, b -> if (a in 0..100 && b in 0..100) a - b else 0 }
            fun usesMinus(): Int { ensures { r: Int -> r == 1 }; return minus()(3, 2) }
        """)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("17 functions proved (17 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a false claim about a function value is rejected for the check that sees it`() {
        val found = compile("functions-false", """
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun unknown(f: (Int) -> Int): Int { ensures { r: Int -> r == 1 }; return f(1) }
            fun swapped(f: (Int, Int) -> Int): Int { ensures { r: Int -> r == f(2, 1) }; return f(1, 2) }
            fun adder(k: Int): (Int) -> Int { requires { k in 0..10 }; return { x -> requires { k in 0..10 }; if (x in 0..100) x + k else 0 } }
            fun otherValue(): Int { ensures { r: Int -> r == 8 }; return adder(4)(3) }
            fun otherCapture(): Int { ensures { r: Int -> r == 7 }; val f = adder(4); val g = adder(5); return g(3) }
            fun overflows(k: Int): (Int) -> Int = { x -> x + k }
            fun demands(k: Int): (Int) -> Int = { x -> requires { k > 0 }; x / k }
            fun passes(k: Int): Int { requires { k in 0..100 }; ensures { r: Int -> r == k + 2 }; return apply({ a -> if (a in 0..100) a + 1 else 0 }, k) }
            fun missing(f: ((Int) -> Int)?, x: Int): Int = f!!(x)
            fun law(k: Int): Boolean { requires { k in 0..10 }; ensures { r: Boolean -> r && adder(k)(1) == k }; return true }
            fun minus(): (Int, Int) -> Int = { a, b -> if (a in 0..100 && b in 0..100) a - b else 0 }
            fun usesMinus(): Int { ensures { r: Int -> r == -1 }; return minus()(3, 2) }
        """).errors
        assertEquals(listOf(
            // JVM: what f returns. A function value is known by its type only: it returns, and nothing is said about the value.
            "4: cannot prove in unknown: ensures of unknown",
            // JVM: f(1, 2). The value of a call depends on the order of the arguments.
            "5: cannot prove in swapped: ensures of swapped",
            // JVM: 7.
            "7: cannot prove in otherValue: ensures of otherValue",
            // JVM: 8. What is known about adder(4) says nothing about adder(5).
            "8: cannot prove in otherCapture: ensures of otherCapture",
            // JVM: x + k wraps around. The lambda is proved for every argument and every value that it captures.
            "9: cannot prove in overflows, lambda in line 9: overflow",
            // JVM: the call of the value throws for k = 0 (and for every other k that is not positive, by the `requires`). What the
            // lambda demands has to hold where its value is created.
            "10: cannot prove in demands: requires of the lambda",
            // JVM: k + 1.
            "11: cannot prove in passes: ensures of passes",
            // JVM: a NullPointerException for null.
            "12: cannot prove in missing: null check",
            // JVM: k + 1.
            "13: cannot prove in law: ensures of law",
            // JVM: 1. What a lambda promises, it promises for its arguments in their order; -1 is what it returns for (2, 3).
            "15: cannot prove in usesMinus: ensures of usesMinus",
        ), found)
    }

    @Test fun `a function value promises nothing about an argument that does not exist`() {
        // No program can build `Small(-3)`, and a clause that does not return is false, so `outside` and `made` claim `0 == 1`.
        // (JVM: both return 0, and their clauses throw.) The lambda promises `v == s.n && v >= 0` for every Small. If it promised
        // that for every value of the type of the model, it would say `-3 >= 0` here, and with that everything is proved. The same
        // lambda with an argument that exists: `inside` is true (JVM: k).
        val small = """
            data class Small(val n: Int) { init { require(n in 0..9) } }
            fun ap(f: (Small) -> Int, s: Small): Int { ensures { r: Int -> r == f(s) }; return f(s) }
        """.trimIndent() + "\n"
        assertEquals(listOf(
            "5: cannot prove in outside: ensures of outside",
            "7: cannot prove in made: ensures of made",
        ), compile("functions-arguments", small + """
            fun outside(): Int { ensures { r: Int -> r == 1 || ap({ s: Small -> ensures { v: Int -> v == s.n && v >= 0 }; s.n }, Small(-3)) >= 0 }; return 0 }
            fun maker(): (Small) -> Int { return { s: Small -> ensures { v: Int -> v == s.n && v >= 0 }; s.n } }
            fun made(): Int { ensures { r: Int -> r == 1 || maker()(Small(-3)) >= 0 }; return 0 }
        """.trimIndent()).errors)
        val c = compile("functions-arguments", small + """
            fun inside(k: Int): Int { requires { k in 0..9 }; ensures { r: Int -> r == k }; return ap({ s: Small -> ensures { v: Int -> v == s.n && v >= 0 }; s.n }, Small(k)) }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("4 functions proved (4 automatically, 0 by hand)"), c.report)
    }

    @Test fun `that a call returns is checked in code and claimed in a clause`() {
        // Both hold for every program that gets this far, because the type of a function value says that it returns for every
        // argument that exists. So no verdict shows that they are written, and this test reads the Viper text: the check `call of
        // f` of the code, and `app1${'$'}ok` in the claim of the clause. (Lean: `Kt.call` and `Kt.Returns`.)
        val c = compile("functions-returns", """
            fun calls(f: (Int) -> Int, x: Int): Int { ensures { r: Int -> r == f(x) }; return f(x) }
        """)
        assertEquals(emptyList<String>(), c.errors)
        val checks = File(c.work, "checks.txt").readLines().map { it.substringAfterLast('\t').substringAfter(' ') }
        assertEquals(listOf("call of f", "ensures of calls"), checks)
        val lines = File(c.work, "Gen.vpr").readLines()
        assertEquals(listOf("assert app1${'$'}ok(f${'$'}0, x${'$'}1)"), lines.filter { it.endsWith(" call of f") }.map { it.substringBefore("//").trim() })
        assertEquals(listOf(true), lines.filter { it.endsWith(" ensures of calls") }.map { "assert (app1${'$'}ok(f${'$'}0, x${'$'}1) && " in it })
        // What the creation of a lambda demands, a clause that creates one claims. (Lean does the same. On the JVM the clause is
        // true: creating a function checks nothing, and `ignore` never calls it.)
        assertEquals(listOf("4: cannot prove in demandsInClause: ensures of demandsInClause"), compile("functions-returns", """
            fun ignore(f: () -> Int): Int = 7
            fun demandsInClause(k: Int): Int { ensures { r: Int -> r == ignore({ requires { k > 0 }; 5 }) }; return 7 }
        """).errors)
    }

    @Test fun `a lambda that gets back to the function that creates it is refused`() {
        // On the JVM none of the three returns: the stack overflows. A lambda is proved for every argument, so no measure of the
        // function around it says that the calls end. The third one is passed to itself.
        fun refused(code: String) = compile("functions-recursion", code).errors
        assertEquals(listOf("4: outside the strict core: mutual recursion (viaApply) is not supported yet"), refused("""
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun viaApply(n: Int): Int { ensures { r: Int -> r == 42 }; return apply({ x -> viaApply(x) }, n) }
        """))
        assertEquals(listOf("4: outside the strict core: mutual recursion (down) is not supported yet"), refused("""
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun down(n: Int): Int { requires { n >= 0 }; ensures { r: Int -> r == 0 }; decreases { n }; return if (n == 0) 0 else apply({ x -> if (x in 0..1000) down(x) else 0 }, n - 1) }
        """))
        assertEquals(listOf("4: outside the strict core: mutual recursion (self) is not supported yet"), refused("""
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun self(n: Int): Int { ensures { r: Int -> r == 42 }; return apply(::self, n) }
        """))
    }

    @Test fun `what is no call of a function value is not taken for one`() {
        // Kotlin passes a function that takes more than is needed. The model has no such value, in code and in a clause. (For the
        // clause the Lean backend writes Lean that does not check.)
        val needs = "outside the strict core: this function has the type kotlin.Function1<kotlin.Int?, kotlin.Int>, but kotlin.Function1<kotlin.Int, kotlin.Int> is needed here; write a lambda that calls it"
        assertEquals(listOf("4: $needs", "5: $needs"), compile("functions-types", """
            fun takes(f: (Int) -> Int): Int = f(1)
            fun gives(g: (Int?) -> Int): Int = takes(g)
            fun claims(g: (Int?) -> Int): Int { ensures { r: Int -> r == takes(g) }; return g(1) }
        """).errors)
        // An invariant belongs to a loop. (The Lean backend proves this function and never looks at the claim. JVM: -5 for -5.)
        assertEquals(listOf("3: outside the strict core: a function has no 'invariant' clause; an invariant belongs at the start of a loop body"), compile("functions-clauses", """
            fun withInvariant(): (Int) -> Int = { x -> invariant { x > 0 }; x }
        """).errors)
    }

    @Test fun `a value that is no function is not taken for a function value`() {
        // An enum class may implement a function type, and Kotlin takes its constants where a function is needed. On the JVM each
        // of these calls divides by zero, or the clause does. The model has no function value for an enum value: a function value
        // returns for every argument, and `invoke` here demands p1 > 0. (The Lean backend writes Lean that does not check, and so
        // did this one: a value of the type of the enum where Viper needs a function.)
        fun no(to: String = "kotlin.Function1<kotlin.Int, kotlin.Int>") = "outside the strict core: a value of the type bank.core.E is no function value of the core, and $to is needed here; write a lambda that calls it"
        val enum = """
            enum class E : (Int) -> Int { A, B; final override fun invoke(p1: Int): Int { requires { p1 > 0 }; return 10 / p1 } }
            fun ap(f: (Int) -> Int, x: Int): Int { ensures { r: Int -> r == f(x) }; return f(x) }
        """.trimIndent() + "\n"
        // As an argument, as a result, in a `val`, on one side of an `if`, and under a type that has null.
        assertEquals(listOf("5: ${no()}", "6: ${no()}", "7: ${no()}", "8: ${no()}", "9: ${no("kotlin.Function1<kotlin.Int, kotlin.Int>?")}"), compile("functions-enum", enum + """
            fun argument(): Int { ensures { r: Int -> r == 77 }; return ap(E.A, 0) }
            fun result(e: E): (Int) -> Int = e
            fun named(e: E): Int { ensures { r: Int -> r == 77 }; val f: (Int) -> Int = e; return f(0) }
            fun either(e: E, c: Boolean): Int { ensures { r: Int -> r == 77 }; val f: (Int) -> Int = if (c) e else { x -> 77 }; return f(0) }
            fun orNull(e: E): Int { ensures { r: Int -> r == 77 }; val f: ((Int) -> Int)? = e; return if (f == null) 77 else f(0) }
        """.trimIndent()).errors)
        // In a clause: as an argument, and under a name of the clause. The name stands for the value that it was given, so the
        // refusal is at the call. A function that takes more than is needed is no longer refused there: it is called as what it
        // is (JVM: that clause is true, and the Lean backend proves it), see ViperCorrectedTest.
        assertEquals(listOf("5: ${no()}", "6: ${no()}"), compile("functions-enum", enum + """
            fun inClause(e: E): Int { ensures { r: Int -> ap(e, 0) == ap(e, 0) }; return 1 }
            fun inName(e: E): Int { ensures { r: Int -> e.let { f: (Int) -> Int -> f(0) == f(0) } }; return 1 }
            fun wider(g: (Int?) -> Int): Int { ensures { r: Int -> g.let { f: (Int) -> Int -> f(0) == f(0) } }; return 1 }
        """.trimIndent()).errors)
        // The function of the enum value itself is a core function like every other one: what it demands is checked at its call,
        // also in the lambda that a reference to it is. (JVM: 10 / 0 in both.)
        assertEquals(listOf("3: cannot prove in direct: requires of invoke", "3: cannot prove in viaReference, lambda in line 6: requires of invoke"), compile("functions-enum", enum + """
            fun direct(e: E): Int = e(0)
            fun viaReference(e: E): Int = ap(e::invoke, 0)
        """.trimIndent()).errors)
        val c = compile("functions-enum", enum + """
            fun direct(e: E): Int { ensures { r: Int -> r == 5 }; return e(2) }
            fun viaLambda(e: E): Int { ensures { r: Int -> r == 5 }; return ap({ x -> if (x > 0) e(x) else 0 }, 2) }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("5 functions proved (5 automatically, 0 by hand)"), c.report)
    }

    @Test fun `the check of the definitions asks for none of a lambda`() {
        // No proof is ever given the definition of a lambda: a function value is known by the contract of creating it. With the
        // setting that checks each definition against the code, the lambda has none to check, and the Viper text has no fact
        // about one. (It had: `definition of <anonymous> agrees with its code`, for a fact that only this setting wrote.)
        val c = compile("functions-selfcheck", """
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun passes(k: Int): Int { requires { k in 0..100 }; ensures { r: Int -> r == k + 1 }; return apply({ a -> if (a in 0..100) a + 1 else 0 }, k) }
        """, "set=viper.selfcheck=true")
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("3 functions proved (3 automatically, 0 by hand)"), c.report)
        val checks = File(c.work, "checks.txt").readLines().map { it.substringAfterLast('\t').substringAfter(' ') }
        assertEquals(listOf("definition of apply agrees with its code", "definition of passes agrees with its code"), checks.filter { it.startsWith("definition of") })
        assertEquals(listOf("domain Fact${'$'}DEF${'$'}k${'$'}bank${'$'}core${'$'}apply {", "domain Fact${'$'}DEF${'$'}k${'$'}bank${'$'}core${'$'}passes {"), File(c.work, "Gen.vpr").readLines().filter { it.startsWith("domain Fact${'$'}DEF") })
    }
}
