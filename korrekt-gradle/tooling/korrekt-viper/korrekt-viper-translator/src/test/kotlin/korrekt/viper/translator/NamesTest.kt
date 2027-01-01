package korrekt.viper.translator

import korrekt.viper.ViperPrelude
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Random

/** The names of the generated Viper: that two Kotlin names never become one, and that a name which is asked for twice is noticed. */
class NamesTest {
    /** Names that a naming scheme has to survive: words that the model uses itself, words of Viper, and what Kotlin allows between backticks. */
    private val hard = listOf(
        "tag", "of", "inv", "size", "osize", "own", "mk", "c", "res", "t", "result", "x", "o", "k", "q", "f", "e", "ax", "net", "init", "invariant", "ok", "val", "out",
        "Maß", "größe", "ö", "f 3", "p q", "l-1", "k$1", "1x", "2y", "5l", "a b", "a_b", "a\$b", "a__b", "a_20_b", "_", "__", "_5f_", "_a", "a_", "\$", "\$\$", "p", "p1", "p\$1", "p_24_1",
        "this", "_this", "receiver", "_receiver", "given", "_given", "_givenp", "label", "in", "field", "new", "old", "none", "range", "end", "end\$", "sanity", "sanity\$", "",
        "a\nb", "a\u2028b", "日本", "😀", "A", "a", "Z9", "9", "0x", "x0", "_0", "_30_", "__30__",
    )
    private val plain = Regex("[A-Za-z_][A-Za-z0-9_]*")

    /** Undoes [Names.safe], reading it as it is written: `__` is `_`, `_<hex>_` is the character with that number, anything else is itself. */
    private fun unsafe(safe: String): String = buildString {
        var i = 0
        while (i < safe.length) {
            val c = safe[i]
            if (c != '_') { append(c); i++; continue }
            if (safe[i + 1] == '_') { append('_'); i += 2; continue }
            val end = safe.indexOf('_', i + 1)
            append(safe.substring(i + 1, end).toInt(16).toChar()); i = end + 1
        }
    }

    @Test fun `a safe name has letters digits and underscores only and no digit in front`() {
        for (name in hard.filter { it.isNotEmpty() }) assertTrue(plain.matches(Names.safe(name))) { "$name became ${Names.safe(name)}" }
        assertEquals("a_20_b", Names.safe("a b"))
        assertEquals("a__b", Names.safe("a_b"))
        assertEquals("a_24_b", Names.safe("a\$b"))
        assertEquals("_31_x", Names.safe("1x"))
        assertEquals("x1", Names.safe("x1"))
        assertEquals("Ma_df_", Names.safe("Maß"))
        assertEquals("", Names.safe(""))
    }

    @Test fun `two names stay two names when they are made safe`() {
        assertEquals(hard.size, hard.toSet().size)
        assertEquals(hard.size, hard.map { Names.safe(it) }.toSet().size)
        for (name in hard) assertEquals(name, unsafe(Names.safe(name)))
        // Whatever the characters: what is made safe can be read back, so no two names give the same text.
        val random = Random(20261230); val alphabet = "ab_19\$ ä-_Z0"
        repeat(5000) {
            val name = buildString { repeat(random.nextInt(7)) { append(alphabet[random.nextInt(alphabet.length)]) } }
            assertEquals(name, unsafe(Names.safe(name)))
        }
    }

    @Test fun `the name of a declaration keeps its packages apart`() {
        assertEquals("k\$bank\$core\$Job", Names.global(listOf("bank", "core", "Job")))
        assertEquals("k\$Job", Names.global(listOf("", "Job")))
        val names = listOf(listOf("a", "b"), listOf("a\$b"), listOf("a_b"), listOf("a.b"), listOf("ab"), listOf("a", "", "b", "c"), listOf("a", "b_c"), listOf("a_", "b"), listOf("a", "_b"))
        assertEquals(names.size, names.map { Names.global(it) }.toSet().size)
        // Each part is one safe name, so a `$` is never doubled inside: `$$` always starts what is generated for the declaration.
        for (parts in names + hard.map { listOf("p", it, "q") }) assertFalse("\$\$" in Names.global(parts)) { "$parts" }
    }

    @Test fun `the variables of one scope differ from each other and from every declaration`() {
        val names = Names(); val all = ArrayList<String>()
        for (name in hard.filter { it.isNotEmpty() }) { all += names.local(name); all += names.bound(name); all += names.temp() }
        assertEquals(all.size, all.toSet().size)
        // A declaration starts with `k$`; a variable called k does not.
        for (name in all) assertFalse(name.startsWith("k\$")) { name }
        for (name in all) assertTrue(Regex("[A-Za-z_][A-Za-z0-9_]*\\\$q?[0-9]+").matches(name)) { name }
        assertEquals("k_\$0", Names().local("k"))
        assertEquals("k_\$q0", Names().bound("k"))
        assertEquals("result\$0", Names().local("result"))
        // A variable `t` of the code and a value in between share the counter, so they never meet.
        val scope = Names(); assertNotEquals(scope.local("t"), scope.temp())
    }

