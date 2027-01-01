package korrekt.viper.translator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.util.Random

/** Names for `let` as the translator would give them: `n$1`, `n$2`, and so on. */
private class TestNames { var made = 0; fun next() = "n\$${++made}" }

/** What a function is as a fact must be what its code does: for random code and arguments, and rule by rule. */
class DefinitionTest {
    private val at = Spot("F.kt", 1, 1)
    private val a = Var("a"); private val b = Var("b"); private val p = Var("p"); private val x = Var("x")
    private fun runtime(claim: Ex) = Check(claim, at, "check", kept = true, runtime = true)
    private fun result(value: Ex) = Local(RESULT, Ty.INT, value)
    private fun define(body: List<St>, outs: List<Pair<String, String>> = emptyList(), limit: Int = 10_000, result: String? = RESULT, function: String = "h") =
        definition(function, PARAMETERS, body, result, outs, TestNames()::next, limit)

    /** The definition as one text: what the code needs to return, what it returns, and what each changed parameter is. */
    private fun text(d: Definition?) = d?.let { listOf(it.ok.text(), it.value?.text() ?: "-") + it.outs.map { (name, term) -> "$name = $term" } }?.joinToString(" | ")

    // ---- random code

    /** Everything that must hold for a definition whatever the code is, and then: it says what running the code gives, for [inputs] lists of arguments. */
    private fun agrees(seed: Long, body: List<St>, result: String?, outs: List<Pair<String, String>>, inputs: Int, count: IntArray) {
        fun wrong(what: String): Nothing = fail("seed $seed, result $result, outs $outs: $what\n${show(body)}")
        val names = TestNames()
        val d = definition("h", PARAMETERS, body, result, outs, names::next, 1_000_000) ?: wrong("no definition")
        if (d.value == null && d.outs.isEmpty() && d.ok == FALSE) count[2]++
        val terms = listOf(d.ok) + listOfNotNull(d.value) + d.outs.map { it.second }
        // Code that never returns has neither a value nor changed parameters. Otherwise the parts are those that were asked for.
        val never = d.ok == FALSE && d.value == null && d.outs.isEmpty()
        if (!never && ((d.value != null) != (result != null) || d.outs.map { it.first } != outs.map { it.first })) wrong("not the parts that were asked for: ${text(d)}")
        val bound = ArrayList<String>()
        for (term in terms) {
            if (!PARAMETERS.containsAll(term.free())) wrong("a variable that is no parameter in $term")
            term.each {
                if (it is Mark) wrong("a mark in $term")
                if (it is Core && it.level != (if (it.function == "h") Level.MIDDLE else Level.TOP)) wrong("the wrong level in $term")
                if (it is Let) bound += it.name
            }
        }
        if (bound.toSet().size != bound.size || bound.toSet() != (1..names.made).map { "n\$$it" }.toSet()) wrong("the bound names are $bound after ${names.made} new names")
        if (d.size != terms.sumOf { it.size }) wrong("the size")
        val again = definition("h", PARAMETERS, body, result, outs, TestNames()::next, d.size) ?: wrong("no definition with the limit ${d.size}, which is its size")
        if (text(again) != text(d)) wrong("another definition the second time")
        if (definition("h", PARAMETERS, body, result, outs, TestNames()::next, d.size - 1) != null) wrong("a definition of the size ${d.size} with the limit ${d.size - 1}")

        val random = Random(seed)
        repeat(inputs) {
            val args = arguments(random)
            val run = run(body, args, WORLD).returned
            val ok = value(d.ok, args, WORLD) as Boolean
            if (ok != (run != null)) wrong("for $args the code ${if (run != null) "returns" else "does not return"}, but ok is $ok: ${d.ok}")
            if (run == null) { count[0]++; return@repeat }
            if (never) wrong("for $args the code returns, but the definition has no values")
            count[1]++
            if (result != null) {
                val said = value(d.value!!, args, WORLD)
                if (said != run[result]) wrong("for $args the code returns ${run[result]}, the definition $said: ${d.value}")
            }
            for ((i, out) in outs.withIndex()) {
                val said = value(d.outs[i].second, args, WORLD)
                if (said != run[out.second]) wrong("for $args ${out.second} is ${run[out.second]}, the definition says $said: ${d.outs[i].second}")
            }
        }
    }

