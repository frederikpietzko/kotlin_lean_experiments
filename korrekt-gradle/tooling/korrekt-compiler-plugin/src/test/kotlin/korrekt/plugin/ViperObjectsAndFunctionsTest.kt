package korrekt.plugin

import korrekt.frontend.CORE
import korrekt.frontend.Lifted
import korrekt.pipeline.Extension
import korrekt.pipeline.Pipeline
import korrekt.pipeline.Run
import korrekt.pipeline.Settings
import korrekt.pipeline.Stages
import korrekt.pipeline.Step
import korrekt.pipeline.remove
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Where objects that can change meet function values, through the whole compiler, with the Viper translator and Silicon: what is
 * false on the JVM is rejected, for the one check that sees it, or refused, and the same code with a true claim is proved.
 *
 * A function value is a value like a number: an object holds it in a property, and whoever reads the property gets the value that
 * is there at that moment. A lambda that is a value never sees an object change: what it uses of one is read once, where the lambda
 * stands, and that is only right for what can never change. So the name of the object has to be a `val` too, which the frontend
 * does not ask.
 *
 * Ten places of that translation were made wrong, one at a time, and each makes a test here fail: the refusal of a lambda that
 * uses something of a `var` (left out; made for what stands in front of `::` as well; made only for the name itself and not for a
 * property of it), the two refusals of a function value in a property that this line took away (put back), the property that is
 * written down where Kotlin reads it, the type of a lambda that is asked for before anything else, the check of what a lambda
 * uses where it is created, and the translator's own two refusals that stand behind refusals of the frontend (a lambda with an
 * object as a parameter; a lambda that uses something which is no name and no property of one). No program gets to those two:
 * the last test pretends that the frontend let such a lambda through ([AsIfLifted]).
 */
class ViperObjectsAndFunctionsTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String, val work: File)

    /** Compiles [code] with the Viper backend. The errors as `line: first line of the message`; the first declaration is in line 3. */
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
        val options = more.toList() + listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core")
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

    /** The classes of the first two tests; the first function of a test is in line 7. */
    private val classes = """
            class Btn(var on: (Int) -> Int, var clicks: Int)
            class H(val f: (Int) -> Int, var n: Int)
            class K(val base: Int, var n: Int) { val f: (Int) -> Int = { x -> if (x in 0..10 && base in 0..10) x + base else 0 } }
            fun app(f: (Int) -> Int, x: Int): Int = f(x)
    """.trimIndent() + "\n"

    @Test fun `true claims about a function value in an object are proved`() {
        // What the JVM returns: 7; 17; 8; b.on(x); what b.on(1) was; 1; 1; 7; 5; 3. In `order` Kotlin reads the function before it
        // computes the argument, and the argument is the call that replaces the function. In `captured` and `initial` the object
        // changes between the creation of the lambda and its call. Each lambda that is a value is a function of its own in the report.
        val c = compile("objfun-true", classes + """
            fun first(): Int { ensures { r: Int -> r == 7 }; val b = Btn({ x: Int -> x }, 0); return b.on(7) }
            fun replaced(): Int { ensures { r: Int -> r == 17 }; val b = Btn({ x: Int -> x }, 0); val first = b.on; b.on = { x: Int -> 10 }; return first(7) + b.on(7) }
            fun count(@Exclusive b: Btn) { requires { b.clicks in 0..100 }; b.clicks = b.clicks + 1 }
            fun kept(): Int { ensures { r: Int -> r == 8 }; val b = Btn({ x: Int -> if (x in 0..10) x + 1 else 0 }, 0); count(@Exclusive b); return b.on(7) }
            fun click(@Exclusive b: Btn, x: Int): Int { requires { b.clicks in 0..100 }; ensures { r: Int -> r == b.on(x) && b.clicks == old(b.clicks) + 1 }; b.clicks = b.clicks + 1; return b.on(x) }
            fun set(@Exclusive b: Btn, f: (Int) -> Int): Int { ensures { r: Int -> r == old(b.on)(1) && b.on(1) == f(1) }; val v = b.on(1); b.on = f; return v }
            fun swap(@Exclusive b: Btn): Int { ensures { r: Int -> r == 1 && b.on(1) == 100 }; b.on = { x: Int -> 100 }; return 1 }
            fun order(): Int { ensures { r: Int -> r == 1 }; val b = Btn({ x: Int -> x }, 0); return b.on(swap(@Exclusive b)) }
            fun captured(): Int { ensures { r: Int -> r == 7 }; val h = H({ x: Int -> x }, 0); val g = { x: Int -> h.f(x) }; h.n = 5; return app(g, 7) }
            fun initial(): Int { ensures { r: Int -> r == 5 }; val k = K(2, 0); k.n = 9; return k.f(3) }
            fun loop(): Int { ensures { r: Int -> r == 3 }; val b = Btn({ x: Int -> 0 }, 0); var i = 0
                while (i < 3) { invariant { i in 0..3 && b.clicks == i && b.on(0) == i }; decreases { 3 - i }; val k = i + 1; b.on = { x: Int -> k }; b.clicks = b.clicks + 1; i++ }
                return b.on(0) }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("23 functions proved (23 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a false claim about a function value in an object is rejected for the check that sees it`() {
        val found = compile("objfun-false", classes + """
            fun first(): Int { ensures { r: Int -> r == 8 }; val b = Btn({ x: Int -> x }, 0); return b.on(7) }
            fun replaced(): Int { ensures { r: Int -> r == 20 }; val b = Btn({ x: Int -> x }, 0); val first = b.on; b.on = { x: Int -> 10 }; return first(7) + b.on(7) }
            fun count(@Exclusive b: Btn) { requires { b.clicks in 0..100 }; b.clicks = b.clicks + 1 }
            fun kept(): Int { ensures { r: Int -> r == 7 }; val b = Btn({ x: Int -> if (x in 0..10) x + 1 else 0 }, 0); count(@Exclusive b); return b.on(7) }
            fun reset(@Exclusive b: Btn) { b.on = { x: Int -> 0 } }
            fun lost(): Int { ensures { r: Int -> r == 5 }; val b = Btn({ x: Int -> 5 }, 0); reset(@Exclusive b); return b.on(7) }
            fun click(@Exclusive b: Btn, x: Int): Int { requires { b.clicks in 0..100 }; ensures { r: Int -> r == x }; b.clicks = b.clicks + 1; return b.on(x) }
            fun set(@Exclusive b: Btn, f: (Int) -> Int): Int { ensures { r: Int -> r == b.on(1) }; val v = b.on(1); b.on = f; return v }
            fun swap(@Exclusive b: Btn): Int { ensures { r: Int -> r == 1 && b.on(1) == 100 }; b.on = { x: Int -> 100 }; return 1 }
            fun order(): Int { ensures { r: Int -> r == 100 }; val b = Btn({ x: Int -> x }, 0); return b.on(swap(@Exclusive b)) }
            fun captured(): Int { ensures { r: Int -> r == 5 }; val h = H({ x: Int -> x }, 0); val g = { x: Int -> h.f(x) }; h.n = 5; return app(g, 7) }
            fun initial(): Int { ensures { r: Int -> r == 12 }; val k = K(2, 0); k.n = 9; return k.f(3) }
            fun loop(): Int { ensures { r: Int -> r == 4 }; val b = Btn({ x: Int -> 4 }, 0); var i = 0
                while (i < 3) { invariant { i in 0..3 && b.clicks == i }; decreases { 3 - i }; val k = i + 1; b.on = { x: Int -> k }; b.clicks = b.clicks + 1; i++ }
                return b.on(0) }
            class N(var f: ((Int) -> Int)?, var k: Int)
            fun missing(@Borrow n: N): Int = n.f!!(1)
            class Meter(var f: (Int) -> Int, var last: Int) { init { require(last >= 0 && f(0) == 0) } }
            fun breaks(@Exclusive m: Meter) { m.f = { x: Int -> 1 } }
        """.trimIndent()).errors
        assertEquals(listOf(
            // JVM: 7.
            "7: cannot prove in first: ensures of first",
            // JVM: 17. The function that was read before the property got another one is the one from before.
            "8: cannot prove in replaced: ensures of replaced",
            // JVM: 8. A function that is left alone by a call is the same function afterwards, and no other one.
            "10: cannot prove in kept: ensures of kept",
            // JVM: 0. A function that a call replaces without saying how is unknown afterwards.
            "12: cannot prove in lost: ensures of lost",
            // JVM: what b.on gives for x.
            "13: cannot prove in click: ensures of click",
            // JVM: what the function from before gives for 1; at the end b.on is f.
            "14: cannot prove in set: ensures of set",
            // JVM: 1. Kotlin reads the function before it computes the argument, so the function that `swap` puts in is not called.
            "16: cannot prove in order: ensures of order",
            // JVM: 7. The lambda uses h.f, which never changes; h.n does, and has nothing to do with it.
            "17: cannot prove in captured: ensures of captured",
            // JVM: 5.
            "18: cannot prove in initial: ensures of initial",
            // JVM: 3. The loop replaces the function, and its invariant says nothing about the new one.
            "19: cannot prove in loop: ensures of loop",
            // JVM: a NullPointerException for an object without a function.
            "23: cannot prove in missing: null check",
            // JVM: the object comes back with a function that its `init` check does not allow.
            "25: cannot prove in breaks: init check of m at the end",
        ), found)
    }

    @Test fun `a lambda that uses something of a var is refused`() {
        // On the JVM a lambda keeps the variable, and reads it when it is called: `stale` gives 7, `walk` the id of t.b, `inPlace`
        // 7, and `self` never returns, because g calls h.f, and h.f is g by then: a function value that calls itself with no
        // recursion in the program. The model reads `a.id` once, where the lambda stands. (The Lean backend proves all four.)
        fun no(name: String, path: String) = "outside the strict core: a function value can run at any time and in any thread, so it cannot use '$name', which is a 'var'; read '$path' into a 'val' first"
        val types = """
            class C(val id: Int, var n: Int)
            class H(val f: (Int) -> Int, var n: Int)
            class Two(var a: C, var b: C)
            data class P(val x: Int) { fun same(y: Int): Int = x }
            class Hold(val p: P, var k: Int)
            fun app(f: (Int) -> Int, x: Int): Int = f(x)
        """.trimIndent() + "\n"
        assertEquals(listOf("9: ${no("a", "a.id")}", "10: ${no("h", "h.f")}", "11: ${no("cur", "cur.id")}", "12: ${no("a", "a.id")}"), compile("objfun-var", types + """
            fun stale(): Int { ensures { r: Int -> r == 1 }; var a = C(1, 0); val g = { x: Int -> a.id }; a = C(7, 0); return app(g, 0) }
            fun self(): Int { ensures { r: Int -> r == 1 }; var h = H({ x: Int -> x }, 0); val g = { x: Int -> h.f(x) }; h = H(g, 0); return g(1) }
            fun walk(@Borrow t: Two): Int { ensures { r: Int -> r == t.a.id }; @Borrow var cur = t.a; val g = { x: Int -> cur.id }; cur = t.b; return app(g, 0) }
            fun inPlace(): Int { ensures { r: Int -> r == 1 }; return run { var a = C(1, 0); val g = { x: Int -> a.id }; a = C(7, 0); app(g, 0) } }
        """.trimIndent()).errors)
        // What is not refused, and is right: a `val` name of an object that changes afterwards (JVM: 1), a `val` that is a name for
        // a part which gets another object afterwards (JVM: 1, the name still means the first one), what stands in front of `::`,
        // which Kotlin reads where the reference stands (JVM: 1), and a lambda in a clause, which is created and called at the one
        // moment that the clause is about (JVM: 3; the Lean backend does not find that proof).
        val right = """
            fun fixed(): Int { ensures { r: Int -> r == ONE }; val a = C(1, 0); val g = { x: Int -> a.id }; a.n = 7; return app(g, 0) }
            fun named(): Int { ensures { r: Int -> r == ONE }; val t = Two(C(1, 0), C(2, 0)); @Borrow val cur = t.a; val g = { x: Int -> cur.id }; t.a = C(9, 0); return app(g, 0) }
            fun reference(): Int { ensures { r: Int -> r == ONE }; var h = Hold(P(1), 0); val g = h.p::same; h = Hold(P(7), 0); return app(g, 0) }
            fun inClause(): Int { ensures { r: Int -> r == THREE }; var a = C(0, 0); var i = 0
                while (i < 3) { invariant { i in 0..3 && app({ x: Int -> a.id }, 0) == i }; decreases { 3 - i }; a = C(i + 1, 0); i++ }
                return a.id }
        """.trimIndent()
        val c = compile("objfun-val", types + right.replace("ONE", "1").replace("THREE", "3"))
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("10 functions proved (10 automatically, 0 by hand)"), c.report)
        // The same four with what the JVM gives for the other reading: the object as it is at the end, the object that the part
        // is at the end, the value behind the name at the end, and the object from in front of the loop.
        assertEquals(listOf("9: cannot prove in fixed: ensures of fixed", "10: cannot prove in named: ensures of named", "11: cannot prove in reference: ensures of reference", "12: cannot prove in inClause: ensures of inClause"),
            compile("objfun-val", types + right.replace("r == ONE }; val a", "r == 7 }; val a").replace("r == ONE }; val t", "r == 9 }; val t").replace("r == ONE }; var h", "r == 7 }; var h").replace("THREE", "0")).errors)
    }

    @Test fun `a lambda that is given an object is refused with the words of the frontend`() {
        // On the JVM `changes` gives 9: the function value changes the object that it is given. The frontend refuses the type of
        // such a value where somebody asks for it, and nobody asks for the type of a lambda that is only a statement, or that only
        // has a name. Each is one error, the one that the Lean backend has. (It was two: the translator's own refusal of the
        // lambda came first, with the words of something that is not translated yet.)
        val no = "outside the strict core: a function value can only get and return immutable values, and bank.core.Acc is mutable; make the function that gets it 'inline'"
        assertEquals(listOf("4: $no", "5: $no"), compile("objfun-given", """
            class Acc(val id: Int, var n: Int)
            fun on(@Exclusive c: Acc, f: (Acc) -> Int): Int = f(c)
            fun changes(): Int { ensures { r: Int -> r == 0 }; val c = Acc(5, 0); on(@Exclusive c, fun(@Exclusive a: Acc): Int { a.n = 9; return 0 }); return c.n }
        """).errors)
        assertEquals(listOf("4: $no", "5: $no"), compile("objfun-given", """
            class Acc(val id: Int, var n: Int)
            fun named(): Int { ensures { r: Int -> r == 5 }; val f = fun(@Borrow a: Acc): Int { return a.id }; return 5 }
            fun alone(): Int { ensures { r: Int -> r == 5 }; fun(@Exclusive a: Acc): Int { a.n = 1; return a.id }; return 5 }
        """).errors)
    }

    @Test fun `old in the ensures of a lambda is the value when the lambda was called`() {
        // A lambda can name there what it is given and what it uses from around it, and none of that ever changes: `old(x)` is x.
        // JVM: arg(k) is k, used(k) is k, part(c) is c.id, whatever c.n is by then.
        val c = compile("objfun-old", """
            class Acc(val id: Int, var n: Int)
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun arg(k: Int): Int { ensures { r: Int -> r == k }; return apply({ x -> ensures { r: Int -> r == old(x) }; x }, k) }
            fun used(k: Int): Int { ensures { r: Int -> r == k }; return apply({ x -> ensures { r: Int -> r == old(k) }; k }, 0) }
            fun part(@Exclusive c: Acc): Int { ensures { r: Int -> r == c.id }; val g = { x: Int -> ensures { r: Int -> r == old(c.id) }; c.id }; c.n = 4; return apply(g, 0) }
        """)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("7 functions proved (7 automatically, 0 by hand)"), c.report)
        assertEquals(listOf(
            // JVM: k.
            "5: cannot prove in arg: ensures of arg",
            // JVM: the lambda returns 0, and promises x.
            "6: cannot prove in lies, lambda in line 6: ensures of the lambda",
            // JVM: k.
            "7: cannot prove in used: ensures of used",
            // JVM: c.id. `old(c.id)` is not the `n` of the object, at no time.
            "8: cannot prove in part: ensures of part",
        ), compile("objfun-old", """
            class Acc(val id: Int, var n: Int)
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun arg(k: Int): Int { ensures { r: Int -> r == k + 1 }; return apply({ x -> ensures { r: Int -> r == old(x) }; x }, k) }
            fun lies(k: Int): Int { return apply({ x -> ensures { r: Int -> r == old(x) }; 0 }, k) }
            fun used(k: Int): Int { ensures { r: Int -> r == 0 }; return apply({ x -> ensures { r: Int -> r == old(k) }; k }, 0) }
            fun part(@Exclusive c: Acc): Int { ensures { r: Int -> r == c.n }; val g = { x: Int -> ensures { r: Int -> r == old(c.id) }; c.id }; c.n = 4; return apply(g, 0) }
        """).errors)
        // What can change is refused in the lambda itself, in `old` like everywhere else in it.
        assertEquals(listOf("5: outside the strict core: a function value can run at any time and in any thread, so of 'c' it can only use what never changes, and 'n' is a 'var'; read it into a 'val' first"), compile("objfun-old", """
            class Acc(val id: Int, var n: Int)
            fun apply(f: (Int) -> Int, x: Int): Int = f(x)
            fun changed(@Exclusive c: Acc): Int { val g = { x: Int -> ensures { r: Int -> r == old(c.n) }; 0 }; c.n = 4; return apply(g, 0) }
        """).errors)
    }

    @Test fun `what a lambda uses of an object is checked where the lambda is created`() {
        // The function of the object has to be one that returns, which the type of the lambda's parameter for it says. That holds
        // for every object that a program can have, so no verdict shows that the check is written: this test reads the checks.
        // The property is read where the lambda stands, in front of the change of the object.
        val c = compile("objfun-uses", """
            class H(val f: (Int) -> Int, var n: Int)
            fun app(f: (Int) -> Int, x: Int): Int = f(x)
            fun later(@Exclusive h: H): Int { ensures { r: Int -> r == h.f(7) }; val g = { x: Int -> h.f(x) }; h.n = 5; return app(g, 7) }
        """)
        assertEquals(emptyList<String>(), c.errors)
        val checks = File(c.work, "checks.txt").readLines().map { it.substringAfterLast('\t').substringAfter(' ') }
        assertEquals(1, checks.count { it == "value that this lambda uses" }, checks.toString())
        val lines = File(c.work, "Gen.vpr").readLines()
        val method = lines.dropWhile { !it.startsWith("method k${'$'}bank${'$'}core${'$'}later${'$'}${'$'}proof(") }
        val read = method.indexOfFirst { "k${'$'}bank${'$'}core${'$'}H${'$'}${'$'}f${'$'}f(" in it && ":=" in it }
        val use = method.indexOfFirst { it.endsWith(" value that this lambda uses") }
        val change = method.indexOfFirst { "k${'$'}bank${'$'}core${'$'}H${'$'}${'$'}mk(" in it }
        assertTrue(read in 0 until use && use < change, "the property is read in line $read, checked in line $use, and the object changes in line $change")
    }

    @Test fun `a lambda in the initial value of a property cannot use a property that has no value yet`() {
        // On the JVM the lambda keeps the object: `K(0).f(1)` never returns, because f calls f, and `K2(10, 0).f(1)` is 10, because
        // g has its value when f is called. The model reads what a lambda uses where the lambda stands, and there is nothing to
        // read yet. (The Lean backend ends with an exception for both.)
        assertEquals(listOf("3: outside the strict core: property f of K is read before it has a value"), compile("objfun-initial", """
            class K(var m: Int) { val f: (Int) -> Int = { x -> f(x) } }
            fun calls(): Int { ensures { r: Int -> r == 1 }; val k = K(0); return k.f(1) }
        """).errors)
        assertEquals(listOf("3: outside the strict core: property g of K2 is read before it has a value"), compile("objfun-initial", """
            class K2(val a: Int, var m: Int) { val f: (Int) -> Int = { x -> g(x) }; val g: (Int) -> Int = { x -> a } }
            fun calls(): Int { ensures { r: Int -> r == 10 }; val k = K2(10, 0); return k.f(1) }
        """).errors)
    }

    @Test fun `a lambda that the frontend refuses today is refused by the translator too`() {
        // Two refusals of the translator stand behind refusals of the frontend, and no program gets to them: a lambda that is given
        // an object (the frontend refuses the type of such a value, and asks what the lambda does with the object), and a lambda that
        // uses something from around it which is no name and no property of one (the frontend puts nothing else there). They are for
        // the day on which the frontend lets such a lambda through, and that day is made here: [AsIfLifted] takes `asLambda0` for a
        // lambda that is given an object, and `asLambda1` for one that uses `k + 1` from around it. Nobody has shown what the JVM
        // does with such a lambda, so nothing may be written for it.
        val no = "outside the strict core: internal error: the Viper translator does not translate this yet: "
        assertEquals(listOf("4: ${no}a lambda that uses a mutable object", "6: ${no}a lambda that uses something from around it which is no name and no property of one"), compile("objfun-asif", """
            class Acc(val id: Int, var n: Int)
            fun asLambda0(@Borrow a: Acc): Int = a.id
            fun asLambda1(k: Int): Int = k
            fun user(k: Int): Int { requires { k in 0..10 }; val g = asLambda1(k + 1); return g }
        """, "set=pretend=lambdas").errors)
        // The same program as it is, without the pretence: three functions, and nothing is refused.
        val c = compile("objfun-asif", """
            class Acc(val id: Int, var n: Int)
            fun asLambda0(@Borrow a: Acc): Int = a.id
            fun asLambda1(k: Int): Int = k
            fun user(k: Int): Int { requires { k in 0..10 }; val g = asLambda1(k + 1); return g }
        """)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("3 functions proved (3 automatically, 0 by hand)"), c.report)
    }
}

/**
 * A frontend that lets through what today's frontend refuses, for the build that asks for it with `set=pretend=lambdas`. Every function
 * of the core with the name `asLambda` and a digit is then taken for a lambda that was a value in the first other function of the core,
 * and that uses as many of its parameters from around it as the digit says. This happens after the proofs are planned and before a
 * translator writes anything, and nothing else is changed: what such a build reports is what the translator says about such a lambda.
 * Found like every extension, by `META-INF/services`; without the setting it does nothing.
 */
class AsIfLifted : Extension {
    override fun extend(pipeline: Pipeline, settings: Settings) {
        if (settings["pretend"] != "lambdas") return
        pipeline.add(Stages.PLAN, object : Step {
            override val name = "pretended lambdas"
            override val needs = listOf(CORE)
            override fun run(run: Run) {
                val core = run[CORE]; val pretended = Regex("asLambda([0-9])")
                val owner = core.functions.first { !pretended.matches(it.name.asString()) }
                for (f in core.functions) pretended.matchEntire(f.name.asString())?.let { m ->
                    core.lambdas[f] = Lifted(owner, ((f.body as IrBlockBody).statements.last() as IrReturn).value, m.groupValues[1].toInt())
                }
            }
        })
    }
}
