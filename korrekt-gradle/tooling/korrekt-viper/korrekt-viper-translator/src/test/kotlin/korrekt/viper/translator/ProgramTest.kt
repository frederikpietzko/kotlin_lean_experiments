package korrekt.viper.translator

import korrekt.viper.ViperPrelude
import korrekt.viper.ViperProblem
import korrekt.viper.ViperSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A whole problem: its text, and the tables that say which line is which. A wrong line would put an error at a wrong place of the Kotlin code. */
class ProgramTest {
    private fun resource(name: String) = ProgramTest::class.java.getResource("/korrekt/viper/translator/$name")!!.readText()
    private val sources = listOf(ViperSource("/src/F.kt", "F.kt"))
    private fun proof(method: Method) = Proof("p.${method.name}", "/src/F.kt", 7, method)

    /** A method with [checks] checks, some in branches and in a round, and with [locals] variables: so every method has other lines. Each check says in its words whose it is. */
    private fun method(name: String, checks: Int, locals: Int): Method {
        val body = ArrayList<St>()
        for (i in 1..locals) body += Local("v$i", Ty.INT, num(i))
        for (i in 1..checks) {
            val check = Check(Op(Bin.GT, Var("a"), num(i)), Spot("F.kt", 10 * i, i), "check $i of $name", kept = i % 2 == 0, runtime = false)
            body += when (i % 4) { 0 -> Branch(Var("a") eq num(i), listOf(check)); 3 -> Choice(listOf(check), round = true); else -> check }
        }
        return Method(name, listOf("a" to Ty.INT), emptyList(), body, listOf(Check(TRUE, Spot("F.kt", 1, 1), "last of $name", kept = false, runtime = false)))
    }

    /** Looks at every line that the tables of [problem] name. */
    private fun consistent(problem: ViperProblem, methods: List<Method>) {
        assertTrue(problem.program.endsWith("\n") && !problem.program.endsWith("\n\n") && '\r' !in problem.program)
        val lines = problem.program.removeSuffix("\n").split("\n")
        assertEquals(methods.map { it.name }, problem.functions.map { it.method })
        var before = 0
        for ((f, m) in problem.functions.zip(methods)) {
            assertTrue(f.first > before && f.last > f.first, "the lines of ${f.method}")
            before = f.last
            assertTrue(lines[f.first - 1].startsWith("method ${f.method}("), lines[f.first - 1])
            assertEquals("}", lines[f.last - 1])
            assertEquals(m.print().lines, lines.subList(f.first - 1, f.last))
            assertEquals("// ${f.readable}", lines[f.first - 2])
            assertEquals("p.${m.name} /src/F.kt 7", "${f.readable} ${f.path} ${f.line}")
        }
        // Every assert of the program is a check of the table or the one that must fail, and each check is the assert of its line, in its method.
        val asserts = lines.indices.filter { lines[it].trimStart().startsWith("assert ") }.map { it + 1 }
        assertEquals(asserts, problem.checks.map { it.at } + problem.sanity)
        for (c in problem.checks) {
            val line = lines[c.at - 1]
            assertTrue(line.endsWith("   // ${c.label}:${c.line}:${c.column} ${c.what}"), line)
            val function = problem.functionAt(c.at)!!
            assertTrue(c.what.endsWith(" of ${function.method}"), "${c.what} in ${function.method}")
        }
        for ((f, m) in problem.functions.zip(methods)) {
            val own = problem.checks.filter { it.at in f.first..f.last }
            assertEquals(m.print().checks.map { listOf(f.first + it.line, it.at.line, it.at.column, it.what, it.order) }, own.map { listOf(it.at, it.line, it.column, it.what, it.order) })
            assertEquals((1..own.size).toList(), own.map { it.order }.sorted())
        }
        assertEquals("  assert false   // sanity", lines[problem.sanity - 1])
        assertEquals(listOf("method sanity\$()", "{", "  assert false   // sanity", "}"), lines.takeLast(4))
        assertNull(problem.functionAt(problem.sanity))
        assertEquals(problem.checks.size, problem.table.lines().count { it.isNotEmpty() })
    }

    @Test fun `a whole program and the table of its checks`() {
        val problem = golden()
        assertEquals(resource("golden.vpr"), problem.program)
        assertEquals(resource("golden-checks.txt"), problem.table)
        assertEquals(101, problem.sanity)
        assertEquals(listOf("k\$demo\$sum 31..83 demo.sum /src/Demo.kt:3", "k\$demo\$one 86..96 demo.one /src/Other.kt:1"), problem.functions.map { "${it.method} ${it.first}..${it.last} ${it.readable} ${it.path}:${it.line}" })
        assertEquals(listOf("/src/Demo.kt Demo.kt", "/src/Other.kt Other.kt"), problem.sources.map { "${it.path} ${it.label}" })
        assertEquals("viper", problem.format)
        assertEquals(2, problem.claims)
    }

