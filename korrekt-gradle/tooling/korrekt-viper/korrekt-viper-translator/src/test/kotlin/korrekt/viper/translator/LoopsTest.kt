package korrekt.viper.translator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.util.Random

/** What a loop forgets, and the other functions for the statements of a loop (VprLoops.kt). */
class LoopsTest {
    private val at = Spot("F.kt", 1, 1)
    private val x = Var("x"); private val y = Var("y")
    private fun set(name: String, value: Ex = num(1)) = Assign(name, value)
    private fun claim(e: Ex = TRUE) = Check(e, at, "invariant", kept = false, runtime = false)

    // ---- what a loop forgets, rule by rule

    @Test fun `a loop forgets what it assigns and nothing else`() {
        assertEquals(listOf("x"), forgotten(listOf(set("x", Op(Bin.ADD, x, y)))))
        // Reading a variable is no reason, and neither is a claim about it, an assumption, a comment or a return.
        assertEquals(emptyList<String>(), forgotten(listOf(claim(x eq y), Assume(x eq num(0)), Comment("x := 1"), Unreachable(at, "never"), Return)))
        assertEquals(emptyList<String>(), forgotten(emptyList()))
    }

    @Test fun `every variable once and in the order of the statements`() {
        assertEquals(listOf("b", "a", "c"), forgotten(listOf(set("b"), set("a"), set("b"), set("c"), set("a"))))
    }

    @Test fun `a variable that the loop assigns the value that it has is forgotten like any other`() {
        assertEquals(listOf("x"), forgotten(listOf(set("x", x))))
    }

    @Test fun `what a branch assigns is forgotten whatever its test says`() {
        assertEquals(listOf("x", "y"), forgotten(listOf(Branch(FALSE, listOf(set("x")), listOf(set("y"))))))
        assertEquals(listOf("x"), forgotten(listOf(Branch(x eq y, emptyList(), listOf(Branch(TRUE, listOf(Branch(TRUE, listOf(set("x"))))))))))
        assertEquals(listOf("x"), forgotten(listOf(Choice(listOf(set("x"))))))
    }

    @Test fun `the statements of the condition count like the body`() {
        // `while (i < n && i++ >= 0) { }`: the round is the statements of the condition and a branch with an empty body.
        val condition = listOf(Local("t\$1", Ty.BOOL), Branch(Op(Bin.LT, Var("i"), Var("n")), listOf(Local("old\$2", Ty.INT, Var("i")), set("i", Op(Bin.ADD, Var("old\$2"), num(1))), set("t\$1", TRUE)), listOf(set("t\$1", FALSE))))
        assertEquals(listOf("i"), forgotten(condition + Branch(Var("t\$1"), listOf(claim()), listOf(claim()))))
    }

    @Test fun `what a loop inside forgets the loop around it forgets too`() {
        // The loop inside is written out: its round, and behind it the variables that it forgets once more.
        val inner = listOf(Choice(listOf(Havoc("total", Ty.INT), Havoc("j", Ty.INT), set("total", Op(Bin.ADD, Var("total"), num(1))), set("j")), round = true), Havoc("total", Ty.INT), Havoc("j", Ty.INT))
        val outer = listOf<St>(Local("j", Ty.INT, num(0))) + inner + set("i")
        assertEquals(listOf("total", "i"), forgotten(outer))
        // The loop inside alone forgets its own counter as well, which the loop around it declares.
        assertEquals(listOf("total", "j"), forgotten(listOf(inner[0])))
    }

    @Test fun `a variable that a loop forgets by name only is forgotten`() {
        assertEquals(listOf("x"), forgotten(listOf(Havoc("x", Ty.INT))))
    }

    @Test fun `what a call writes is forgotten, its result and the parameters that it changes`() {
        assertEquals(listOf("r", "o", "p"), forgotten(listOf(CallCore("r", "g", listOf(x), listOf("a" to "o", "b" to "p")))))
        assertEquals(emptyList<String>(), forgotten(listOf(CallCore(null, "g", listOf(x)))))
        assertEquals(listOf("o"), forgotten(listOf(Branch(TRUE, listOf(CallCore(null, "g", listOf(x), listOf("a" to "o")))))))
    }

    @Test fun `a variable that the loop declares is new in every round`() {
        assertEquals(listOf("x"), forgotten(listOf(Local("t", Ty.INT, num(1)), set("t"), set("x"), Local("u", Ty.INT), set("u"))))
        // Wherever the declaration stands: in a branch, in a loop inside, behind the assignment in another branch.
        assertEquals(listOf("x"), forgotten(listOf(Branch(TRUE, listOf(set("x"), Local("t", Ty.INT)), listOf(Choice(listOf(Local("u", Ty.INT)), round = true))), set("t"), set("u"))))
        // A declaration with a value is no assignment to a variable from outside.
        assertEquals(emptyList<String>(), forgotten(listOf(Local("t", Ty.INT, x))))
    }

    // ---- what a loop forgets, for random code

    /** [body] with every variable declared outside of it: a declaration with a value is an assignment, one without is nothing. */
    private fun open(body: List<St>): List<St> = body.flatMap { s ->
        when (s) {
            is Local -> if (s.value == null) emptyList() else listOf(Assign(s.name, s.value))
            is Branch -> listOf(Branch(s.test, open(s.then), open(s.otherwise)))
            is Choice -> listOf(Choice(open(s.body), s.round))
            else -> listOf(s)
        }
    }

