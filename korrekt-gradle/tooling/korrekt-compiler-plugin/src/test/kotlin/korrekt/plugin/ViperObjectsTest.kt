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
 * Objects that can change through the whole compiler, with the Viper translator and Silicon: what is false on the JVM is rejected,
 * for the one check that sees it, and the same code with a true claim is proved.
 *
 * An object is a value in one Viper variable, and every change gives the variable a new value. Each false function here is proved,
 * or rejected for another check, when one line of that is wrong: that a property is read where Kotlin reads it and not behind a
 * later call, that a call writes the changed object back to the place it was lent from, that a part which the called function never
 * touches stays what it was, that a loop forgets the objects it changes and nothing else, that `old(...)` is the object as it was
 * given, and that an object whose `init` check does not hold is neither given back nor lent.
 */
class ViperObjectsTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String)

    /** Compiles [code] with the Viper backend. The errors as `line: first line of the message`; the first declaration is in line 3. */
    private fun compile(into: String, code: String): Compiled {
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
        val options = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core")
        K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(sources.path)
            destination = File(out, "$into/classes").path
            classpath = System.getProperty("korrekt.api")
            noStdlib = true; jvmTarget = "17"
            pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
            pluginOptions = options.map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
        })
        return Compiled(errors, File(out, "$into/report.txt").takeIf { it.exists() }?.readText() ?: "")
    }

    /** The classes and the functions that both tests call; the first function of a test is in line 14. */
    private val shared = """
            class Counter(var n: Int)
            class Pair2(var x: Int, var y: Int)
            class Acc(var bal: Int) { init { require(bal >= 0) } }
            class Shelf(var top: Counter?, val bottom: Counter)
            fun bump(@Exclusive c: Counter): Int { requires { c.n in 0..1000 }; ensures { r: Int -> c.n == old(c.n) + 1 && r == c.n * 2 }; c.n = c.n + 1; return c.n * 2 }
            fun setX(@Exclusive p: Pair2, v: Int) { ensures { p.x == v }; p.x = v }
            fun eat(@Unique c: Counter): Int { ensures { r: Int -> r == old(c.n) }; val k = c.n; c.n = 0; return k + c.n }
            fun inc(@Exclusive c: Counter): Int { if (c.n >= 1000) return -1; c.n = c.n + 1; return c.n }
            fun twice(): Int { val c = Counter(5); val x = inc(@Exclusive c); return x * 10 + inc(@Exclusive c) }
            fun put(@Exclusive a: Acc, k: Int) { requires { k in 0..1000 && a.bal <= 1000 }; ensures { a.bal == old(a.bal) + k }; a.bal = a.bal - 2000; a.bal = a.bal + 2000 + k }
    """

    @Test fun `true claims about objects are proved`() {
        // What the JVM returns: 104 (the 1 is read before the call makes it 2); 2; 8; 2; n * 100 + 2; -1 or 6; 67; 9; 0 if b > 0
        // and 1 if not (the variable is compared with null before it is assigned); 0 or 2. `put` breaks the `init` check of its
        // object on the way and gives it back whole.
        val c = compile("objects-true", shared + """
            fun order(): Int { ensures { r: Int -> r == 104 }; val c = Counter(1); return c.n * 100 + bump(@Exclusive c) }
            fun back(): Int { ensures { r: Int -> r == 2 }; val c = Counter(1); bump(@Exclusive c); return c.n }
            fun part(@Exclusive s: Shelf): Int { requires { s.bottom.n == 3 }; ensures { r: Int -> r == 8 && s.bottom.n == 4 }; return bump(@Exclusive s.bottom) }
            fun untouched(): Int { ensures { r: Int -> r == 2 }; val p = Pair2(1, 2); setX(@Exclusive p, 7); return p.y }
            fun looped(n: Int): Int { requires { n in 0..100 }; ensures { r: Int -> r == n * 100 + 2 }; val p = Pair2(0, 2); for (i in 0 until n) { invariant { p.x == i }; p.x = p.x + 1 }; return p.x * 100 + p.y }
            fun topOr(@Exclusive s: Shelf): Int { ensures { r: Int -> (s.top == null) == old(s.top == null) && (r == -1 || s.top != null && s.top!!.n == 6) }; @Exclusive val t = s.top; if (t == null) return -1; t.n = 6; return t.n }
            fun known(): Int { ensures { r: Int -> r == twice() && r == 67 }; return 67 }
            fun eaten(): Int { ensures { r: Int -> r == 9 }; val c = Counter(4); bump(@Exclusive c); return eat(c) + 4 }
            fun whole(b: Int): Int { ensures { r: Int -> r == (if (b > 0) 0 else 1) }; var c: Counter? = Counter(1); val was = (c == null) == (if (b > 0) { c = null; true } else false); return if (was) 1 else 0 }
            fun loopTop(@Exclusive s: Shelf): Int { ensures { r: Int -> r == 0 || r == 2 }; @Exclusive val t = s.top ?: return 0; for (i in 0 until 3) { invariant { s.top != null && (i == 0 || s.top!!.n == i - 1) }; t.n = i }; return t.n }
        """)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("17 functions proved (17 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a false claim about an object is rejected for the check that sees it`() {
        val found = compile("objects-false", shared + """
            fun order(): Int { ensures { r: Int -> r == 204 }; val c = Counter(1); return c.n * 100 + bump(@Exclusive c) }
            fun back(): Int { ensures { r: Int -> r == 1 }; val c = Counter(1); bump(@Exclusive c); return c.n }
            fun part(@Exclusive s: Shelf): Int { requires { s.bottom.n == 3 }; ensures { r: Int -> r == 8 && s.bottom.n == 3 }; return bump(@Exclusive s.bottom) }
            fun untouched(): Int { ensures { r: Int -> r == 1 }; val p = Pair2(1, 2); setX(@Exclusive p, 7); return p.x }
            fun looped(n: Int): Int { requires { n in 0..100 }; ensures { r: Int -> r == 2 }; val p = Pair2(0, 2); for (i in 0 until n) { invariant { p.x == i }; p.x = p.x + 1 }; return p.x * 100 + p.y }
            fun topOr(@Exclusive s: Shelf): Int { ensures { r: Int -> r == 6 }; s.top!!.n = 6; return s.top!!.n }
            fun known(): Int { ensures { r: Int -> r == twice() && r == 66 }; return 66 }
            fun eaten(): Int { ensures { r: Int -> r == 8 }; val c = Counter(4); bump(@Exclusive c); return eat(c) + 4 }
            fun below(@Exclusive a: Acc) { requires { a.bal <= 1000 }; a.bal = a.bal - 2000 }
            fun lend(@Exclusive a: Acc) { a.bal = -1; put(@Exclusive a, 1); a.bal = 0 }
            fun same(@Exclusive c: Counter) { requires { c.n in 0..10 }; ensures { c.n == old(c.n) }; c.n = c.n + 1 }
            fun whole(b: Int): Int { ensures { r: Int -> r == 1 }; var c: Counter? = Counter(1); val was = (c == null) == (if (b > 0) { c = null; true } else false); return if (was) 1 else 0 }
            fun loopTop(@Exclusive s: Shelf): Int { ensures { r: Int -> r == 0 || r == 2 }; @Exclusive val t = s.top ?: return 0; for (i in 0 until 3) { t.n = i }; return 2 }
        """).errors
        assertEquals(listOf(
            // JVM: 104. Read behind the call, the 1 would be a 2.
            "14: cannot prove in order: ensures of order",
            // JVM: 2, and 4 in the part that was lent: the call gives the object back as it is afterwards.
            "15: cannot prove in back: ensures of back", "16: cannot prove in part: ensures of part",
            // JVM: 7. setX says so; only what it never touches stays.
            "17: cannot prove in untouched: ensures of untouched",
            // JVM: n * 100 + 2. Behind the loop the object is not what it was in front of it.
            "18: cannot prove in looped: ensures of looped",
            // JVM: throws if there is no top.
            "19: cannot prove in topOr: null check",
            // JVM: 67, by the code of `twice` and of `inc`, which have no `ensures`.
            "20: cannot prove in known: ensures of known",
            // JVM: 9. The object that is handed over has the 5 that the call before left in it.
            "21: cannot prove in eaten: ensures of eaten",
            // An object goes back to the caller, and to a function that is lent it, only with its `init` check.
            "22: cannot prove in below: init check of a at the end", "12: cannot prove in lend: value of type bank.core.Acc",
            // JVM: one more than it was given.
            "24: cannot prove in same: ensures of same",
            // JVM: 0 if b > 0. Compared behind the assignment, the variable would be null, and the claim true. (The Lean backend proves it.)
            "25: cannot prove in whole: ensures of whole",
            // Nothing says that the loop leaves the top where it is, and a write to a part that is not there is none.
            "26: cannot prove in loopTop: null check",
        ), found)
    }

    @Test fun `what the translator does not say about an object is an error`() {
        // A case of a sealed class with a `var`: the frontend means to refuse it and lets a class that is no data class pass. The Lean
        // translator writes Lean that does not check, or proves that two such objects are equal. It is refused where the class is
        // declared, with the words of the frontend: its objects are no values.
        val found = compile("objects-refused", """
            sealed interface S
            class A(var x: Int) : S
            data object B : S
            fun cased(a: Int): Int { val v = A(a); v.x = 1; return v.x }
        """).errors
        assertEquals(listOf("4: outside the strict core: 'var x' is only possible in final classes that are not part of a sealed hierarchy"), found)
    }

    /** Classes whose properties get their first values from code, and functions that make such objects; the first of them is in line 14. */
    private val initial = """
            fun peek(@Borrow c: Counter): Int { ensures { r: Int -> r == c.n }; return c.n }
            class Sub(k: Int) { val s: Int = k.let { var t = it; t - (t++) }; var z: Int = 0 }
            class Ten(k: Int) { val s: Int = kotlin.run { var t = Counter(k); t.n * 10 + kotlin.run { t = Counter(9); t.n } }; var z: Int = 0 }
            class Seen(c: Counter) { val seen: Int = peek(@Borrow c); val new: Int = bump(Counter(seen)); var e: Int = eat(c) }
            class Ate(c: Counter) { val e: Int = eat(c); var z: Int = 0 }
            fun mk(k: Int): Ate { return Ate(Counter(k)) }
            fun seen(): Int { ensures { r: Int -> r == 51205 }; val w = Seen(Counter(5)); return w.seen * 10000 + w.new * 100 + w.e }
            fun ate(): Int { ensures { r: Int -> r == 5 }; val w = mk(1); val v = Ate(Counter(5)); return v.e }
    """

    // The initial values of the properties of a class are code that the JVM runs whenever an object is made. No statement of the
    // function that makes the object contains it, and the flow of that function has no place for anything in it.

    @Test fun `an initial value of a property that writes to an object is refused`() {
        // JVM: 6, 6 and 9. The call that counts the object up was translated without the write of the object back to its place: the
        // property got the object from before the call, and each of these claims was proved. (The Lean backend proves the first two.)
        val found = compile("objects-initial-writes", shared + """
            class Wrap(c: Counter) { val got: Int = bump(@Exclusive c); var d: Counter = c }
            class Own(c: Counter) { var d: Counter = c; val got: Int = bump(@Exclusive d) }
            class Made(k: Int) { var d: Counter = Counter(k).also { it.n = 9 } }
            fun wrap(): Int { ensures { r: Int -> r == 5 }; val w = Wrap(Counter(5)); return w.d.n }
            fun own(): Int { ensures { r: Int -> r == 5 }; val w = Own(Counter(5)); return w.d.n }
            fun made(): Int { ensures { r: Int -> r == 5 }; val w = Made(5); return w.d.n }
        """).errors
        val refused = "this is not supported yet; make the change in the function that creates the"
        assertEquals(listOf(
            "14: outside the strict core: an initial value of a property cannot lend an object to bump, which may change it: $refused Wrap",
            "15: outside the strict core: an initial value of a property cannot lend an object to bump, which may change it: $refused Own",
            "16: outside the strict core: an initial value of a property cannot assign to a property of an object: $refused Made",
        ), found)
    }

    @Test fun `an initial value that only reads objects is translated, with every read where Kotlin makes it`() {
        // JVM: 1 - 1 = 0 (the variable is read before `t++` counts it up); 1 * 10 + 9 = 19 (the object is read before the variable gets
        // another one); 5, 12 and 5 for an object that is lent for reading, a new one that is lent for changing, and one that is
        // handed over. `mk` is one expression that makes an object whose initial value hands its argument on: a clause cannot say
        // that, and the class was left as one that is being made, so the code of `mk` "created another Ate, without end".
        val c = compile("objects-initial-true", shared + initial + """
            fun sub(): Int { ensures { r: Int -> r == 0 }; return Sub(1).s }
            fun ten(): Int { ensures { r: Int -> r == 19 }; return Ten(1).s }
        """)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("13 functions proved (13 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a read in an initial value that is taken late is rejected`() {
        // 1 and 99 are what the two values are when the variable is read behind the assignment. Both were proved: whether a statement
        // changes what it reads was asked for the statement that makes the object, which does not contain the initial values.
        val found = compile("objects-initial-false", shared + initial + """
            fun sub(): Int { ensures { r: Int -> r == 1 }; return Sub(1).s }
            fun ten(): Int { ensures { r: Int -> r == 99 }; return Ten(1).s }
        """).errors
        assertEquals(listOf("23: cannot prove in sub: ensures of sub", "24: cannot prove in ten: ensures of ten"), found)
    }

    /** Functions whose callers know what they compute from the claim that the translator writes for one expression; the first line is 14. */
    private val computed = """
            class Abs(c: Int) { val x: Int = c.let { if (it > 0) it else 0 - it }; var z: Int = 0 }
            class Ate(c: Counter) { val e: Int = eat(c); var z: Int = 0 }
            fun mk(k: Int): Ate { return Ate(Counter(k)) }
            fun given(@Unique c: Counter): Int = eat(c)
            fun two(k: Int, j: Int): Int { requires { k in -100..100 && j in -100..100 }; return Abs(k).x * 1000 + Abs(j).x }
    """

    @Test fun `what one expression computes is known when it hands an object on and when it makes two objects of a class`() {
        // JVM: 7, 5 and 3004. A call that keeps an object has a value that a claim can name. And the initial value of `x` has two ways:
        // the second way of `Abs(k)` is translated behind everything that follows the first one, `Abs(j)` included, and read `j`.
        val c = compile("objects-computed-true", shared + computed + """
            fun made(): Int { ensures { r: Int -> r == 7 }; val w = mk(7); return w.e }
            fun handed(): Int { ensures { r: Int -> r == 5 }; return given(Counter(5)) }
            fun both(): Int { ensures { r: Int -> r == 3004 }; return two(-3, 4) }
        """)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("13 functions proved (13 automatically, 0 by hand)"), c.report)
    }

    @Test fun `what one expression computes is nothing else`() {
        // Nothing but these three: `two` in particular is proved, so its callers do not start from a claim that contradicts itself.
        val found = compile("objects-computed-false", shared + computed + """
            fun made(): Int { ensures { r: Int -> r == 8 }; val w = mk(7); return w.e }
            fun handed(): Int { ensures { r: Int -> r == 6 }; return given(Counter(5)) }
            fun both(): Int { ensures { r: Int -> r == 4004 }; return two(-3, 4) }
        """).errors
        assertEquals(listOf("20: cannot prove in made: ensures of made", "21: cannot prove in handed: ensures of handed", "22: cannot prove in both: ensures of both"), found)
    }
}
