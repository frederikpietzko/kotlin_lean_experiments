package korrekt.viper.translator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** The order in which the checks of a method are reported, see [Method.print]. */
class OrderTest {
    private val test = Var("a") eq num(0)
    private fun method(vararg body: St, front: List<St> = emptyList(), after: List<St> = emptyList()) = proof(body.toList(), after, front)
    private fun proof(body: List<St>, after: List<St> = emptyList(), front: List<St> = emptyList()) = Method("m", listOf("a" to Ty.INT), front, body, after)
    /** A check that is known by its words. */
    private fun k(what: String, kept: Boolean = false) = Check(TRUE, Spot("F.kt", 1, 1), what, kept, runtime = false)
    private fun never(what: String) = Unreachable(Spot("F.kt", 1, 1), what)
    private fun branch(then: List<St>, otherwise: List<St> = emptyList()) = Branch(test, then, otherwise)
    private fun round(vararg body: St) = Choice(body.toList(), round = true)
    /** The words of the checks in the order of their report, and in the order of their lines. */
    private fun order(m: Method) = m.print().checks.sortedBy { it.order }.joinToString(" ") { it.what } to m.print().checks.sortedBy { it.line }.joinToString(" ") { it.what }

    @Test fun `without a branch and a loop the order is that of the text`() {
        val m = method(k("a"), k("b", kept = true), Assume(TRUE), k("c"), front = listOf(k("front")), after = listOf(k("f")))
        assertEquals("front a b c f" to "front a b c f", order(m))
        assertEquals(listOf(1, 2, 3, 4, 5), m.print().checks.map { it.order })
    }

    @Test fun `the code behind a branch comes before the other side of the branch`() {
        val m = method(k("a"), branch(listOf(k("then")), listOf(k("else"))), k("behind"), after = listOf(k("ensures")))
        assertEquals("a then behind ensures else" to "a then else behind ensures", order(m))
        // A branch without another side and a branch that nobody knows are in the order of the text: the first way goes through all of it.
        assertEquals("a then behind ensures" to "a then behind ensures", order(method(k("a"), branch(listOf(k("then"))), k("behind"), after = listOf(k("ensures")))))
        assertEquals("a then behind ensures" to "a then behind ensures", order(method(k("a"), Choice(listOf(k("then"))), k("behind"), after = listOf(k("ensures")))))
        // Branches in a branch: the code behind all of them belongs to the first way.
        val nested = method(branch(listOf(branch(listOf(k("A")), listOf(k("B"))), k("C")), listOf(k("D"))), k("E"))
        assertEquals("A C E B D" to "A B C D E", order(nested))
        // Two branches in a row: the second side of the second branch comes before the second side of the first.
        val row = method(branch(listOf(k("A")), listOf(k("B"))), branch(listOf(k("C")), listOf(k("D"))), k("E"))
        assertEquals("A C E D B" to "A B C D E", order(row))
    }

    @Test fun `a way ends at a return, at a place that is not reached and at an assumption that is false`() {
        val returns = method(branch(listOf(k("then"), Return), listOf(k("else"))), k("behind"), after = listOf(k("ensures")))
        assertEquals("then ensures else behind" to "then else behind ensures", order(returns))
        val unreachable = method(branch(listOf(k("then"), never("never")), listOf(k("else"))), k("behind"), after = listOf(k("ensures")))
        assertEquals("then never else behind ensures" to "then never else behind ensures", order(unreachable))
        val contradiction = method(branch(listOf(k("then"), Assume(FALSE), k("dead")), listOf(k("else"), Return)), k("behind"), after = listOf(k("ensures")))
        assertEquals("then else ensures dead behind" to "then dead else behind ensures", order(contradiction))
        // Only the assumption `false` itself ends a way: nobody asks a prover here.
        val unknown = method(branch(listOf(k("then"), Assume(Not(TRUE))), listOf(k("else"))), k("behind"))
        assertEquals("then behind else" to "then else behind", order(unknown))
    }

    @Test fun `checks that no way gets to come last`() {
        val m = method(k("a"), Return, k("dead1"), round(k("dead2")), branch(listOf(k("dead3")), listOf(k("dead4"))), after = listOf(k("ensures")))
        assertEquals("a ensures dead1 dead2 dead3 dead4" to "a dead1 dead2 dead3 dead4 ensures", order(m))
        val nothing = method(never("never"), k("dead"), after = listOf(k("ensures")))
        assertEquals("never dead ensures" to "never dead ensures", order(nothing))
    }