    @Test fun `the definition of random code says what the code does`() {
        val count = IntArray(3); var early = 0; var dead = 0; var statements = 0
        for (i in 0 until 6000) {
            val seed = 2026_12_30_000_000L + i
            val bodies = Bodies(seed)
            val body = bodies.body()
            early += bodies.early; dead += bodies.dead; statements += body.size
            agrees(seed, body, RESULT, listOf("q" to CHANGED), 24, count)
            agrees(seed, body, null, emptyList(), 4, count)
            agrees(seed, body, null, listOf("q" to CHANGED, "r" to RESULT), 4, count)
            agrees(seed, body, RESULT, emptyList(), 4, count)
        }
        println("random definitions: ${count[1]} runs returned, ${count[0]} did not; ${count[2]} definitions of code that never returns; $early returns in branches, $dead statements behind an end, $statements statements at the top")
        // The test is worth nothing if the code hardly ever returns, or always.
        assertTrue(count[0] > 40_000 && count[1] > 40_000 && early > 3000 && dead > 300, "the random code is not what it should be: ${count.toList()}, $early, $dead")
    }

    // ---- rule by rule

    @Test fun `straight code is its last values`() {
        assertEquals("true | (a + 1)", text(define(listOf(result(Op(Bin.ADD, a, num(1)))))))
        assertEquals("true | 3", text(define(listOf(Local("x", Ty.INT, num(2)), Assign("x", num(3)), result(x)))))
        assertEquals("true | (a + 1) | q = (a * 2)", text(define(listOf(Local(CHANGED, Ty.INT, Var("q")), Assign(CHANGED, Op(Bin.MUL, a, num(2))), result(Op(Bin.ADD, a, num(1))), Comment("done")), listOf("q" to CHANGED))))
        // A parameter that the code does not change is what it was.
        assertEquals("true | a | q = q", text(define(listOf(Local(CHANGED, Ty.INT, Var("q")), result(a)), listOf("q" to CHANGED))))
    }

    @Test fun `a function without a result has no value`() {
        val d = define(listOf(Local(CHANGED, Ty.INT, Op(Bin.SUB, Var("q"), a))), listOf("q" to CHANGED), result = null)
        assertEquals("true | - | q = (q - a)", text(d))
        assertNull(d!!.value)
    }

    @Test fun `a check of the code must hold for the code to return and what follows is under it`() {
        val positive = Op(Bin.GT, a, num(0)); val small = Op(Bin.LT, b, num(9))
        assertEquals("((a > 0) && (b < 9)) | a", text(define(listOf(runtime(positive), runtime(small), result(a)))))
        // A check that the code then stops caring about is still part of the code.
        assertEquals("(a > 0) | a", text(define(listOf(Check(positive, at, "check", kept = false, runtime = true), result(a)))))
        // The check is on the value that the variable has at its place.
        assertEquals("((a + 1) > 0) | 7", text(define(listOf(Local("x", Ty.INT, Op(Bin.ADD, a, num(1))), runtime(Op(Bin.GT, x, num(0))), Assign("x", num(7)), result(x)))))
    }

    @Test fun `a check that is only a proof obligation is left out`() {
        assertEquals("true | a", text(define(listOf(Check(Op(Bin.GT, a, num(0)), at, "requires of g", kept = true, runtime = false), Check(FALSE, at, "invariant", kept = false, runtime = false), result(a)))))
    }

