package korrekt.viper.translator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The text of a proof method and the lines of its checks. [OrderTest] is about the order in which they are reported. */
class MethodTest {
    private val a = Var("a"); private val x = Var("x")
    private val int = listOf("a" to Ty.INT)
    private fun method(vararg body: St, parameters: List<Pair<String, Ty>> = int, front: List<St> = emptyList(), after: List<St> = emptyList()) = Method("m", parameters, front, body.toList(), after)
    private fun lines(vararg body: St, parameters: List<Pair<String, Ty>> = int, front: List<St> = emptyList(), after: List<St> = emptyList()) =
        method(*body, parameters = parameters, front = front, after = after).print().lines.joinToString("\n")
    /** A check that is known by its words. */
    private fun k(what: String, kept: Boolean = false) = Check(TRUE, Spot("F.kt", 1, 1), what, kept, runtime = false)

    @Test fun `the text of an expression is what a string template writes`() {
        assertEquals("x := (a + 1) and (let t == ((-2)) in !(lit\$(t)))", "x := ${Op(Bin.ADD, a, num(1))} and ${Let("t", num(-2), Not(Mark(Var("t"))))}")
        // A function without arguments can be written with its name alone: Kotlin knows which constructor is meant.
        assertEquals("unit()", "${App("unit")}")
        assertEquals(App("unit", emptyList()), App("unit"))
    }

    @Test fun `a method without anything`() {
        val text = Method("m", emptyList(), emptyList(), emptyList(), emptyList()).print()
        assertEquals(listOf("method m()", "{", "  label end\$", "}"), text.lines)
        assertTrue(text.checks.isEmpty())
    }

    @Test fun `assignments calls and a return`() {
        val text = lines(
            Local("x", Ty.INT, Op(Bin.ADD, a, num(1))), Assign("x", Op(Bin.MUL, x, num(2))), Comment("note"), Local("t", Ty.INT), Local("u", Ty.INT),
            CallCore("t", "g", listOf(x, a), listOf("s" to "u")), CallCore(null, "g", listOf(a, a)), Assign("res", Var("t")), Return,
            parameters = listOf("a" to Ty.INT, "o" to Ty.opt(Ty.I32)), front = listOf(Assume(Op(Bin.GT, a, num(0))), Local("res", Ty.INT)),
        )
        assertEquals(
            """
            method m(a: Int, o: Opt[I32])
            {
              var res: Int
              var x: Int
              var t: Int
              var u: Int
              inhale (a > 0)
              x := (a + 1)
              x := (x * 2)
              // note
              t := g${'$'}${'$'}val(x, a)
              u := g${'$'}${'$'}out${'$'}s(x, a)
              inhale g${'$'}${'$'}ok(x, a)
              inhale g${'$'}${'$'}ok(a, a)
              res := t
              goto end${'$'}
              label end${'$'}
            }
            """.trimIndent(),
            text,
        )
    }

    @Test fun `a check is one line with its place and stands alone unless it is kept`() {
        val printed = method(
            Check(Op(Bin.GT, a, num(0)), Spot("F.kt", 3, 5), "overflow", kept = true, runtime = true),
            Check(Op(Bin.GT, a, num(1)), Spot("F.kt", 4, 9), "requires of g", kept = false, runtime = false),
            Branch(a eq num(0), listOf(Unreachable(Spot("F.kt", 5, 1), "throw"))),
            after = listOf(check(a ne num(7), "Other File.kt:12:34 ensures of m", kept = false, runtime = false)),
        ).print()
        assertEquals(
            """
            method m(a: Int)
            {
              var c${'$'}1: Bool
              var c${'$'}2: Bool
              assert (a > 0)   // F.kt:3:5 overflow
              if (c${'$'}1) {
                assert (a > 1)   // F.kt:4:9 requires of g
                inhale false
              }
              if ((a == 0)) {
                assert false   // F.kt:5:1 throw
                inhale false
              }
              label end${'$'}
              if (c${'$'}2) {
                assert (a != 7)   // Other File.kt:12:34 ensures of m
                inhale false
              }
            }
            """.trimIndent(),
            printed.lines.joinToString("\n"),
        )
        assertEquals(
            listOf("4 F.kt:3:5 overflow 1", "6 F.kt:4:9 requires of g 2", "10 F.kt:5:1 throw 3", "15 Other File.kt:12:34 ensures of m 4"),
            printed.checks.map { "${it.line} ${it.at} ${it.what} ${it.order}" },
        )
        for (c in printed.checks) assertTrue(printed.lines[c.line].trimStart().startsWith("assert ") && printed.lines[c.line].endsWith("   // ${c.at} ${c.what}"), printed.lines[c.line])
    }