    @Test fun `the round of a loop comes after everything behind the loop`() {
        val m = method(k("before"), k("entry"), round(k("round1"), k("round2")), k("behind"), after = listOf(k("ensures")))
        assertEquals("before entry behind ensures round1 round2" to "before entry round1 round2 behind ensures", order(m))
        assertEquals(listOf(1, 2, 5, 6, 3, 4), m.print().checks.map { it.order })
        // Both sides of a branch behind the loop are behind the loop.
        val branches = method(round(k("round")), branch(listOf(k("then")), listOf(k("else"))), k("behind"))
        assertEquals("then behind else round" to "round then else behind", order(branches))
        // A return in a round leads to what the function promises, which the code behind the loop got to before.
        val returns = method(round(k("round1"), branch(listOf(Return)), k("round2")), k("behind"), after = listOf(k("ensures")))
        assertEquals("behind ensures round1 round2" to "round1 round2 behind ensures", order(returns))
        val only = method(round(k("round1"), branch(listOf(Return)), k("round2")), never("never"), after = listOf(k("ensures")))
        assertEquals("never round1 ensures round2" to "round1 round2 never ensures", order(only))
    }

    @Test fun `of two loops in a row the round of the second one comes first`() {
        val m = method(k("a"), round(k("round1")), k("b"), round(k("round2")), k("c"), after = listOf(k("ensures")))
        assertEquals("a b c ensures round2 round1" to "a round1 b round2 c ensures", order(m))
    }

    @Test fun `a round in a round comes after the rest of the outer round`() {
        val m = method(k("a"), round(k("outer1"), round(k("inner")), k("outer2")), k("b"), after = listOf(k("ensures")))
        assertEquals("a b ensures outer1 outer2 inner" to "a outer1 inner outer2 b ensures", order(m))
        // Two loops in a round: as two loops in a function.
        val two = method(round(k("o1"), round(k("i1")), k("o2"), round(k("i2a"), round(k("deep")), k("i2b")), k("o3")), k("b"))
        assertEquals("b o1 o2 o3 i2a i2b deep i1" to "o1 i1 o2 i2a deep i2b o3 b", order(two))
    }

    @Test fun `a round in a branch comes before the other side of the branch`() {
        val m = method(branch(listOf(k("then1"), round(k("round")), k("then2")), listOf(k("else"))), k("b"), after = listOf(k("ensures")))
        assertEquals("then1 then2 b ensures round else" to "then1 round then2 else b ensures", order(m))
        val second = method(branch(listOf(k("then")), listOf(k("else1"), round(k("round")), k("else2"))), k("b"))
        assertEquals("then b else1 else2 round" to "then else1 round else2 b", order(second))
        // A branch that nobody knows is no loop: it is in its place, and a round in it is put off as everywhere.
        val choice = method(Choice(listOf(k("c1"), round(k("round")), k("c2"))), k("b"))
        assertEquals("c1 c2 b round" to "c1 round c2 b", order(choice))
        // Branches in a round: the rest of the round belongs to the first way through it.
        val inside = method(round(k("r1"), Choice(listOf(k("c"))), branch(listOf(k("t")), listOf(k("e"))), k("r2")), k("b"))
        assertEquals("b r1 c t r2 e" to "r1 c t e r2 b", order(inside))
        // A loop in front of a branch with a loop: the loop that was met last comes first, and the other side of the branch before the first loop.
        val both = method(round(k("round1")), branch(listOf(round(k("round2")), k("then")), listOf(k("else"))), k("b"))
        assertEquals("then b round2 else round1" to "round1 round2 then else b", order(both))
    }

    // ---- against the ways of a method, one by one

    /**
     * The words of the checks in the order in which the ways of a method get to them, a check as often as a way gets to it. These are the
     * goals of Lean, written down in the plainest way: the code behind a branch is walked once for each side, which takes long for long code.
     */
    private fun ways(statements: List<St>, behind: () -> List<String>, end: () -> List<String>): List<String> {
        if (statements.isEmpty()) return behind()
        val rest = { ways(statements.drop(1), behind, end) }
        return when (val s = statements.first()) {
            is Check -> listOf(s.what) + rest()
            is Unreachable -> listOf(s.what)
            is Assume -> if (s.fact == FALSE) emptyList() else rest()
            Return -> end()
            is Branch -> ways(s.then, rest, end) + ways(s.otherwise, rest, end)
            is Choice -> if (s.round) rest() + ways(s.body, { emptyList() }, end) else ways(s.body, rest, end) + rest()
            is Local, is Assign, is Havoc, is CallCore, is Comment -> rest()
        }
    }