    /** The names that the text of [body] gives a value, read from the text for people and not from the tree. */
    private fun named(body: List<St>): Set<String> =
        Regex("""^\s*(?:var |havoc )?([\w$]+)(?::| :=)|, ([\w$]+) := out """, RegexOption.MULTILINE).findAll(show(body)).flatMap { it.groupValues.drop(1) }.filter { it.isNotEmpty() && it != "_" }.toSet()

    @Test fun `no variable that random code changes is missing`() {
        var runs = 0; var changes = 0; var kept = 0
        val all = listOf("x\$1", "x\$2", "x\$3", CHANGED, RESULT, "y\$1", "y\$2")
        for (i in 0 until 3000) {
            val seed = 2026_12_31_000_000L + i
            val body = Bodies(seed).body()
            val round = open(body)
            val forget = forgotten(round)
            fun wrong(what: String): Nothing = fail("seed $seed: $what\nforgotten: $forget\n${show(round)}")
            if (forget.toSet().size != forget.size) wrong("a variable is listed twice")
            // Nothing is forgotten that no statement names as written, and the parameters are never written.
            if (!named(round).containsAll(forget)) wrong("a variable is forgotten that the code does not write: ${forget - named(round)}")
            if (forget.any { it in PARAMETERS }) wrong("a parameter is forgotten")
            // With the declarations in place, the loop forgets the same variables without those that it declares.
            val own = all.filter { body.declaration(it) != null }
            if (forgotten(body) != forget.filter { it !in own }) wrong("the declared variables $own are not what is left out: ${forgotten(body)}")
            val random = Random(seed)
            repeat(8) {
                val start = HashMap(arguments(random))
                for (name in all) start[name] = if (name.startsWith("y")) random.nextBoolean() else BigInteger.valueOf((random.nextInt(7) - 3).toLong())
                val end = run(round, start, WORLD).returned ?: return@repeat
                runs++
                for ((name, value) in end) if (start[name] != value) { changes++; if (name !in forget) wrong("$name was ${start[name]} and is $value, and it is not forgotten") }
                kept += all.count { it !in forget }
            }
        }
        println("random loops: $runs runs to an end, $changes changed variables, $kept variables that were not forgotten")
        assertTrue(runs > 5000 && changes > 5000 && kept > 2000, "the random code is not what it should be: $runs, $changes, $kept")
    }

    // ---- declarations, calls that write back, places for statements that come later

    @Test fun `a declaration is found at any depth`() {
        val t = Local("t", Ty.I32); val u = Local("u", Ty.BOOL, TRUE); val v = Local("v", Ty.I64)
        val code = listOf(set("x"), Branch(TRUE, listOf(set("t")), listOf(Branch(FALSE, listOf(t)))), Choice(listOf(Choice(listOf(u), round = true))), v)
        assertSame(t, code.declaration("t")); assertSame(u, code.declaration("u")); assertSame(v, code.declaration("v"))
        // An assignment declares nothing, and neither does a variable that is only forgotten.
        assertNull(code.declaration("x")); assertNull(listOf<St>(Havoc("h", Ty.INT)).declaration("h"))
    }

    @Test fun `a call that writes a changed parameter back is found at any depth`() {
        val back = CallCore("r", "g", listOf(x), listOf("a" to "o"))
        assertTrue(listOf<St>(back).writesBack())
        assertTrue(listOf(set("x"), Branch(TRUE, emptyList(), listOf(Choice(listOf(back))))).writesBack())
        assertFalse(listOf(set("x"), CallCore("r", "g", listOf(x)), Branch(TRUE, listOf(CallCore(null, "g", listOf(x))))).writesBack())
    }

    @Test fun `statements take the place that was kept for them`() {
        val next = gap("the checks at a continue"); val left = gap("the checks at a break")
        val code = listOf(set("x"), next, Branch(TRUE, listOf(left, Assume(FALSE)), listOf(Choice(listOf(next), round = true))))
        val filled = code.filled(next, listOf(claim(), claim(x eq y))).filled(left, emptyList())
        assertEquals(listOf(set("x"), claim(), claim(x eq y), Branch(TRUE, listOf(Assume(FALSE)), listOf(Choice(listOf(claim(), claim(x eq y)), round = true)))), filled)
    }

    @Test fun `a place is one place, not every place with its words`() {
        val one = gap("the checks at a break"); val other = gap("the checks at a break")
        assertEquals(one, other)
        assertEquals(listOf(claim(), other), listOf(one, other).filled(one, listOf(claim())))
    }

    @Test fun `a place that nothing was put into is refused by the printer and is a variable that nothing declares`() {
        val left = gap("the checks at a break")
        val body = listOf(Local("x", Ty.INT, num(0)), Branch(TRUE, listOf(left, Assume(FALSE))))
        assertThrows(IllegalArgumentException::class.java) { Method("m", emptyList(), emptyList(), body, emptyList()).print() }
        val name = forgotten(body).single()
        assertNull(body.declaration(name))
        // No declaration could help: the name is none in Viper.
        assertThrows(IllegalArgumentException::class.java) { Method("m", emptyList(), emptyList(), listOf(Local(name, Ty.BOOL)) + body, emptyList()).print() }
    }
}