    @Test fun `branches and what nobody knows`() {
        val text = lines(
            Local("x", Ty.INT, num(0)),
            Branch(Op(Bin.GT, a, num(0)), listOf(Assign("x", num(1))), listOf(Assign("x", num(2)))),
            Branch(Op(Bin.GT, a, num(5)), emptyList(), listOf(Assign("x", num(3)))),
            Branch(Op(Bin.GT, a, num(6)), listOf(Assign("x", num(4)))),
            Choice(listOf(Assign("x", num(5)))),
            Choice(listOf(Assign("x", num(6))), round = true),
            Havoc("x", Ty.INT), Havoc("x", Ty.INT),
        )
        assertEquals(
            """
            method m(a: Int)
            {
              var x: Int
              var c${'$'}1: Bool
              var round${'$'}1: Bool
              var h${'$'}1: Int
              var h${'$'}2: Int
              x := 0
              if ((a > 0)) {
                x := 1
              } else {
                x := 2
              }
              if ((a > 5)) {
              } else {
                x := 3
              }
              if ((a > 6)) {
                x := 4
              }
              if (c${'$'}1) {
                x := 5
              }
              if (round${'$'}1) {
                x := 6
                inhale false
              }
              x := h${'$'}1
              x := h${'$'}2
              label end${'$'}
            }
            """.trimIndent(),
            text,
        )
    }

    @Test fun `every variable is declared at the top and lives behind the branch that declared it`() {
        val printed = method(
            Branch(a eq num(0), listOf(Local("deep", Ty.I64), Branch(a eq num(1), listOf(Local("deeper", Ty.BOOL, TRUE)))), listOf(Local("other", Ty.STRING))),
            Assign("deep", App("mk64", a)), Assign("deeper", FALSE),
            front = listOf(Local("first", Ty.UNIT)), after = listOf(Local("late", Ty.INT), Assign("late", a)),
        ).print()
        assertEquals(listOf("  var first: KUnit", "  var deep: I64", "  var deeper: Bool", "  var other: KString", "  var late: Int"), printed.lines.subList(2, 7))
        assertEquals(1, printed.lines.count { it.contains("deeper := true") })
    }

    @Test fun `the names that the printer makes are no names of the method`() {
        val text = lines(
            Local("c\$1", Ty.INT, App("c\$3", emptyList())), Local("h\$1", Ty.INT, App("h\$2", a)), Local("round\$1", Ty.BOOL, Let("c\$2", a, Var("c\$2") eq a)),
            k("one"), k("two"), Havoc("h\$1", Ty.INT), Choice(emptyList(), round = true), Choice(emptyList()),
        )
        assertEquals(
            """
            method m(a: Int)
            {
              var c${'$'}1: Int
              var h${'$'}1: Int
              var round${'$'}1: Bool
              var c${'$'}4: Bool
              var c${'$'}5: Bool
              var h${'$'}3: Int
              var round${'$'}2: Bool
              var c${'$'}6: Bool
              c${'$'}1 := c${'$'}3()
              h${'$'}1 := h${'$'}2(a)
              round${'$'}1 := (let c${'$'}2 == (a) in (c${'$'}2 == a))
              if (c${'$'}4) {
                assert true   // F.kt:1:1 one
                inhale false
              }
              if (c${'$'}5) {
                assert true   // F.kt:1:1 two
                inhale false
              }
              h${'$'}1 := h${'$'}3
              if (round${'$'}2) {
                inhale false
              }
              if (c${'$'}6) {
              }
              label end${'$'}
            }
            """.trimIndent(),
            text,
        )
    }

    @Test fun `text for people stays on one line`() {
        val printed = method(Comment("one\ntwo\r\nthree\u2028four\u0085five"), Check(TRUE, Spot("F.kt", 1, 1), "requires of\tg", kept = true, runtime = false)).print()
        assertEquals(listOf("method m(a: Int)", "{", "  // one two  three four five", "  assert true   // F.kt:1:1 requires of g", "  label end\$", "}"), printed.lines)
        assertEquals(3, printed.checks.single().line)
        // The table of the checks gets the words as they are, so they are one line.
        assertEquals("requires of\tg", printed.checks.single().what)
        for (broken in listOf("requires of\n  g", "a\rb", "a\u0085b", "a\u2028b", "a\u2029b")) {
            assertEquals("the words of a check in m have a line break in them", refused(Check(TRUE, Spot("F.kt", 1, 1), broken, kept = true, runtime = false)))
            assertEquals("the words of a check in m have a line break in them", refused(Unreachable(Spot("F.kt", 1, 1), broken)))
        }
        assertEquals("the words of a check in m have a line break in them", refused(Check(TRUE, Spot("F\n.kt", 1, 1), "overflow", kept = false, runtime = true)))
        // That is what the frontend's labels are held to as well.
        assertEquals(null, spot("F.kt:1:1 requires of\n  g"))
        assertEquals(Spot("F.kt", 1, 1) to "requires of\tg", spot("F.kt:1:1 requires of\tg"))
    }