    @Test fun `the code does not return where it must not get to`() {
        assertEquals("!(p) | 1", text(define(listOf(Branch(p, listOf(Unreachable(at, "throw"))), result(num(1))))))
        assertEquals("p | 1", text(define(listOf(Branch(p, emptyList(), listOf(Unreachable(at, "throw"))), result(num(1))))))
        // Code that never returns has no value at all.
        val never = define(listOf(runtime(p), Unreachable(at, "throw")), listOf("q" to CHANGED))
        assertEquals("false | -", text(never))
        assertTrue(never!!.outs.isEmpty())
        assertEquals("false | -", text(define(listOf(Branch(p, listOf(Unreachable(at, "throw")), listOf(Unreachable(at, "throw")))))))
    }

    @Test fun `a call must return and gives its parts`() {
        val body = listOf(Local(CHANGED, Ty.INT, Var("q")), Local("x", Ty.INT), CallCore("x", "g", listOf(a, Op(Bin.ADD, b, num(1))), listOf("s" to CHANGED)), result(Op(Bin.ADD, x, Var(CHANGED))))
        // The argument that is no variable is written once where it is used once, and bound where it is used twice.
        assertEquals("g\$\$ok(a, (b + 1)) | (let n\$1 == ((b + 1)) in (g\$\$val(a, n\$1) + g\$\$out\$s(a, n\$1))) | q = g\$\$out\$s(a, (b + 1))", text(define(body, listOf("q" to CHANGED))))
        // Two calls: the second one only matters if the first one returned, and it sees what the first one gave.
        val two = listOf(Local("x", Ty.INT), CallCore("x", "g", listOf(a)), CallCore("x", "k", listOf(x)), result(x))
        assertEquals("(g\$\$ok(a) && k\$\$ok(g\$\$val(a))) | k\$\$val(g\$\$val(a))", text(define(two)))
        // A call without a result.
        assertEquals("u\$\$ok(a) | 0", text(define(listOf(CallCore(null, "u", listOf(a)), result(num(0))))))
        assertEquals("(p ? u\$\$ok(a) : true) | 0", text(define(listOf(Branch(p, listOf(CallCore(null, "u", listOf(a)))), result(num(0))))))
    }

    @Test fun `the function itself is one level down and every other function at the top`() {
        val body = listOf(Local("x", Ty.INT), CallCore("x", "h", listOf(a)), result(Op(Bin.ADD, x, Core("h", Part.Val, Level.TOP, listOf(Core("g", Part.Val, Level.TOP, listOf(b)))))))
        assertEquals("h\$\$ok\$1(a) | (h\$\$val\$1(a) + h\$\$val\$1(g\$\$val(b)))", text(define(body)))
        // The same code as the code of g.
        assertEquals("h\$\$ok(a) | (h\$\$val(a) + h\$\$val(g\$\$val\$1(b)))", text(define(body, function = "g")))
    }

    @Test fun `an assumption is left out`() {
        assertEquals("true | a", text(define(listOf(Assume(Op(Bin.GT, a, num(5))), Assume(Forall(listOf("i" to Ty.INT), listOf(listOf(App("f", Var("i")))), TRUE)), result(a)))))
    }

    @Test fun `code that ends a path or forgets or takes a branch that nobody knows has no definition`() {
        assertNull(define(listOf(Assume(FALSE), result(a))))
        assertNull(define(listOf(Local("x", Ty.INT, a), Havoc("x", Ty.INT), result(a))))
        assertNull(define(listOf(Choice(listOf(Comment("nothing"))), result(a))))
        assertNull(define(listOf(Choice(listOf(Comment("nothing")), round = true), result(a))))
        // Wherever it is.
        assertNull(define(listOf(Branch(p, listOf(Branch(Op(Bin.GT, a, b), emptyList(), listOf(Assume(FALSE))))), result(a))))
        assertNull(define(listOf(Branch(p, listOf(Choice(emptyList()))), result(a))))
        assertNull(define(listOf(Branch(p, listOf(Local(RESULT, Ty.INT, a), Return)), Havoc("x", Ty.INT), Assign(RESULT, b))))
    }