    private fun goals(m: Method): List<String> {
        val end = { ways(m.after, { emptyList() }, { throw IllegalStateException("a return behind the end") }) }
        return ways(m.front, { ways(m.body, end, end) }, end)
    }

    /** Random code in which every check has words of its own. [forks] counts the branches, because the ways double with each of them. */
    private class Trees(seed: Long, private val test: Ex) {
        private val random = Random(seed)
        private var checks = 0
        private var forks = 0
        var rounds = 0; var ends = 0

        fun block(depth: Int, returns: Boolean): List<St> = List(random.nextInt(if (depth == 0) 8 else 5)) { statement(depth, returns) }

        private fun statement(depth: Int, returns: Boolean): St {
            val n = random.nextInt(48)
            val nest = depth < 3
            return when {
                nest && forks < 9 && n < 9 -> { forks++; Branch(test, block(depth + 1, returns), if (random.nextInt(3) == 0) emptyList() else block(depth + 1, returns)) }
                nest && forks < 9 && n < 12 -> { forks++; Choice(block(depth + 1, returns)) }
                nest && n < 20 -> { rounds++; Choice(block(depth + 1, returns), round = true) }
                n < 22 && returns -> { ends++; Return }
                n < 23 -> { ends++; Assume(FALSE) }
                n < 24 -> { ends++; Unreachable(Spot("F.kt", 1, 1), "k${++checks}") }
                n < 26 -> Assume(TRUE)
                n < 28 -> Comment("nothing")
                else -> Check(TRUE, Spot("F.kt", 1, 1), "k${++checks}", kept = random.nextBoolean(), runtime = false)
            }
        }
    }

    @Test fun `each check has its place where the first way gets to it`() {
        var moved = 0; var unreached = 0; var rounds = 0; var ends = 0; var checks = 0
        for (i in 0 until 5000) {
            val seed = 2026_12_30_000_000L + i
            val trees = Trees(seed, test)
            val m = Method("m", listOf("a" to Ty.INT), if (i % 4 == 0) trees.block(2, returns = true) else emptyList(), trees.block(0, returns = true), trees.block(1, returns = false))
            val printed = m.print()
            val text = printed.checks.map { it.what }
            assertEquals(text, printed.checks.sortedBy { it.line }.map { it.what }) { "seed $seed" }
            assertEquals(text.size, text.toSet().size) { "seed $seed" }
            val reached = goals(m).distinct()
            val expected = reached + text.filter { it !in reached }
            assertEquals(expected, printed.checks.sortedBy { it.order }.map { it.what }) { "seed $seed\n${printed.lines.joinToString("\n")}" }
            assertEquals((1..text.size).toList(), printed.checks.map { it.order }.sorted()) { "seed $seed" }
            if (expected != text) moved++
            if (reached.size < text.size) unreached++
            rounds += trees.rounds; ends += trees.ends; checks += text.size
        }
        println("random orders: $checks checks in 5000 methods; $moved methods with another order than that of the text, $unreached with checks that no way gets to; $rounds rounds, $ends ends of ways")
        assertTrue(moved > 2500 && unreached > 500 && rounds > 5000 && ends > 3000 && checks > 30000) { "the random methods are too simple" }
    }

    // ---- against the reports of the Lean backend

    /** A loop as it is written out: the invariant on entry, and one round, in which the body and the invariant come first and the way out last. */
    private fun loop(name: String, vararg body: St): List<St> =
        listOf(k("entry$name"), round(Assume(TRUE), branch(body.toList() + k("measure$name") + k("round$name"), listOf(k("exit$name")))), Assume(TRUE))

    /** Of the checks with the words [failed], the order in which they are reported. */
    private fun report(m: Method, vararg failed: String): String {
        val checks = m.print().checks
        assertTrue(failed.all { f -> checks.count { it.what == f } == 1 })
        return checks.filter { it.what in failed }.sortedBy { it.order }.joinToString(" ") { it.what }
    }