    @Test fun `a label of the frontend is a place and the words behind it`() {
        assertEquals(Spot("Demo.kt", 12, 5) to "overflow", spot("Demo.kt:12:5 overflow"))
        assertEquals("Demo.kt:12:5", Spot("Demo.kt", 12, 5).toString())
        // As the Lean checker reads it: the label of the file ends at the first `.kt` that has a line and a column behind it.
        assertEquals(Spot("a/My File.kt", 3, 14) to "requires of f", spot("a/My File.kt:3:14 requires of f"))
        assertEquals(Spot("A.kt", 1, 2) to "see B.kt:3:4 there", spot("A.kt:1:2 see B.kt:3:4 there"))
        assertEquals(Spot("A.kt", 1, 2) to "", spot("A.kt:1:2 "))
        for (other in listOf("", "overflow", "A.kt:1 overflow", "A.kt:1:2", "A.java:1:2 overflow", "A.kt:x:2 overflow")) assertEquals(null, spot(other), other)
        assertEquals(Check(TRUE, Spot("Demo.kt", 12, 5), "overflow", kept = true, runtime = true), check(TRUE, "Demo.kt:12:5 overflow", kept = true, runtime = true))
        assertEquals(Unreachable(Spot("Demo.kt", 9, 5), "error"), unreachable("Demo.kt:9:5 error"))
        // Anything else is no label, and nothing is made of it.
        assertEquals("not the label of a check: overflow", assertThrows(IllegalArgumentException::class.java) { check(TRUE, "overflow", kept = true, runtime = true) }.message)
        assertEquals("not the label of a check: A.kt:1 gone", assertThrows(IllegalArgumentException::class.java) { unreachable("A.kt:1 gone") }.message)
    }

    @Test fun `a check that stands twice in the tree is two checks`() {
        val same = k("same")
        val printed = method(same, Choice(listOf(same), round = true), same).print()
        assertEquals(listOf(1, 3, 2), printed.checks.map { it.order })
        assertEquals(3, printed.checks.map { it.line }.toSet().size)
    }

    @Test fun `the same tree gives the same text`() {
        fun make() = golden().program
        assertEquals(make(), make())
        val m = method(k("a"), Local("x", Ty.INT), Havoc("x", Ty.INT), Choice(listOf(k("b")), round = true), after = listOf(k("c")))
        assertEquals(m.print().lines, m.print().lines)
        assertEquals(m.print().checks.map { listOf(it.line, it.order) }, m.print().checks.map { listOf(it.line, it.order) })
    }

    // ---- trees that are refused

    private fun refused(vararg body: St, parameters: List<Pair<String, Ty>> = int, after: List<St> = emptyList(), name: String = "m"): String =
        assertThrows(IllegalArgumentException::class.java) { Method(name, parameters, emptyList(), body.toList(), after).print() }.message!!

    @Test fun `a name is declared once`() {
        assertEquals("x is declared twice in m", refused(Local("x", Ty.INT), Local("x", Ty.INT)))
        assertEquals("x is declared twice in m", refused(Branch(a eq num(0), listOf(Local("x", Ty.INT)), listOf(Local("x", Ty.INT)))))
        assertEquals("a is declared twice in m", refused(Local("a", Ty.INT)))
        assertEquals("m has two parameters with one name", refused(parameters = listOf("a" to Ty.INT, "a" to Ty.BOOL)))
        assertEquals("end\$ is declared twice in m", refused(Local("end\$", Ty.INT)))
        assertEquals("end\$ is the label of m", refused(parameters = listOf("end\$" to Ty.INT)))
        assertEquals("end\$ is the label in every method, so it is the name of none", refused(name = "end\$"))
        // Viper has one space of names, so nothing in a method has the name of the method.
        assertEquals("m is the name of the method, and of something in it as well", refused(Local("m", Ty.INT)))
        assertEquals("m is the name of the method, and of something in it as well", refused(parameters = listOf("m" to Ty.INT)))
        assertEquals("m is the name of the method, and of something in it as well", refused(Assume(Let("m", num(1), TRUE))))
        assertEquals("c\$2", Method("c\$1", int, emptyList(), listOf(Choice(emptyList())), emptyList()).print().lines[2].substringAfter("var ").substringBefore(":"))
    }

    @Test fun `a variable is forgotten with the type that it has`() {
        assertEquals("x is forgotten in m with the type Bool, but its type is Int", refused(Local("x", Ty.INT), Havoc("x", Ty.BOOL)))
        assertEquals(listOf("  var x: Int", "  var h\$1: Int", "  x := h\$1"), method(Local("x", Ty.INT), Havoc("x", Ty.INT)).print().lines.subList(2, 5))
    }