    @Test fun `what stands behind the end of the code is not read`() {
        assertEquals("true | a", text(define(listOf(result(a), Return, Havoc(RESULT, Ty.INT), Choice(emptyList()), Assume(FALSE)))))
        assertEquals("true | (p ? 1 : 2)", text(define(listOf(Branch(p, listOf(result(num(1)), Return), listOf(Assign(RESULT, num(2)), Return)), Havoc(RESULT, Ty.INT)))))
        assertEquals("!(p) | 2", text(define(listOf(Branch(p, listOf(Unreachable(at, "throw"), Havoc("x", Ty.INT)), listOf(result(num(2)), Return, Choice(emptyList())))))))
    }

    @Test fun `a branch that does not leave joins what its sides assign`() {
        // Assigned on one side only: the other side keeps the value from before.
        assertEquals("true | (p ? 2 : 1)", text(define(listOf(Local("x", Ty.INT, num(1)), Branch(p, listOf(Assign("x", num(2)))), result(x)))))
        assertEquals("true | (p ? 1 : 2)", text(define(listOf(Local("x", Ty.INT, num(1)), Branch(p, emptyList(), listOf(Assign("x", num(2)))), result(x)))))
        assertEquals("true | (p ? 2 : 3)", text(define(listOf(Local("x", Ty.INT), Branch(p, listOf(Assign("x", num(2))), listOf(Assign("x", num(3)))), result(x)))))
        // The same on both sides: nothing to choose.
        assertEquals("true | 2", text(define(listOf(Local("x", Ty.INT), Branch(p, listOf(Assign("x", num(2))), listOf(Assign("x", num(2)))), result(x)))))
        // The checks of a side only count where it is taken, and the code behind the branch is under them.
        val checked = listOf(Branch(p, listOf(runtime(Op(Bin.GT, a, num(0)))), listOf(runtime(Op(Bin.GT, b, num(0))))), runtime(Op(Bin.NE, a, b)), result(a))
        assertEquals("((p ? (a > 0) : (b > 0)) && (a != b)) | a", text(define(checked)))
        // Each part gets the test where it needs it. A part that needs it twice binds it.
        val once = listOf(Local("x", Ty.INT, a), Branch(Op(Bin.GT, a, b), listOf(Assign("x", b), runtime(p))), result(x))
        assertEquals("((a > b) ? p : true) | ((a > b) ? b : a)", text(define(once)))
        val twice = listOf(Local("x", Ty.INT, a), Local("y", Ty.INT, b), Branch(Op(Bin.GT, a, b), listOf(Assign("x", b), Assign("y", a))), result(Op(Bin.SUB, x, Var("y"))))
        assertEquals("true | (let n\$1 == ((a > b)) in ((n\$1 ? b : a) - (n\$1 ? a : b)))", text(define(twice)))
    }

    @Test fun `a branch in a branch`() {
        val body = listOf(Local("x", Ty.INT, num(0)), Branch(p, listOf(Branch(Var("r"), listOf(Assign("x", num(1))), listOf(Assign("x", num(2))))), listOf(Assign("x", num(3)))), result(x))
        assertEquals("true | (p ? (r ? 1 : 2) : 3)", text(definition("h", listOf("p", "r"), body, RESULT, emptyList(), TestNames()::next, 100)))
    }

