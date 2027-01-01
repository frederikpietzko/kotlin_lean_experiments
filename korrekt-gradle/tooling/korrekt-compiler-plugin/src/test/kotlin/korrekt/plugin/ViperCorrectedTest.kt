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
 * Errors that the Viper backend had copied from the Lean backend on purpose, so that both said the same, and that are corrected in
 * it now: true programs that were rejected or refused, messages that were not true, and one exception. Each test has the program
 * that is true on the JVM and has to be proved, and the program that would be proved if the correction went too far. What the JVM
 * says is in the comments; the Lean backend still says what is quoted there.
 */
class ViperCorrectedTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String)

    /** Compiles [text] as Core.kt with the Viper backend. The errors as `line: first line of the message`, the lines counted behind [head]. */
    private fun compile(into: String, text: String, first: String = head): Compiled {
        val errors = mutableListOf<String>(); val before = first.count { it == '\n' }
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.line - before}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        File(sources, "Core.kt").writeText(first + text.trimIndent() + "\n")
        // A function of a core with a `contract { }` of Kotlin is refused now, whatever it says (ViperGuardsTest). The programs here that have one
        // are for the checks behind that guard, so they are compiled as if nobody saw the contract ([AsIfUnseen]).
        val options = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core",
            "set=pretend=contracts".takeIf { "contract {" in text })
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
    private fun proved(count: Int, into: String, text: String, first: String = head) {
        val c = compile(into, text, first)
        assertEquals(emptyList<String>(), c.errors); assertTrue(c.report.startsWith("$count functions proved ($count automatically, 0 by hand)"), c.report)
    }
    private fun rejected(into: String, text: String, vararg errors: String, first: String = head) {
        val c = compile(into, text, first)
        assertEquals(errors.toList(), c.errors); assertEquals("", c.report)
    }

    /** The Lean backend writes `False` for the whole `if`, and rejects every function of the first program but `twice` and `useMiddle`. */
    @Test fun `a branch that throws in front of the others leaves the claim to the others`() {
        // JVM: same(4) is 4, twice(4) is 8, middle(7) is 2, useMiddle(7) is 2, inClause(3) is 3, negated(3) is 3, g(null) is 7, g(3) is 3.
        proved(7, "corrected-branch-true", """
            fun same(x: Int): Int { requires { x >= 0 }; return if (x < 0) error("no") else x }
            fun twice(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> r == 2 * x }; return same(x) + same(x) }
            fun middle(x: Int): Int { requires { x != 5 }; return when { x < 5 -> 1; x == 5 -> error("five"); else -> 2 } }
            fun useMiddle(x: Int): Int { requires { x > 5 }; ensures { r: Int -> r == 2 }; return middle(x) }
            fun inClause(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> (if (x < 0) error("no") else r) == x }; return x }
            fun negated(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> !((if (x < 0) error("no") else r) < 0) }; return x }
            fun g(x: Int?): Int {
                requires { x == null || x in 0..10 }
                ensures { r: Int -> if (x == null) r == 7 else r == x }
                var i = 0
                while (i < (x ?: return 7)) { invariant { i >= 0 && (x == null || i <= x) }; decreases { 10 - i }; i = i + 1 }
                return i
            }
        """)
        // JVM: same(-1) throws; twice(3) is 6; the clauses of five and notFive throw for x = -1; pos(-1) throws, so the clause of bad
        // does for x = -1; g(3) is 3. Where the branch that throws is taken, a clause is no claim that holds.
        rejected("corrected-branch-false", """
            fun same(x: Int): Int { return if (x < 0) error("negative") else x }
            fun twice(x: Int): Int { requires { x in 0..100 }; ensures { r: Int -> r == same(x) + x + 1 }; return x + x }
            fun five(x: Int): Int { ensures { r: Int -> (if (x < 0) error("no") else r) >= 0 }; return 5 }
            fun notFive(x: Int): Int { ensures { r: Int -> !((if (x < 0) error("no") else r) < 0) }; return 5 }
            fun pos(x: Int): Int { requires { x >= 0 }; return if (x < 0) error("no") else x }
            fun bad(x: Int): Int { ensures { r: Int -> r == pos(x) }; return x }
            fun g(x: Int?): Int {
                requires { x == null || x in 0..10 }
                ensures { r: Int -> if (x == null) r == 7 else r == x + 1 }
                var i = 0
                while (i < (x ?: return 7)) { invariant { i >= 0 && (x == null || i <= x) }; decreases { 10 - i }; i = i + 1 }
                return i
            }
        """, "1: cannot prove in same: error", "2: cannot prove in twice: ensures of twice", "3: cannot prove in five: ensures of five", "4: cannot prove in notFive: ensures of notFive",
            "6: cannot prove in bad: ensures of bad", "9: cannot prove in g: ensures of g")
    }

    /** The Lean backend takes the number of the last branch, whatever the conditions say: it rejects `gap`, and its Lean for `down` and `three` is none. */
    @Test fun `a measure with branches is the number of the branch that is taken`() {
        // JVM: gap(2, 9) is 0, down(3) is 0, three(-4) is 0, walk(3, true) is 10, walk(3, false) is 0.
        proved(4, "corrected-measure-true", """
            fun gap(a: Int, b: Int): Int {
                requires { a >= 0 && b >= 0 && a <= 1000 && b <= 1000 }
                ensures { r: Int -> r == 0 }
                decreases { if (a > b) a - b else b - a }
                return if (a > b) gap(a - 1, b) else if (b > a) gap(a, b - 1) else 0
            }
            fun down(n: Int): Int { ensures { r: Int -> r == 0 }; decreases { if (n > 0) n else 0 }; return if (n <= 0) 0 else down(n - 1) }
            fun three(n: Int): Int {
                requires { n >= -1000 && n <= 1000 }
                ensures { r: Int -> r == 0 }
                decreases { when { n > 0 -> n; n < 0 -> -n; else -> 0 } }
                return if (n > 0) three(n - 1) else if (n < 0) three(n + 1) else 0
            }
            fun walk(from: Int, up: Boolean): Int {
                requires { from >= 0 && from <= 10 }
                ensures { r: Int -> r >= 0 && r <= 10 }
                var i = from
                while (if (up) i < 10 else i > 0) { invariant { i >= 0 && i <= 10 }; decreases { if (up) 10 - i else i }; if (up) i = i + 1 else i = i - 1 }
                return i
            }
        """)
        // JVM: gap(2, 1) never ends. down(3) and last(7) end, but not by these measures: 7 for every n > 0, and 100 for 7 and for 6
        // (the number of the last branch alone does get smaller there). walk(3, false) never ends.
        rejected("corrected-measure-false", """
            fun gap(a: Int, b: Int): Int {
                requires { a >= 0 && b >= 0 && a <= 1000 && b <= 1000 }
                decreases { if (a > b) a - b else b - a }
                return if (a > b) gap(a, b) else if (b > a) gap(a, b - 1) else 0
            }
            fun down(n: Int): Int { decreases { if (n > 0) 7 else 0 }; return if (n <= 0) 0 else down(n - 1) }
            fun last(n: Int): Int { decreases { if (n > 5) 100 else n }; return if (n <= 0) 0 else last(n - 1) }
            fun walk(from: Int, up: Boolean): Int {
                requires { from >= 0 && from <= 10 }
                var i = from
                while (if (up) i < 10 else i > 0) { invariant { i >= 0 && i <= 10 }; decreases { if (up) 10 - i else i }; if (up) i = i + 1 else i = i + 0 }
                return i
            }
        """, "1: cannot prove in gap: obligation", "6: cannot prove in down: obligation", "7: cannot prove in last: obligation", "8: cannot prove in walk: obligation")
    }

    /** The Lean backend looks for the name of the hierarchy in the text of each type: it refuses the first two programs with the message of the last one. */
    @Test fun `a case to start from is asked from the types`() {
        // JVM: width(A(Shape(3))) is 3, made() is 3. The name `S` is the beginning of the name `Shape`.
        proved(2, "corrected-start-name", """
            data class Shape(val n: Int)
            sealed class S
            data class A(val p: Shape) : S()
            data class B(val q: Shape) : S()
            fun width(s: S): Int { return when (s) { is A -> s.p.n; is B -> s.q.n } }
            fun made(): Int { ensures { r: Int -> r == 3 }; return width(A(Shape(3))) }
        """)
        // JVM: N(null) is a value. one(N(null)) is 1, depth(N(N(null))) is 2, first() is N(null), differ() is false.
        val nullable = """
            sealed class S
            data class N(val next: S?) : S()
            fun depth(s: S): Int {
                ensures { r: Int -> CLAIM }
                decreases { s }
                return when (s) { is N -> { val n = s.next; if (n == null) 1 else { val d = depth(n); if (d < 1000) d + 1 else d } } }
            }
        """
        proved(4, "corrected-start-null", nullable.replace("CLAIM", "r >= 1") + """
            fun one(s: S): Int { ensures { r: Int -> r == 1 }; return 1 }
            fun first(): S { ensures { r: S -> r == N(null) }; return N(null) }
            fun differ(): Boolean { ensures { r: Boolean -> !r }; return N(null) == N(N(null)) }
        """)
        // JVM: depth(N(N(null))) is 2, one(N(null)) is 1, same(N(null), N(N(null))) is false, loop(N(null)) never ends.
        rejected("corrected-start-null-false", nullable.replace("CLAIM", "r == 1") + """
            fun one(s: S): Int { ensures { r: Int -> r == 2 }; return 1 }
            fun same(a: S, b: S): Boolean { ensures { r: Boolean -> r }; return a == b }
            fun loop(s: S): Int { decreases { s }; return loop(s) }
        """, "4: cannot prove in depth: ensures of depth", "9: cannot prove in one: ensures of one", "10: cannot prove in same: ensures of same", "11: cannot prove in loop: obligation")
        // No value of S can be built, and lie() is 1 on the JVM. The axioms of such a type contradict each other.
        rejected("corrected-start-none", """
            sealed class S
            data class N(val next: S) : S()
            data class M(val a: S, val n: Int, val b: S?) : S()
            fun lie(): Int { ensures { r: Int -> r == 2 }; return 1 }
        """, "1: outside the strict core: S has no case to start from")
    }

    /** The Lean backend says that a measure is needed where there are two, and refuses the condition as if it were a clause (`only 'val' is allowed inside a contract clause`). */
    @Test fun `a refusal says what is wrong`() {
        rejected("corrected-two-measures", """
            fun down(n: Int): Int { requires { n >= 0 }; decreases { n }; decreases { n + 1 }; return if (n == 0) 0 else down(n - 1) }
            fun count(): Int {
                var i = 0
                while (i < 3) {
                    decreases { 3 - i }
                    decreases { 7 }
                    i = i + 1
                }
                return i
            }
        """, "6: outside the strict core: more than one 'decreases' clause; a loop has one measure", "1: outside the strict core: more than one 'decreases' clause; a function has one measure")
        // The same with one measure each. JVM: down(3) is 0, count() is 3.
        proved(2, "corrected-one-measure", """
            fun down(n: Int): Int { requires { n >= 0 }; ensures { r: Int -> r == 0 }; decreases { n }; return if (n == 0) 0 else down(n - 1) }
            fun count(): Int { ensures { r: Int -> r == 3 }; var i = 0; while (i < 3) { invariant { i >= 0 && i <= 3 }; decreases { 3 - i }; i = i + 1 }; return i }
        """)
        // JVM: count() is 4.
        rejected("corrected-condition", """
            fun count(): Int { ensures { r: Int -> r == 4 }; var x = 0; while (x++ < 3) { invariant { x >= 1 && x <= 3 }; decreases { 3 - x } }; return x }
        """, "1: outside the strict core: the condition of a loop without 'break' changes a variable, so what holds when the loop has ended cannot be said; make the change in the body, and leave the loop with 'break'")
        // With a `break` nothing is said about the condition, and the invariant has to hold with what the condition did. JVM: count() is 4.
        rejected("corrected-condition-break", """
            fun count(): Int { ensures { r: Int -> r <= 3 }; var x = 0; while (x++ < 3) { invariant { x >= 0 && x <= 3 }; decreases { 3 - x }; if (x > 100) break }; return x }
        """, "1: cannot prove in count: invariant")
    }

    /** The Lean backend reads the counter itself as the value: its Lean for `zero` and `last` is none. This backend did not translate the loop at all. */
    @Test fun `the variable of a for loop that is declared as a number or null is the counter`() {
        // JVM: zero(5) is 0, count(5) is 5, last(4) is 3.
        val loops = """
            fun zero(n: Int): Int { requires { n >= 0 && n <= 10 }; ensures { r: Int -> ZERO }; var s = 0; for (i: Int? in 0 until n) { invariant { s >= 0 && s <= 0 }; if (i == null) s = s + 1 }; return s }
            fun count(n: Int): Int { requires { n >= 0 && n <= 10 }; ensures { r: Int -> COUNT }; var s = 0; for (i: Int? in 0 until n) { invariant { s == i }; s = s + 1 }; return s }
            fun last(n: Int): Int { requires { n >= 1 && n <= 10 }; ensures { r: Int -> LAST }; var s = 0; for (i: Int? in 0 until n) { invariant { (i == 0 && s == 0) || s + 1 == i }; s = i ?: 77 }; return s }
        """
        proved(3, "corrected-for-true", loops.replace("ZERO", "r == 0").replace("COUNT", "r == n").replace("LAST", "r == n - 1"))
        rejected("corrected-for-false", loops.replace("ZERO", "r == 1").replace("COUNT", "r == n + 1").replace("LAST", "r == 77"),
            "1: cannot prove in zero: ensures of zero", "2: cannot prove in count: ensures of count", "3: cannot prove in last: ensures of last")
    }

    /** The Lean backend refuses the loop (`this expression is not supported in a contract clause`), and its Lean for the variable is none. This backend did not translate any of the three. */
    @Test fun `a condition that never has a value is the end of the way`() {
        // JVM: asCondition(3) is 3, whileNever(3) is 3; asCondition(-1) and whileNever(-1) throw.
        val never = """
            fun asCondition(x: Int): Int { GIVEN; ensures { r: Int -> r == x }; if (x < 0) { if (error("no")) return 1 }; return x }
            fun whileNever(x: Int): Int { GIVEN; ensures { r: Int -> r == x }; if (x < 0) { while (error("no")) { decreases { 0 } } }; return x }
        """
        proved(2, "corrected-never-true", never.replace("GIVEN", "requires { x >= 0 }"))
        rejected("corrected-never-false", never.replace("GIVEN", "requires { x >= -5 }"), "1: cannot prove in asCondition: error", "2: cannot prove in whileNever: error")
        // What comes behind such a loop is not proved by it. JVM: after(3) is 3.
        rejected("corrected-never-after", """
            fun after(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r == 99 }; if (x < 0) { while (error("no")) { decreases { 0 } } }; return x }
        """, "1: cannot prove in after: ensures of after")
        rejected("corrected-never-val", """
            fun declared(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r == x }; if (x < 0) { val n: Nothing = error("no") }; return x }
        """, "1: outside the strict core: type kotlin.Nothing is not a core type (core data consists of core classes, Int, Long, Boolean and String)")
        // A function of the core that never returns is refused where it is declared, and a variable that its call gives a value has
        // no second error, as with the Lean backend.
        rejected("corrected-never-call", """
            fun never(a: Int): Nothing { error("no") }
            fun called(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r == x }; if (x < 0) { val n: Nothing = never(x) }; return x }
        """, "1: outside the strict core: type kotlin.Nothing is not a core type (core data consists of core classes, Int, Long, Boolean and String)")
    }

    /**
     * `x!!` with the type Nothing. The Lean backend writes the value of `x` there: its Lean for the first program is none, and it
     * proves `asArgument` and `toNullable` of the last one, which throw on the JVM. This backend wrote the same: a Viper that does
     * not check for the first program, and a proof of `asArgument`.
     */
    @Test fun `a null check on what the compiler takes for null never has a value`() {
        // JVM: known(3) is 0, used(3) is 0.
        val smart = """
            fun known(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 || x == null }; if (x == null) { val y: Int? = x!!; return 1 }; return 0 }
            fun used(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 || x == null }; if (x == null) { val y: Int? = x!!; return if (y == null) 1 else 2 }; return 0 }
        """
        proved(2, "corrected-bang-true", smart.replace("GIVEN", "requires { x != null }"))
        // JVM: known(null) and used(null) throw NullPointerException.
        rejected("corrected-bang-false", smart.replace("GIVEN", "requires { x == null || x > 0 }"), "1: cannot prove in known: null check", "2: cannot prove in used: null check")
        // A contract that is a lie, which the compiler believes: behind it `x!!` has the type Nothing, and the JVM throws
        // KotlinNothingValueException for asArgument(3) and toNullable(3). Where `x!!` has the type Int, it is the value: toPlain(3) is 3.
        val lie = "@file:OptIn(kotlin.contracts.ExperimentalContracts::class)\n" + head + "import kotlin.contracts.*\n"
        rejected("corrected-bang-lie", """
            fun lie(x: Int?): Boolean { contract { returns(true) implies (x == null) }; return true }
            fun same(a: Int): Int { return a }
            fun asArgument(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) return same(x!!); return 0 }
            fun toNullable(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val y: Int? = x!!; return 1 }; return 0 }
            fun toPlain(x: Int?): Int { requires { x != null }; ensures { r: Int -> r == x }; if (lie(x)) { val y: Int = x!!; return y }; return 0 }
        """, "3: cannot prove in asArgument: null check", "4: cannot prove in toNullable: null check", first = lie)
        // A property that is read from such a `!!`: the code that reads gets a value and never runs. JVM: each is 1 for an object.
        val read = """
            class Acc(var n: Int)
            data class Box(val n: Int)
            fun ofObject(@Borrow a: Acc?): Int { GIVEN; ensures { r: Int -> r == 1 }; if (a == null) { val n = a!!.n; return n }; return 1 }
            fun ofValue(a: Box?): Int { GIVEN; ensures { r: Int -> r == 1 }; if (a == null) return a!!.n; return 1 }
        """
        proved(2, "corrected-bang-read-true", read.replace("GIVEN", "requires { a != null }"))
        // JVM: each throws NullPointerException for null.
        rejected("corrected-bang-read-false", read.replace("GIVEN", "requires { true }"), "3: cannot prove in ofObject: null check", "4: cannot prove in ofValue: null check")
        // The lie again. JVM: viaPlace(Acc(3)), viaValue(Box(3)) and viaGiven(Acc(3)) throw KotlinNothingValueException. This backend
        // proved all three, as the Lean backend does.
        rejected("corrected-bang-read-lie", """
            class Acc(var n: Int)
            data class Box(val n: Int)
            fun lieA(@Borrow a: Acc?): Boolean { contract { returns(true) implies (a == null) }; return true }
            fun lieB(a: Box?): Boolean { contract { returns(true) implies (a == null) }; return true }
            fun take(@Unique a: Acc): Int { return a.n }
            fun viaPlace(@Borrow a: Acc?): Int { requires { a != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lieA(@Borrow a)) return a!!.n; return 0 }
            fun viaValue(a: Box?): Int { requires { a != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lieB(a)) return a!!.n; return 0 }
            fun viaGiven(@Unique a: Acc?): Int { requires { a != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lieA(@Borrow a)) return take(a!!); return 0 }
        """, "6: cannot prove in viaPlace: null check", "7: cannot prove in viaValue: null check", "8: cannot prove in viaGiven: null check", first = lie)
    }

    /** The Lean backend takes every function whose name ends in `compareTo` for the comparison of two numbers, and refuses the first two programs. */
    @Test fun `a compareTo of the program is a function like any other`() {
        // JVM: before(Box(1), Box(2)), below(Box(1), Box(2)) and claimed(Box(1), Box(2)) are true; with Box(2) and Box(2) all are false.
        val boxes = """
            data class Box(val v: Int) { operator fun compareTo(o: Box): Int { return if (v < o.v) -1 else if (v > o.v) 1 else 0 } }
            fun compareTo(a: Box, b: Box): Int { return if (a.v < b.v) -1 else if (a.v > b.v) 1 else 0 }
            fun before(a: Box, b: Box): Boolean { ensures { r: Boolean -> r == (a.v LESS b.v) }; return compareTo(a, b) < 0 }
            fun below(a: Box, b: Box): Boolean { ensures { r: Boolean -> r == (a.v LESS b.v) }; return a < b }
            fun claimed(a: Box, b: Box): Boolean { ensures { r: Boolean -> r == (a < b) }; return a.v LESS b.v }
        """
        proved(5, "corrected-compare-true", boxes.replace("LESS", "<"))
        rejected("corrected-compare-false", boxes.replace("LESS", "<="), "3: cannot prove in before: ensures of before", "4: cannot prove in below: ensures of below", "5: cannot prove in claimed: ensures of claimed")
        // The `compareTo` that an enum class has from Kotlin's Enum, and the one of String, are no functions of the program.
        rejected("corrected-compare-library", """
            enum class Color { RED, GREEN }
            fun early(a: Color, b: Color): Boolean { return a < b }
            fun words(a: String, b: String): Boolean { return a < b }
        """, "2: outside the strict core: only Int and Long can be compared with <", "3: outside the strict core: only Int and Long can be compared with <")
    }

    /** With the Lean backend the compilation ends with an exception of the check of ownership (`Index 0 out of bounds for length 0`). */
    @Test fun `the constants of an enum class as a list are refused with a message`() {
        // JVM: count() is 2.
        rejected("corrected-entries", """
            enum class Color { RED, GREEN }
            fun count(): Int { ensures { r: Int -> r == 2 }; return Color.entries.size }
        """, "2: outside the strict core: Color.entries is outside the core subset: the constants of an enum class as a list are no value of the core")
    }

    /** The Lean backend proves `wide`, because Lean makes the argument an `Option` by itself; its Lean for `narrow` is none. This backend refused all three. */
    @Test fun `a function under the name of a narrower one is called as what it is`() {
        // JVM, with g = { it ?: 5 } and, for narrow, g = { it + 1 }: all three claims are true.
        proved(3, "corrected-wide-true", """
            fun wide(g: (Int?) -> Int): Int { ensures { r: Int -> g.let { f: (Int) -> Int -> f(0) == f(0) } }; return 1 }
            fun wideSame(g: (Int?) -> Int): Int { ensures { r: Int -> g.let { f: (Int) -> Int -> f(0) == g(0) } }; return 1 }
            fun narrow(g: (Int) -> Int): Int { ensures { r: Int -> g.let { f: (Int) -> Int? -> f(0) != null } }; return 1 }
        """)
        // JVM, with g = { it ?: 5 }: f(0) is 0, g(null) is 5, and f(1) is 1.
        rejected("corrected-wide-false", """
            fun wideNull(g: (Int?) -> Int): Int { ensures { r: Int -> g.let { f: (Int) -> Int -> f(0) == g(null) } }; return 1 }
            fun wideOther(g: (Int?) -> Int): Int { ensures { r: Int -> g.let { f: (Int) -> Int -> f(0) == f(1) } }; return 1 }
        """, "1: cannot prove in wideNull: ensures of wideNull", "2: cannot prove in wideOther: ensures of wideOther")
    }

    private val contracts = "@file:OptIn(kotlin.contracts.ExperimentalContracts::class)\n" + head + "import kotlin.contracts.*\n"

    /**
     * `x ?: return 7` where the compiler takes `x` for null has the type Nothing, and the compiler believes a `contract { }` that
     * nobody checks. This backend read the value of `x` there, as the Lean backend does, and proved every function of the second
     * program but `assigned`. (Without the check in `expr`, or the first case of `returning` for `returned`, it does again.)
     */
    @Test fun `what the compiler takes for impossible gives no value to the code`() {
        // JVM: each is 7 for null and the value of x for a number; asCondition and asBound are 7 for null and 0 else; thrown(3) is 0.
        proved(10, "corrected-impossible-true", """
            fun same(a: Int): Int { return a }
            data class Box(val n: Int)
            fun asValue(x: Int?): Int { ensures { r: Int -> if (x == null) r == 7 else r == x }; if (x == null) { val y: Int = x ?: return 7; return y }; return x }
            fun asArgument(x: Int?): Int { ensures { r: Int -> if (x == null) r == 7 else r == x }; if (x == null) { return same(x ?: return 7) }; return x }
            fun thrown(x: Int?): Int { requires { x != null }; ensures { r: Int -> r == 0 }; if (x == null) { val y: Int = x ?: error("no"); return y }; return 0 }
            fun toNullable(x: Int?): Int { ensures { r: Int -> if (x == null) r == 7 else r == x }; if (x == null) { val y: Int? = x ?: return 7; return y ?: 9 }; return x }
            fun returned(x: Int?): Int { ensures { r: Int -> if (x == null) r == 7 else r == x }; if (x == null) { return (x ?: return 7) }; return x }
            fun built(x: Int?): Int { ensures { r: Int -> if (x == null) r == 7 else r == x }; if (x == null) { return Box(x ?: return 7).n }; return x }
            fun assigned(x: Int?): Int { ensures { r: Int -> if (x == null) r == 7 else r == x }; if (x == null) { var y = 1; y = x ?: return 7; return y }; return x }
            fun asCondition(b: Boolean?): Int { ensures { r: Int -> if (b == null) r == 7 else r == 0 }; if (b == null) { if (b ?: return 7) return 1; return 2 }; return 0 }
            fun asBound(x: Int?): Int { ensures { r: Int -> if (x == null) r == 7 else r == 0 }; if (x == null) { for (k in 0 until (x ?: return 7)) { } }; return 0 }
        """)
        // JVM: every function from asValue on throws a ClassCastException for 3 (for true), but assigned(3), which is 3: the
        // compiler writes no cast for an assignment. That one is rejected with the others.
        rejected("corrected-impossible-lie", """
            fun lie(x: Int?): Boolean { contract { returns(true) implies (x == null) }; return true }
            fun lieQ(b: Boolean?): Boolean { contract { returns(true) implies (b == null) }; return true }
            fun same(a: Int): Int { return a }
            data class Box(val n: Int)
            fun asValue(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val y: Int = x ?: return 7; return y }; return 0 }
            fun asArgument(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { return same(x ?: return 7) }; return 0 }
            fun thrown(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val y: Int = x ?: error("no"); return y }; return 0 }
            fun toNullable(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val y: Int? = x ?: return 7; return y ?: 9 }; return 0 }
            fun returned(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { return (x ?: return 7) }; return 0 }
            fun built(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { return Box(x ?: return 7).n }; return 0 }
            fun assigned(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { var y = 1; y = x ?: return 7; return y }; return 0 }
            fun asCondition(b: Boolean?): Int { requires { b != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lieQ(b)) { if (b ?: return 7) return 1; return 2 }; return 0 }
            fun asBound(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { for (k in 0 until (x ?: return 7)) { } }; return 0 }
        """, *listOf("asValue", "asArgument", "thrown", "toNullable", "returned", "built", "assigned", "asCondition", "asBound").mapIndexed { i, f -> "${i + 5}: cannot prove in $f: a value that cannot exist" }.toTypedArray(), first = contracts)
    }

    /**
     * Clauses that the JVM cannot compute where a contract lies: an elvis with a branch that throws whose own type is Nothing
     * (proved since a branch that throws leaves the claim to the others), `x!!` of the type Nothing (read as the value of `x`, as the
     * Lean backend reads it), and a cast to a case of a hierarchy (no claim, as in the Lean backend; code has the check `smart cast`).
     * Each clause of the second program throws on the JVM, and each was proved.
     */
    @Test fun `a clause that the JVM cannot compute where a contract lies is not proved`() {
        // JVM: every function is what its clause says: 3 for 3 and for Box(3), 2 or the radius for a shape.
        proved(15, "corrected-believed-true", """
            fun same(a: Int): Int { return a }
            data class Box(val n: Int)
            sealed interface Shape
            data class Circle(val r: Int) : Shape
            data class Square(val s: Int) : Shape
            data class Holder(val c: Circle)
            fun two(c: Circle): Int { return 2 }
            fun twoQ(c: Circle?): Int { return 2 }
            fun rad(c: Circle): Int { return c.r }
            fun elvis(x: Int?): Int { requires { x != null }; ensures { r: Int -> if (x == null) same(x ?: error("no")) == r else r == x }; return x!! }
            fun elvisOfItsOwnType(x: Int?): Int { requires { x != null }; ensures { r: Int -> (x ?: error("no")) == r }; return x!! }
            fun bang(x: Int?): Int { requires { x != null }; ensures { r: Int -> if (x == null) same(x!!) == r else r == x }; return x!! }
            fun bangOr(x: Int?): Int { requires { x != null }; ensures { r: Int -> x != null || same(x!!) == r }; return x!! }
            fun bangOfObject(a: Box?): Int { requires { a != null }; ensures { r: Int -> if (a == null) a!!.n == r else a.n == r }; return a!!.n }
            fun cast(s: Shape): Int { ensures { r: Int -> if (s is Circle) two(s) == r else r == 2 }; return 2 }
            fun castBuilt(s: Shape): Int { ensures { r: Int -> when (s) { is Circle -> rad(s) == r && Holder(s).c.r == r; is Square -> r == 0 } }; return when (s) { is Circle -> s.r; is Square -> 0 } }
            fun castOfNull(s: Shape?): Int { ensures { r: Int -> if (s == null) twoQ(s) == r else r == 2 }; return 2 }
            fun castRead(s: Shape): Int { ensures { r: Int -> if (s is Circle) s.r == r && s.copy(r = 1).r == 1 else r == 0 }; return if (s is Circle) s.r else 0 }
            fun honestQ(s: Shape?): Boolean { contract { returns(true) implies (s is Circle?) }; return if (s == null) true else s is Circle }
            fun castOrNull(s: Shape?): Int { ensures { r: Int -> if (honestQ(s)) twoQ(s) == r else r == 2 }; return 2 }
        """, first = contracts)
        // JVM: the clauses throw a ClassCastException for 3 (elvis), a KotlinNothingValueException for 3 (bang), and a
        // ClassCastException for Square(1) (cast); the `requires` of the three `need` functions throw at the calls in `callers`.
        // The three `AsTruth` have a condition as an argument in which nothing else can fail: that is where a clause asks whether
        // something in it can fail, and without the answer "yes" it takes the condition for false and goes on.
        rejected("corrected-believed-lie", """
            fun lie(x: Int?): Boolean { contract { returns(true) implies (x == null) }; return true }
            fun same(a: Int): Int { return a }
            data class Box(val n: Int); fun flip(b: Boolean): Boolean { return !b }
            sealed interface Shape
            data class Circle(val r: Int) : Shape
            data class Square(val s: Int) : Shape
            data class Holder(val c: Circle)
            fun two(c: Circle): Int { return 2 }
            fun twoQ(c: Circle?): Int { return 2 }
            fun isCircle(s: Shape): Boolean { contract { returns(true) implies (s is Circle) }; return true }
            fun isCircleQ(s: Shape?): Boolean { contract { returns(true) implies (s is Circle?) }; return true }
            fun lieS(s: Shape?): Boolean { contract { returns(true) implies (s == null) }; return true }
            fun needElvis(x: Int?): Int { requires { lie(x) && same(x ?: error("no")) >= 0 }; return 1 }
            fun needBang(x: Int?): Int { requires { lie(x) && same(x!!) >= 0 }; return 1 }
            fun needCast(s: Shape): Int { requires { if (isCircle(s)) two(s) == 2 else false }; return 2 }
            fun elvis(x: Int?): Int { requires { x != null }; ensures { r: Int -> if (lie(x)) (x ?: error("no")) == r else false }; return x!! }
            fun elvisNegated(x: Int?): Int { requires { x != null }; ensures { r: Int -> !(lie(x) && same(x ?: error("no")) != r) }; return x!! }
            fun bang(x: Int?): Int { requires { x != null }; ensures { r: Int -> if (lie(x)) same(x!!) == r else false }; return x!! }
            fun bangNegated(x: Int?): Int { requires { x != null }; ensures { r: Int -> !(lie(x) && same(x!!) != r) }; return x!! }
            fun bangBuilt(x: Int?): Int { requires { x != null }; ensures { r: Int -> if (lie(x)) Box(x!!).n == r else false }; return x!! }
            fun bangAsNumber(x: Int?): Int { requires { x != null }; ensures { r: Int -> (if (lie(x)) same(x!!) else 0) == r }; return x!! }
            fun elvisAsTruth(x: Int?): Boolean { requires { x != null }; ensures { r: Boolean -> if (lie(x)) r == flip((x ?: error("no")) == 3) else false }; return true }
            fun bangAsTruth(x: Int?): Boolean { requires { x != null }; ensures { r: Boolean -> if (lie(x)) r == flip(x!! + 0 == 3) else false }; return true }
            fun castAsTruth(s: Shape): Boolean { ensures { r: Boolean -> if (isCircle(s)) r == flip(Holder(s).c == s) else false }; return s !is Circle }
            fun cast(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) two(s) == r else false }; return 2 }
            fun castNegated(s: Shape): Int { ensures { r: Int -> !(isCircle(s) && two(s) != 2) }; return 0 }
            fun castBuilt(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) Holder(s).c == s else false }; return 2 }
            fun castNamed(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) { val c: Circle = s; two(c) == 2 } else false }; return 0 }
            fun castOfNull(s: Shape?): Int { requires { s != null }; ensures { r: Int -> if (lieS(s)) twoQ(s) == 2 else false }; return 0 }
            fun castOrNull(s: Shape?): Int { requires { s != null }; ensures { r: Int -> if (isCircleQ(s)) twoQ(s) == 2 else false }; return 0 }
            fun callers(): Int { ensures { r: Int -> r == 4 }; return needElvis(3) + needBang(3) + needCast(Square(1)) }
        """, *listOf("elvis", "elvisNegated", "bang", "bangNegated", "bangBuilt", "bangAsNumber", "elvisAsTruth", "bangAsTruth", "castAsTruth", "cast", "castNegated", "castBuilt", "castNamed", "castOfNull", "castOrNull")
                .mapIndexed { i, f -> "${i + 16}: cannot prove in $f: ensures of $f" }.toTypedArray(),
            "13: cannot prove in callers: requires of needElvis", "14: cannot prove in callers: requires of needBang", "15: cannot prove in callers: requires of needCast", first = contracts)
    }

    /**
     * `x!!` of the type Nothing where a number, the bound of a `for` loop or the value of a `val` is read. The first two were
     * refused with messages that were not true (`internal error: a value of the type kotlin.Nothing is read as a number`, `for loops
     * are supported over 'a until b' / 'a..<b' with Int bounds only`), the third at the type of the `val`; the Lean backend proves
     * all of the first program. And the check of `!(b!!)` has the name that it has as a value, `null check`, as in the Lean backend.
     */
    @Test fun `a number that never exists is what its expression does`() {
        val numbers = """
            fun same(a: Int): Int { return a }
            fun plus(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (x == null) return x!! + 1; return 0 }
            fun minus(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (x == null) return -(x!!); return 0 }
            fun asLong(x: Int?): Long { GIVEN; ensures { r: Long -> r == 0L }; if (x == null) return (x!!).toLong(); return 0L }
            fun bound(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (x == null) { var s = 0; for (k in 0 until x!!) { s = s + 0 }; return s }; return 0 }
            fun lower(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (x == null) { var s = 0; for (k in x!! until 3) { s = s + 0 }; return s }; return 0 }
            fun named(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (x == null) { val n = x!!; return 1 }; return 0 }
            fun namedAndRead(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (x == null) { val n = x!!; return same(n) }; return 0 }
            fun namedTwice(x: Int?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (x == null) { val n = x!!; val m = n; return same(m) }; return 0 }
            fun negated(b: Boolean?): Int { GIVEN; ensures { r: Int -> r == 0 }; if (b == null) { if (!(b!!)) return 1 }; return 0 }
        """
        // JVM: every function is 0 for 3 (and true).
        proved(10, "corrected-number-true", numbers.replace("(b: Boolean?): Int { GIVEN", "(b: Boolean?): Int { requires { b != null }").replace("GIVEN", "requires { x != null }"))
        // JVM: every function throws a NullPointerException for null.
        rejected("corrected-number-false", numbers.replace("GIVEN", "requires { true }"),
            *listOf("plus", "minus", "asLong", "bound", "lower", "named", "namedAndRead", "namedTwice", "negated").mapIndexed { i, f -> "${i + 2}: cannot prove in $f: null check" }.toTypedArray())
        // What reads such a `val` as a value of the type Nothing is refused there, with the words of the Lean backend.
        rejected("corrected-number-subject", """
            fun subject(x: Int?): Int { requires { x != null }; ensures { r: Int -> r == 0 }; if (x == null) return when (x!!) { 1 -> 1; else -> 2 }; return 0 }
        """, "1: outside the strict core: type kotlin.Nothing is not a core type (core data consists of core classes, Int, Long, Boolean and String)")
    }

    /**
     * The Lean backend refuses `return`, `break` and `continue` where a value is read, with the name of the node of the tree. This
     * backend translated them as conditions, and said `this expression is not supported in a contract clause` for a loop whose
     * condition ends with one, which is not what is wrong. A condition that throws is still translated.
     */
    @Test fun `a jump is no condition`() {
        for ((i, jump) in listOf(
            "fun inIf(a: Int): Int { if (return 3) return 1 else return 2 }" to "IrReturnImpl",
            "fun inLoop(a: Int): Int { var i = 0; while (i < a || return 7) { invariant { i >= 0 }; decreases { a - i }; i = i + 1 }; return i }" to "IrReturnImpl",
            "fun inBreak(a: Int): Int { var i = 0; while (i < 10) { invariant { i >= 0 && i <= 10 }; decreases { 10 - i }; if (i == a) { if (break) return 1 else return 2 }; i = i + 1 }; return i }" to "IrBreakImpl",
            "fun inContinue(a: Int): Int { var i = 0; var s = 0; while (i < 3) { invariant { i >= 0 && i <= 3 }; decreases { 3 - i }; i = i + 1; if (continue) s = 1 else s = 2 }; return s }" to "IrContinueImpl",
            "fun inAnd(a: Int, b: Int): Boolean { return a > 0 && (b > 0 || return false) }" to "IrReturnImpl").withIndex())
            rejected("corrected-jump-$i", jump.first, "1: outside the strict core: ${jump.second} is outside the core subset")
        // JVM: inLoop(a) is 7 for every a, thrown(a, b) is 1 for a > b.
        proved(2, "corrected-jump-branch", """
            fun inLoop(a: Int): Int { ensures { r: Int -> r == 7 }; var i = 0; while (if (i < a) true else return 7) { decreases { a - i }; i = i + 1 }; return i }
            fun thrown(a: Int, b: Int): Int { requires { a > b }; ensures { r: Int -> r == 1 }; return if (a > b) 1 else if (throw IllegalStateException()) 2 else 3 }
        """)
    }

    /**
     * Where a value is taken as it is, the JVM runs no cast that the compiler wrote around it: in a type test, and as an argument for
     * a parameter of the type that the value has without the cast. With a claim for every cast in a clause, `untilSquare` was no
     * longer proved: the compiler writes such a cast for what the condition of the loop says, and the invariant is read where that
     * condition may be false. Where the value is needed as the case, the claim stays, and so does the one that a value is not `null`.
     */
    @Test fun `a cast that the JVM does not run is not read`() {
        val shapes = """
            sealed interface Shape
            data class Circle(val r: Int) : Shape
            data class Square(val s: Int) : Shape
            data class Wrap(val x: Shape)
            fun isCircle(s: Shape): Boolean { contract { returns(true) implies (s is Circle) }; return true }
            fun isCircleN(s: Shape?): Boolean { contract { returns(true) implies (s is Circle) }; return true }
            fun area(x: Shape): Int { return 1 }
            fun areaQ(x: Shape?): Int { return 1 }
            fun two(c: Circle): Int { return 2 }
        """.trimIndent()
        // JVM: every clause is true for Circle(1) and for Square(1), which `isCircle` calls a circle too; that of givenQ for null as well.
        proved(14, "corrected-asitis-true", shapes + "\n" + """
            fun isCircleH(s: Shape?): Boolean { contract { returns(true) implies (s is Circle) }; return if (s == null) false else s is Circle }
            fun tested(s: Shape): Boolean { ensures { r: Boolean -> if (isCircle(s)) r == (s is Square || s is Circle) else false }; return true }
            fun testedNot(s: Shape): Boolean { ensures { r: Boolean -> if (isCircle(s)) r == (s !is Circle || s !is Square) else false }; return true }
            fun testedOfOptional(s: Shape?): Boolean { ensures { r: Boolean -> if (isCircleH(s)) r == !(s is Square) else r }; return true }
            fun given(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) area(s) == r else false }; return 1 }
            fun built(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) Wrap(s).x == s else false }; return 1 }
            fun givenN(s: Shape?): Int { requires { s != null }; ensures { r: Int -> if (isCircleN(s)) area(s) == r else false }; return 1 }
            fun givenQ(s: Shape?): Int { ensures { r: Int -> if (isCircleN(s)) areaQ(s) == r else false }; return 1 }
            fun untilSquare(a: Shape): Int { ensures { r: Int -> r == 1 }; var s: Shape = a; var k = 1; while (s is Circle) { invariant { k >= 0 && (s is Square || k == 1) }; invariant { area(s) == 1 && Wrap(s).x == s }; invariant { s !is Circle || two(s) == 2 }; decreases { k }; s = Square(1); k = 0 }; return when (s) { is Circle -> 0; is Square -> 1 } }
        """.trimIndent(), first = contracts)
        // JVM, for Square(1): `s is Circle` is false and `s is Square` is true, so the first three clauses are false; `two(s)` throws a
        // ClassCastException; and area(null) throws a NullPointerException.
        rejected("corrected-asitis-lie", shapes + "\n" + """
            fun tested(s: Shape): Boolean { ensures { r: Boolean -> if (isCircle(s)) r == (s is Circle) else false }; return true }
            fun testedAlone(s: Shape): Boolean { ensures { r: Boolean -> if (isCircle(s)) s is Circle else false }; return true }
            fun testedNot(s: Shape): Boolean { ensures { r: Boolean -> if (isCircle(s)) !(s is Square) else false }; return true }
            fun needed(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) area(s) == r && two(s) == 2 else false }; return 1 }
            fun givenNull(s: Shape?): Int { ensures { r: Int -> if (isCircleN(s)) area(s) == r else false }; return 1 }
        """.trimIndent(), *listOf("tested", "testedAlone", "testedNot", "needed", "givenNull").mapIndexed { i, f -> "${i + 10}: cannot prove in $f: ensures of $f" }.toTypedArray(), first = contracts)
        // True on the JVM (1 for every circle), and not proved: the invariant needs `s` as a circle, and behind the last round it is
        // none. Written as `s !is Circle || two(s) == 2` it is proved (untilSquare). The Lean backend proves this one: it has no claim.
        rejected("corrected-asitis-loop", shapes + "\n" + """
            fun loopNeeds(a: Shape): Int { requires { a is Circle }; ensures { r: Int -> r == 1 }; var s: Shape = a; var k = 1; while (s is Circle) { invariant { k >= 0 && (s is Square || k == 1) }; invariant { two(s) == 2 }; decreases { k }; s = Square(1); k = 0 }; return 1 }
        """.trimIndent(), "10: cannot prove in loopNeeds: invariant", first = contracts)
    }
}