    @Test fun `the parts of a function differ for every parameter part and level`() {
        val parameters = listOf("p", "p1", "p0", "p\$1", "p\$0", "p_24_1", "x1", "x10", "x", "ok", "val", "out", "this", "_this", "receiver", "_receiver", "given", "_given", "_givenp", "givenp", "1", "0", "\$1", "")
        val outs = parameters.map { Names.out(it) } + listOf(Names.OUT_THIS, Names.OUT_RECEIVER) + parameters.map { Names.OUT_GIVEN + Names.out(it) }
        assertEquals(outs.size, outs.toSet().size)
        val parts = listOf(Part.Ok, Part.Val) + outs.map { Part.Out(it) }
        val all = ArrayList<String>()
        for (function in listOf("k\$f", "k\$f\$1", "k\$f1", "k\$bank\$f")) for (part in parts) for (level in listOf(Level.TOP, Level.MIDDLE, Level.BOTTOM)) all += coreName(function, part, level)
        assertEquals(all.size, all.toSet().size)
        assertEquals("k\$f\$\$out\$p\$1", coreName("k\$f", Part.Out(Names.out("p")), Level.MIDDLE))
        assertEquals("k\$f\$\$out\$p1", coreName("k\$f", Part.Out(Names.out("p1")), Level.TOP))
        assertEquals("k\$f\$\$out\$p_24_1", coreName("k\$f", Part.Out(Names.out("p\$1")), Level.TOP))
    }

    @Test fun `a parameter name that is not made safe can be taken for a level`() {
        // Why `Part.Out` gets the name from `Names.out` and never the Kotlin name: `p$1` at the top would be `p` one level below.
        assertEquals(coreName("k\$f", Part.Out("p"), Level.MIDDLE), coreName("k\$f", Part.Out("p\$1"), Level.TOP))
        assertNotEquals(coreName("k\$f", Part.Out(Names.out("p")), Level.MIDDLE), coreName("k\$f", Part.Out(Names.out("p\$1")), Level.TOP))
    }

    @Test fun `a name has one owner`() {
        val owners = Owners()
        assertEquals("k\$a\$\$f\$x", owners.claim("k\$a\$\$f\$x", listOf("A", "x"), "the property 'x' of class a (A.kt:1)"))
        // The owner may ask again, with whatever words.
        assertEquals("k\$a\$\$f\$x", owners.claim("k\$a\$\$f\$x", listOf("A", "x"), "the property 'x' of class a"))
        assertEquals("the property 'x' of class a (A.kt:1)", owners.owner("k\$a\$\$f\$x"))
        // Somebody else does not get it, also not with the same words: two things are never made one.
        val clash = assertThrows(NameClash::class.java) { owners.claim("k\$a\$\$f\$x", listOf("B", "x"), "the property 'x' of class a (B.kt:7)") }
        assertEquals("internal error: the Viper name 'k\$a\$\$f\$x' is wanted for the property 'x' of class a (B.kt:7), and it is the name of the property 'x' of class a (A.kt:1) already", clash.message)
        assertThrows(NameClash::class.java) { owners.claim("k\$a\$\$f\$x", listOf("A", "y"), "the property 'x' of class a (A.kt:1)") }
        // The twin: another name for the other owner is fine, and the first owner still has its own.
        assertEquals("k\$a\$\$f\$y", owners.claim("k\$a\$\$f\$y", listOf("B", "x"), "the property 'x' of class a (B.kt:7)"))
        assertEquals("the property 'x' of class a (A.kt:1)", owners.owner("k\$a\$\$f\$x"))
        assertNull(owners.owner("k\$a\$\$f\$z"))
    }

    @Test fun `what is no name in Viper is refused`() {
        val owners = Owners()
        for (name in listOf("", "5l\$1", "größe\$1", "a b", "a-b", "a.b", "a\nb")) {
            val refused = assertThrows(NameClash::class.java) { owners.claim(name, "x", "a test") }
            assertEquals("internal error: '$name', wanted as the Viper name of a test, is no name in Viper", refused.message)
            assertNull(owners.owner(name))
        }
        for (name in listOf("a", "_", "a\$1", "\$", "k\$a\$\$f\$_35_l")) assertEquals(name, owners.claim(name, name, "a test"))
    }

    @Test fun `the names that a text declares`() {
        val text = """
            // domain Comment { function not(): Int }
            domain D[T] {
              function f(x: T): Int
              function g${'$'}1(): D[T]
              axiom named${'$'}a { forall x: T :: { f(x) } f(x) >= 0 }
              axiom { f(g${'$'}1()) == 0 }
            }
            method m${'$'}(x: Int)
            {
              assert false
            }
        """.trimIndent()
        assertEquals(listOf("D", "f", "g\$1", "named\$a", "m\$"), Owners.declared(text))
    }

    @Test fun `the names of the prelude are taken`() {
        val declared = Owners.declared(ViperPrelude.source)
        for (name in listOf("I32", "I64", "Opt", "nul", "some", "isSome", "get", "KUnit", "unit", "KString", "Lit", "lit\$", "opt\$nul", "opt\$some", "opt\$same", "opt\$only", "i32", "mk32", "app1\$ok", "app3\$val")) {
            assertTrue(name in declared) { "$name is not read from the prelude" }
        }
        assertEquals(declared.size, declared.toSet().size)
        val owners = Owners.after(ViperPrelude.source, "the prelude")
        for (name in declared) assertEquals("the prelude", owners.owner(name))
        val clash = assertThrows(NameClash::class.java) { owners.claim("some", listOf("X"), "the constructor of class some") }
        assertEquals("internal error: the Viper name 'some' is wanted for the constructor of class some, and it is the name of the prelude already", clash.message)
        // The twin: the name that the model gives such a class is free. Nothing of the prelude starts like a name from Kotlin.
        assertEquals("k\$some\$\$mk", owners.claim(Names.global(listOf("some")) + "\$\$mk", listOf("X"), "the constructor of class some"))
        for (name in declared) assertFalse(name.startsWith("k\$") || Regex("[A-Za-z_][A-Za-z0-9_]*\\\$q?[0-9]+").matches(name)) { name }
    }
}