    /**
     * Functions that the Lean backend was asked about, each with checks that fail at known places. Their Kotlin code and what Lean said
     * are in the file lean-order.txt next to the golden files of these tests. The trees are what the design makes of the code.
     */
    @Test fun `the order of the report is that of the Lean backend where every failed check fails on the first way`() {
        val ensures = listOf(k("ensures"))
        // O.kt oneLoop and P.kt twoLoops: what the function promises comes before the rounds, and the round of the second loop before that of the first.
        assertEquals("ensures round", report(proof(loop("") + Return, ensures), "ensures", "round"))
        assertEquals("ensures round2 round1", report(proof(loop("1") + loop("2") + k("sum") + Return, ensures), "ensures", "round1", "round2"))
        // O.kt nested: the invariant of the outer loop after its round, then that of the inner loop.
        assertEquals("roundO roundI", report(proof(loop("O", *loop("I").toTypedArray(), k("step")) + Return), "roundO", "roundI"))
        // O.kt loopInThen: the round of a loop in the first side comes before a check in the other side.
        assertEquals("round overflow", report(proof(listOf(branch(loop(""), listOf(k("overflow"))), Return)), "round", "overflow"))
        // O.kt loopThenAfter: a check behind the branch comes before the round of a loop in the branch.
        assertEquals("overflow round", report(proof(listOf(branch(loop("")), k("overflow"), Return)), "round", "overflow"))
        // P.kt loopInElse: a check in the first side, the check behind the branch on the way through the loop, then the round.
        assertEquals("A C round", report(proof(listOf(branch(listOf(k("A")), loop("")), k("C"), Return)), "A", "C", "round"))
        // P.kt loopThenIfElse: both sides of a branch behind a loop come before its round.
        assertEquals("A B round", report(proof(loop("") + branch(listOf(k("A")), listOf(k("B"))) + Return), "A", "B", "round"))
        // P.kt ifIf: two branches without another side.
        assertEquals("A B C", report(proof(listOf(branch(listOf(k("A"))), branch(listOf(k("B"))), k("C"), Return)), "A", "B", "C"))
        // P.kt returnInLoop: the check behind the loop, then what the function promises, which fails for the return in the loop only.
        assertEquals("overflow ensures", report(proof(loop("", branch(listOf(Return)), k("step")) + k("overflow") + Return, ensures), "overflow", "ensures"))
        // S.kt entry: the invariant on entry, the check behind the loop, the invariant after a round. (The compiler shows the two claims about
        // the invariant next to each other, because they are at one place of the code. It would do so for this backend as well.)
        assertEquals("entry overflow round", report(proof(loop("") + k("overflow") + Return), "entry", "overflow", "round"))
        // S.kt around: the check in front of the loop, the invariant on entry, the check behind the loop, then the check in the condition.
        val around = proof(listOf(k("front"), k("entry"), round(Assume(TRUE), k("condition"), branch(listOf(k("body"), k("round")), listOf(k("exit")))), k("behind"), Return))
        assertEquals("front entry behind condition body round", report(around, "front", "entry", "behind", "condition", "body", "round"))
        // Q.kt breaking: in a round, the invariant at the break comes before the invariant at the end of the round.
        assertEquals("atBreak round", report(proof(loop("", k("step"), branch(listOf(k("atBreak"), Assume(FALSE)))) + Return), "atBreak", "round"))
        // Q.kt three: a when with three branches. Lean lists A, D, D, B and stops there.
        val three = proof(listOf(branch(listOf(k("A")), listOf(branch(listOf(k("B")), listOf(k("C"))))), k("D"), Return))
        assertEquals("A D B", report(three, "A", "B", "D"))
        // R.kt shortCut: the checks of the second part of `&&`, of the branch, and behind it.
        val shortCut = proof(listOf(branch(listOf(k("minus"), k("division"))), branch(listOf(k("plus"))), k("times"), Return))
        assertEquals("minus division plus times", report(shortCut, "minus", "division", "plus", "times"))

        // Q.kt someA and P.kt ifElseAfter are one tree. In someA every check fails for some arguments, and Lean lists A, C, C, B. In
        // ifElseAfter A can never hold, so C is proved on the first way, and Lean lists A, B, C: there the place of C is not that of Lean.
        assertEquals("A C B", report(proof(listOf(branch(listOf(k("A")), listOf(k("B"))), k("C"), Return)), "A", "B", "C"))
        // P.kt nestedIf: A can never hold again, so D fails on the second way first, and Lean lists A, B, D, C.
        assertEquals("A D B C", report(proof(listOf(branch(listOf(branch(listOf(k("A")), listOf(k("B")))), listOf(k("C"))), k("D"), Return)), "A", "B", "C", "D"))
        // P.kt earlyReturn, R.kt elvis and Q.kt lateEnsures are one tree. In the first two the promise fails for the early return, and Lean
        // lists it first. In lateEnsures it holds there and fails behind the overflow: Lean lists the overflow first, and the order here is wrong.
        assertEquals("ensures overflow", report(proof(listOf(branch(listOf(Return)), k("overflow"), Return), ensures), "ensures", "overflow"))
    }
}