    @Test fun `after a branch that returned the rest is the code of the other way only`() {
        val body = listOf(Branch(p, listOf(result(num(1)), Return)), runtime(Op(Bin.GT, a, num(0))), Assign(RESULT, num(2)))
        assertEquals("(p ? true : (a > 0)) | (p ? 1 : 2)", text(define(body)))
        val other = listOf(Branch(p, emptyList(), listOf(result(num(1)), Return)), runtime(Op(Bin.GT, a, num(0))), Assign(RESULT, num(2)))
        assertEquals("(!(p) ? true : (a > 0)) | (!(p) ? 1 : 2)", text(define(other)))
        // The return takes the values that the variables have at its place, not those of the end.
        val changed = listOf(Local("x", Ty.INT, a), Branch(p, listOf(result(x), Return)), Assign("x", b), Assign(RESULT, x))
        assertEquals("true | (p ? a : b)", text(define(changed)))
        // A check in front of the return, in the branch.
        val checked = listOf(Branch(p, listOf(runtime(Op(Bin.GT, a, num(0))), result(num(1)), Return)), runtime(Op(Bin.GT, b, num(0))), Assign(RESULT, num(2)))
        assertEquals("((p ? (a > 0) : true) && (p ? true : (b > 0))) | (p ? 1 : 2)", text(define(checked)))
    }

    @Test fun `a return in a branch of a branch`() {
        // if (p) { if (a > 0) { return 1 }; x = 5 } else { x = 7 }; return x
        val body = listOf(Local("x", Ty.INT), Branch(p, listOf(Branch(Op(Bin.GT, a, num(0)), listOf(result(num(1)), Return)), Assign("x", num(5))), listOf(Assign("x", num(7)))), Assign(RESULT, x))
        assertEquals("true | ((p ? (a > 0) : false) ? 1 : (p ? 5 : 7))", text(define(body)))
    }

    @Test fun `a value is written where it is read once and bound where it is read more often`() {
        assertEquals("true | ((a + b) + 1)", text(define(listOf(Local("x", Ty.INT, Op(Bin.ADD, a, b)), result(Op(Bin.ADD, x, num(1)))))))
        assertEquals("true | (let n\$1 == ((a + b)) in (n\$1 * n\$1))", text(define(listOf(Local("x", Ty.INT, Op(Bin.ADD, a, b)), result(Op(Bin.MUL, x, x))))))
        // A value that nothing reads is not written.
        assertEquals("true | 3", text(define(listOf(Local("x", Ty.INT, App("f", a)), result(num(3))))))
        // Numbers, truth values, parameters and constants of the model are never bound.
        assertEquals("true | ((a + a) + (c0() + c0()))", text(define(listOf(Local("x", Ty.INT, a), Local("y", Ty.INT, App("c0", emptyList())), result(Op(Bin.ADD, Op(Bin.ADD, x, x), Op(Bin.ADD, Var("y"), Var("y"))))))))
        // The earlier value is bound outside of the later one, and each part gets the bindings that it needs, under names of its own.
        val two = listOf(Local("x", Ty.INT, Op(Bin.ADD, a, b)), Local("y", Ty.INT, Op(Bin.MUL, x, x)), runtime(Op(Bin.GT, Op(Bin.ADD, Var("y"), Var("y")), num(0))), result(Op(Bin.SUB, Var("y"), Var("y"))))
        assertEquals(
            "(let n\$1 == ((a + b)) in (let n\$2 == ((n\$1 * n\$1)) in ((n\$2 + n\$2) > 0))) | (let n\$3 == ((a + b)) in (let n\$4 == ((n\$3 * n\$3)) in (n\$4 - n\$4)))",
            text(define(two)),
        )
    }

    @Test fun `what the code binds itself gets a new name`() {
        val body = listOf(result(Let("t\$1", Op(Bin.ADD, a, b), Op(Bin.MUL, Var("t\$1"), Var("t\$1")))))
        assertEquals("true | (let n\$1 == ((a + b)) in (n\$1 * n\$1))", text(define(body)))
    }

    @Test fun `the marks of built values are taken out`() {
        assertEquals("(a > 0) | (a + 1)", text(define(listOf(runtime(Mark(Op(Bin.GT, Mark(a), num(0)))), result(Mark(Op(Bin.ADD, a, Mark(num(1)))))))))
    }

    @Test fun `no definition above the limit`() {
        val body = listOf(runtime(Op(Bin.GT, a, num(0))), result(Op(Bin.ADD, a, num(1))))
        assertEquals(6, define(body)!!.size)
        assertNotNull(define(body, limit = 6))
        assertNull(define(body, limit = 5))
    }