    @Test fun `a variable that is used is declared`() {
        assertEquals("x is assigned in m, but not declared before", refused(Assign("x", a)))
        assertEquals("a is assigned in m, but not declared before", refused(Assign("a", num(1))))
        assertEquals("x is assigned in m, but not declared before", refused(Havoc("x", Ty.INT)))
        assertEquals("x is assigned in m, but not declared before", refused(CallCore("x", "g", listOf(a))))
        assertEquals("x is assigned in m, but not declared before", refused(CallCore(null, "g", listOf(a), listOf("p" to "x"))))
        assertEquals("x is read in m, but not declared before", refused(Local("y", Ty.INT, x)))
        assertEquals("x is read in m, but not declared before", refused(Branch(a eq num(0), listOf(k("in a branch").copy(claim = x eq a)))))
        assertEquals("x is read in m, but not declared before", refused(after = listOf(Assume(Let("t", a, x eq Var("t"))))))
        assertEquals("x is read in m, but not declared before", refused(CallCore(null, "g", listOf(x))))
        // The declaration stands in front, also where the text would be taken by Viper because every declaration is moved to the top.
        assertEquals("x is assigned in m, but not declared before", refused(Assign("x", a), Local("x", Ty.INT)))
        assertEquals("x is assigned in m, but not declared before", refused(Branch(a eq num(0), listOf(Havoc("x", Ty.INT))), Local("x", Ty.INT)))
        assertEquals("x is read in m, but not declared before", refused(Local("y", Ty.INT, x), Local("x", Ty.INT)))
        assertEquals("x is read in m, but not declared before", refused(Local("x", Ty.INT, Op(Bin.ADD, x, num(1)))))
        assertEquals("x is read in m, but not declared before", refused(after = listOf(k("ensures").copy(claim = x eq a), Local("x", Ty.INT))))
    }

    @Test fun `a name that an expression binds is no variable`() {
        assertEquals("a is bound in an expression of m and is a variable of it as well", refused(Assume(Let("a", num(1), TRUE))))
        assertEquals("x is bound in an expression of m and is a variable of it as well", refused(Local("x", Ty.INT), Assume(Forall(listOf("x" to Ty.INT), listOf(listOf(App("f", x))), TRUE))))
    }

    @Test fun `a name is one that Viper takes`() {
        assertEquals("'result' cannot be a name in Viper (in m)", refused(Local("result", Ty.INT)))
        assertEquals("'without' cannot be a name in Viper (in m)", refused(Local("without", Ty.INT)))
        assertEquals("'x'' cannot be a name in Viper (in m)", refused(Local("x'", Ty.INT)))
        assertEquals("'a.b' cannot be a name in Viper (in m)", refused(parameters = listOf("a.b" to Ty.INT)))
        assertEquals("'' cannot be a name in Viper (in m)", refused(Local("", Ty.INT)))
        assertEquals("'1x' cannot be a name in Viper (in m)", refused(Local("1x", Ty.INT)))
        assertEquals("'method' cannot be a name in Viper (in method)", refused(name = "method"))
        assertEquals("'x\ny' cannot be a name in Viper (in m)", refused(Local("x\ny", Ty.INT)))
        assertEquals("a line break in a line of m", refused(Assume(App("f\ng", a))))
        // Names with the forms that the translator gives are taken, whatever the word in front is.
        assertEquals("  var in\$1: Int", method(Local("in\$1", Ty.INT), Local("without\$2", Ty.INT), Local("\$x", Ty.INT), Local("_x", Ty.INT)).print().lines[2])
    }

    @Test fun `nothing jumps backward`() {
        assertEquals("a return behind the end of m", refused(after = listOf(Return)))
        assertEquals("a return behind the end of m", refused(after = listOf(Branch(a eq num(0), emptyList(), listOf(Choice(listOf(Return)))))))
    }

    @Test fun `a call writes each variable once and none of its arguments`() {
        assertEquals("the call of g in m writes a variable twice", refused(Local("x", Ty.INT), CallCore("x", "g", listOf(a), listOf("p" to "x"))))
        assertEquals("the call of g in m writes a variable twice", refused(Local("x", Ty.INT), CallCore(null, "g", listOf(a), listOf("p" to "x", "q" to "x"))))
        assertEquals("the call of g in m writes a variable of its own arguments", refused(Local("x", Ty.INT, a), CallCore("x", "g", listOf(Op(Bin.ADD, x, num(1))))))
        assertEquals("the call of g in m writes a variable of its own arguments", refused(Local("x", Ty.INT, a), CallCore(null, "g", listOf(a, x), listOf("p" to "x"))))
    }
}