    @Test fun `every line that the tables name is the line that is meant`() {
        // Parts with one line and with many, with and without a line break at the end, with every kind of line break, with empty lines.
        val domains = listOf(
            "// one line", "domain A {\n  function fa(): Int\n}\n", "domain B {\r\n  function fb(): Int\r\n}", "domain C {\r\n  function fc(): Int\n}\r\n", "// two lines\n\n// and an empty one between them\n", "",
            "domain D {\n  axiom {\n    fa() ==\n      fb()\n  }\n}",
        )
        val facts = listOf(Fact("K\$g", App("fa", emptyList()) eq num(1)), Fact("DEF\$g", Forall(listOf("i" to Ty.INT), listOf(listOf(App("f", Var("i")))), App("f", Var("i")) eq Var("i"))))
        val methods = listOf(method("m1", 0, 0), method("m2", 1, 3), method("m3", 9, 1), method("m4", 4, 0), method("m5", 13, 7))
        val problem = assemble(domains, facts, methods.map { proof(it) }, sources, "// a prelude of two lines\n// without a line break at its end")
        consistent(problem, methods)
        val lines = problem.program.split("\n")
        assertEquals(listOf("// a prelude of two lines", "// without a line break at its end", "", "// one line", "", "domain A {", "  function fa(): Int", "}", "", "domain B {", "  function fb(): Int", "}", ""), lines.take(13))
        assertEquals(listOf("domain C {", "  function fc(): Int", "}", "", "// two lines", "", "// and an empty one between them", "", "", "", "domain D {", "  axiom {", "    fa() ==", "      fb()", "  }", "}", ""), lines.subList(13, 30))
        assertEquals(listOf("domain Fact\$K\$g {", "  function use\$K\$g(): Bool", "  axiom { use\$K\$g() ==> (fa() == 1) }", "}", "", "domain Fact\$DEF\$g {", "  function use\$DEF\$g(): Bool", "  axiom { use\$DEF\$g() ==> (forall i: Int :: { f(i) } (f(i) == i)) }", "}", "", "// p.m1", "method m1(a: Int)"), lines.subList(30, 42))
        // The same parts give the same program.
        val again = assemble(domains, facts, methods.map { proof(it) }, sources, "// a prelude of two lines\n// without a line break at its end")
        assertEquals(problem.program, again.program)
        assertEquals(problem.table, again.table)
    }

    @Test fun `a program starts with the prelude and ends with the method that must fail`() {
        val methods = listOf(method("m1", 3, 1))
        val problem = assemble(emptyList(), emptyList(), methods.map { proof(it) }, sources)
        consistent(problem, methods)
        assertTrue(problem.program.startsWith(ViperPrelude.source))
        val prelude = ViperPrelude.source.lines().dropLastWhile { it.isEmpty() }.size
        assertEquals(prelude + 3, problem.functions.single().first)
        // Nothing but the prelude and the method that must fail.
        val empty = assemble(emptyList(), emptyList(), emptyList(), emptyList())
        consistent(empty, emptyList())
        assertEquals(prelude + 5, empty.sanity)
        assertTrue(empty.checks.isEmpty() && empty.functions.isEmpty() && empty.table.isEmpty())
    }

    @Test fun `the method that must fail is the last line with its words whatever the checks say`() {
        val tricky = Method("m", emptyList(), emptyList(), listOf(Check(FALSE, Spot("F.kt", 1, 1), "sanity of m", kept = true, runtime = false), Unreachable(Spot("F.kt", 2, 1), "Sanity of m")), emptyList())
        val problem = assemble(emptyList(), emptyList(), listOf(proof(tricky)), sources)
        consistent(problem, listOf(tricky))
        val lines = problem.program.split("\n")
        assertEquals(problem.sanity, lines.indices.last { "assert false" in lines[it] && "sanity" in lines[it].lowercase() } + 1)
    }

    @Test fun `a fact is a domain with a switch`() {
        val fact = Fact("K\$k\$demo\$f", Op(Bin.GT, App("c0", emptyList()), num(0)))
        assertEquals("use\$K\$k\$demo\$f()", fact.switch.text())
        val user = Method("m", emptyList(), listOf(Assume(fact.switch)), emptyList(), emptyList())
        val text = assemble(listOf("domain M { function c0(): Int }"), listOf(fact), listOf(proof(user)), sources, "").program
        assertTrue("\ndomain Fact\$K\$k\$demo\$f {\n  function use\$K\$k\$demo\$f(): Bool\n  axiom { use\$K\$k\$demo\$f() ==> (c0() > 0) }\n}\n" in text, text)
        assertTrue("\n  inhale use\$K\$k\$demo\$f()\n" in text, text)
    }

    @Test fun `a carriage return alone is no line break of a program`() {
        // Viper counts it as the end of a line, and a comment goes on behind it: what stands behind it would be code here and a comment there.
        fun refused(domains: List<String>, prelude: String) = assertThrows(IllegalArgumentException::class.java) { assemble(domains, emptyList(), emptyList(), sources, prelude) }.message
        val message = "a part of the program has a carriage return that is not followed by a line feed"
        assertEquals(message, refused(listOf("// the class a\raxiom { false }"), ""))
        assertEquals(message, refused(listOf("domain C {\r  function fc(): Int\r}\r"), ""))
        assertEquals(message, refused(emptyList(), "// a prelude\r\n// with\rone"))
        assertEquals(message, refused(listOf("domain A {}", "domain B {}\r"), ""))
        // With a line feed behind it, it is the end of a line, and none of it gets into the program.
        val program = assemble(listOf("domain A {\r\n}\r\n"), emptyList(), emptyList(), sources, "// a prelude\r\n").program
        assertTrue(program.startsWith("// a prelude\n\ndomain A {\n}\n\n//") && '\r' !in program, program)
    }

    @Test fun `methods have different names`() {
        val one = method("m1", 1, 0)
        assertThrows(IllegalArgumentException::class.java) { assemble(emptyList(), emptyList(), listOf(proof(one), proof(method("m1", 2, 0))), sources) }
        assertThrows(IllegalArgumentException::class.java) { assemble(emptyList(), emptyList(), listOf(proof(method("sanity\$", 1, 0))), sources) }
    }
}