    @Test fun `no definition if something is read that nothing was assigned to`() {
        assertNull(define(listOf(Local("x", Ty.INT), result(x))))
        assertNull(define(listOf(result(Var("nobody")))))
        assertNull(define(listOf(Local("x", Ty.INT), runtime(Op(Bin.GT, x, num(0))), result(a))))
        // Assigned on one way only, read behind the branch.
        assertNull(define(listOf(Local("x", Ty.INT), Branch(p, listOf(Assign("x", num(1)))), result(x))))
        assertNull(define(listOf(Branch(p, listOf(Local("x", Ty.INT, num(1)))), result(x))))
        // No result on some way.
        assertNull(define(listOf(Branch(p, listOf(result(num(1)))))))
        assertNull(define(listOf(result(a)), listOf("q" to CHANGED)))
        // A variable that is declared again is unknown again; with the name of a parameter it could be taken for the parameter.
        assertNull(define(listOf(Local("x", Ty.INT, a), Local("x", Ty.INT), result(x))))
        assertNull(define(listOf(Local("a", Ty.INT), result(a))))
        // What is not read does no harm.
        assertEquals("true | a", text(define(listOf(Local("x", Ty.INT), Local("y", Ty.INT, x), Branch(p, listOf(Assign("x", num(1)))), Check(Op(Bin.GT, x, num(0)), at, "obligation", kept = true, runtime = false), result(a)))))
    }

    @Test fun `no definition if the code computes with a quantifier`() {
        val all = Forall(listOf("i" to Ty.INT), listOf(listOf(App("f", Var("i")))), Op(Bin.GT, App("f", Var("i")), a))
        assertNull(define(listOf(runtime(all), result(a))))
        assertNull(define(listOf(Local("y", Ty.BOOL, all), result(a))))
        assertEquals("true | a", text(define(listOf(Check(all, at, "ensures of g", kept = true, runtime = false), Assume(all), result(a)))))
    }

    @Test fun `a name that the code binds and that is a variable as well is refused`() {
        assertThrows(IllegalArgumentException::class.java) { define(listOf(Local("x", Ty.INT, a), result(Let("a", num(1), Op(Bin.ADD, a, x))))) }
    }

    @Test fun `many branches in a row give terms that grow with their number`() {
        fun steps(n: Int) = listOf(Local("x", Ty.INT, num(0))) + (1..n).map { Branch(Op(Bin.GT, a, num(it)), listOf(Assign("x", Op(Bin.ADD, x, num(it))))) } + result(x)
        fun returns(n: Int) = (1..n).map { Branch(Op(Bin.EQ, a, num(it)), listOf(Local("r$it", Ty.INT, num(it * it)), runtime(Op(Bin.NE, b, num(it))), Assign(RESULT, Var("r$it")), Return)) } + Assign(RESULT, num(-1))
        for (code in listOf(::steps, ::returns)) {
            val sizes = listOf(10, 20, 40).map { define(code(it), limit = 100_000)!!.size }
            assertEquals(sizes[1] - sizes[0], (sizes[2] - sizes[1]) / 2, "sizes $sizes")
            assertTrue(sizes[2] < 40 * 30, "sizes $sizes")
            val body = code(40); val d = define(body, limit = 100_000)!!
            for (first in -2..42) for (second in listOf(0, first)) {
                val args = mapOf("a" to BigInteger.valueOf(first.toLong()), "b" to BigInteger.valueOf(second.toLong()), "p" to true, "q" to BigInteger.ZERO)
                val run = run(body, args, WORLD).returned
                assertEquals(run != null, value(d.ok, args, WORLD), "a = $first, b = $second")
                if (run != null) assertEquals(run[RESULT], value(d.value!!, args, WORLD), "a = $first, b = $second")
            }
        }
    }
}
