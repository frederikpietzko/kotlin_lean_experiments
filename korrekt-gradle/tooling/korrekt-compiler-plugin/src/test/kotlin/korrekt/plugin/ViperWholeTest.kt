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
 * Where the parts of the Viper backend meet, and where a build meets what is around it. The false programs here could be proved
 * without the guard that refuses them, and the JVM says otherwise. (The Lean backend proves them.)
 *
 *  - A lambda of Kotlin holds the variables that it uses and reads them when it runs. The frontend hands over what a function value
 *    uses as it is where the lambda is written, which is the same only for what never changes: with a `var` that names an object,
 *    the value got a property of the object that the variable named then.
 *  - A package says nothing about who wrote a declaration: another module of the build can declare `korrekt.parallel`, and with an
 *    option of the compiler `kotlin.let`. The frontend knows both by their full names.
 *  - A `var` with `@JvmField` is a public field, which Java assigns without the setter.
 *  - What a function value returns is an `Object` for the JVM. Nothing checks it, so a `@Trusted` function of Java returns null
 *    where the type of Kotlin has none.
 *
 * Next to each of them is the same code as it may be written, which is proved.
 */
class ViperWholeTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String, val classes: File)

    /**
     * Compiles [files] (path to text) into the folder [into]: as a core with the Viper backend, or with [library] as a library of the
     * build, which no plugin sees. The errors as `file:line: first line of the message`. [front] and [behind]: classes on the class
     * path in front of korrekt-api and Kotlin's library, and behind them. [options]: more options of the plugin. [more] sets other
     * options of the compiler.
     */
    private fun compile(into: String, vararg files: Pair<String, String>, library: Boolean = false, front: List<File> = emptyList(), behind: List<File> = emptyList(), options: List<String> = emptyList(), more: K2JVMCompilerArguments.() -> Unit = {}): Compiled {
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.path.substringAfterLast('/')}:${it.line}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        for ((name, text) in files) File(sources, name).apply { parentFile.mkdirs() }.writeText(text)
        val given = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core") + options
        K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(sources.path)
            destination = File(out, "$into/classes").path
            classpath = (front.map { it.path } + System.getProperty("korrekt.api") + behind.map { it.path }).joinToString(File.pathSeparator)
            noStdlib = true; jvmTarget = "17"
            if (!library) {
                pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
                pluginOptions = given.map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
            }
            more()
        })
        return Compiled(errors, File(out, "$into/report.txt").takeIf { it.exists() }?.readText() ?: "", File(out, "$into/classes"))
    }

    private fun Compiled.proved(functions: Int) { assertEquals(emptyList<String>(), errors); assertTrue(report.startsWith("$functions functions proved ($functions automatically, 0 by hand)"), report) }

    // ---------------------------------------------------------------- a function value and a `var` that names an object

    private val box = "class Box(val v: Int, var w: Int)\nfun call1(g: (Int) -> Int, x: Int): Int = g(x)\nfun call2(g: (Int) -> Int, x: Int): Int = g(x)\n"
    private val stale = "outside the strict core: a function value can run at any time and in any thread, so it cannot use 'c', which is a 'var'; read 'c.v' into a 'val' first"

    @Test fun `a function value reads an object through a val, a parameter, and what stands in front of a reference`() {
        // On the JVM: viaVal(10, 20) = 10, viaParameter(Box(10, 0)) = 10, bound(10, 20) = 10. A `val` names one object for good, and
        // Kotlin finds what stands in front of `::` where the reference is written, also when that is a `var`.
        compile("whole-held", "Core.kt" to head + box + """
            data class P(val v: Int)
            fun P.pick(y: Int): Int = if (y > 0) v else 0
            fun viaVal(a: Int, b: Int): Int {
                requires { a == 10 && b == 20 }
                ensures { r: Int -> r == 10 }
                var c = Box(a, 0)
                val d = c
                val g = { y: Int -> if (y > 0) d.v else 0 }
                c = Box(b, 0)
                return call1(g, 1) + c.w
            }
            fun viaParameter(@Borrow p: Box): Int { ensures { r: Int -> r == p.v }; val g = { y: Int -> if (y > 0) p.v else 0 }; return call1(g, 1) }
            fun bound(a: Int, b: Int): Int {
                requires { a == 10 && b == 20 }
                ensures { r: Int -> r == 10 }
                var c = P(a)
                val g = c::pick
                c = P(b)
                return call1(g, 1)
            }
        """.trimIndent()).proved(9)
    }

    @Test fun `a function value that reads an object through a var is not the value that Kotlin makes`() {
        // On the JVM stale(10, 20) and late(10, 20) are 20: the lambda reads `c.v` of the object that `c` names when it runs. In
        // `late` the lambda is written first, then the second argument gives `c` another object, then the function runs the lambda.
        val found = compile("whole-stale", "Core.kt" to head + box + """
            fun stale(a: Int, b: Int): Int {
                requires { a == 10 && b == 20 }
                ensures { r: Int -> r == 10 }
                var c = Box(a, 0)
                val g = { y: Int -> if (y > 0) c.v else 0 }
                c = Box(b, 0)
                return call1(g, 1)
            }
            fun late(a: Int, b: Int): Int {
                requires { a == 10 && b == 20 }
                ensures { r: Int -> r == 10 }
                var c = Box(a, 0)
                return call2({ y: Int -> if (y > 0) c.v else 0 }, run { c = Box(b, 0); 1 })
            }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:10: $stale", "Core.kt:18: $stale"), found)
    }

    @Test fun `a lambda in a clause reads the object that a var names where the clause stands`() {
        // On the JVM turns(10, 20, n) is 20, and its invariant holds each time: the lambda is made and run where the clause stands.
        // The invariant of `still` says that the lambda goes on reading the first object, which is false after the first round.
        fun loop(name: String, claim: String) = """
            fun $name(a: Int, b: Int, n: Int): Int {
                requires { a == 10 && b == 20 && n in 1..3 }
                ensures { r: Int -> r == 10 || r == 20 }
                var c = Box(a, 0)
                var i = 0
                while (i < n) {
                    invariant { i in 0..n && same({ y: Int -> if (y > 0) 0 else c.v }, 0) == $claim }
                    decreases { n - i }
                    c = Box(b, 0)
                    i = i + 1
                }
                return c.v
            }
        """.trimIndent() + "\n"
        val same = "fun same(g: (Int) -> Int, x: Int): Int { ensures { r: Int -> r == g(x) }; return g(x) }\n"
        compile("whole-clause", "Core.kt" to head + box + same + loop("turns", "(if (i == 0) a else b)")).proved(5)
        val found = compile("whole-clause-stale", "Core.kt" to head + box + same + loop("still", "a")).errors
        assertEquals(listOf("Core.kt:13: cannot prove in still: invariant"), found)
    }

    // ---------------------------------------------------------------- a library of the build with a name of korrekt or of Kotlin

    /** A module of the build that is not verified: a `korrekt.parallel` with one parameter more, which runs its first function twice. */
    private fun fakeKorrekt(into: String) = compile(into, "Fake.kt" to "package korrekt\nfun <A, B, R> parallel(first: () -> A, second: () -> B, combine: (A, B) -> R, again: Int): R { first(); return combine(first(), second()) }\n", library = true)
        .also { assertEquals(emptyList<String>(), it.errors) }.classes
    /** The same for Kotlin's library: a `kotlin.let` for an `Int`, which the compiler takes in front of Kotlin's own, and which runs the lambda twice. */
    private fun fakeKotlin(into: String) = compile(into, "Fake.kt" to "package kotlin\nfun Int.let(block: (Int) -> Int): Int = block(block(this))\n", library = true) { allowKotlinPackage = true }
        .also { assertEquals(emptyList<String>(), it.errors) }.classes
    private fun elsewhere(at: String, name: String, whose: String, library: File, anchor: String) =
        Regex(Regex.escape("$at: outside the strict core: $name here is not the one of $whose: it is declared in ") + ".*" + Regex.escape(library.path.substringAfter(out.path)) + ", and " + Regex.escape(anchor) + " is in .+; a declaration that only has that name is not supported")

    @Test fun `a function of a library of the build that is named like one of korrekt is not that function`() {
        // On the JVM twice() is 2: the call is the one of the library next to the core, which runs the first half twice.
        val found = compile("whole-names-korrekt", "Core.kt" to head + """
            fun twice(): Int {
                ensures { r: Int -> r == 1 }
                var n = 0
                return parallel({ n = n + 1; n }, { 0 }, { x: Int, y: Int -> x + y }, 0)
            }
        """.trimIndent(), behind = listOf(fakeKorrekt("whole-fake-korrekt"))).errors
        assertEquals(1, found.size, "$found")
        assertTrue(elsewhere("Core.kt:6", "korrekt.parallel", "korrekt", File(out, "whole-fake-korrekt/classes"), "korrekt.BrokenPromise").matches(found[0]), found[0])
    }

    @Test fun `a function of a library of the build that is named like one of Kotlin is not that function`() {
        // On the JVM inc(1) is 3: for an Int the compiler takes the `let` of the library next to the core, which runs the lambda twice.
        val found = compile("whole-names-kotlin", "Core.kt" to head + """
            fun inc(x: Int): Int {
                requires { x in 0..10 }
                ensures { r: Int -> r == x + 1 }
                return x.let { it + 1 }
            }
        """.trimIndent(), behind = listOf(fakeKotlin("whole-fake-kotlin"))).errors
        assertEquals(1, found.size, "$found")
        assertTrue(elsewhere("Core.kt:6", "kotlin.let", "Kotlin's library", File(out, "whole-fake-kotlin/classes"), "kotlin.Metadata").matches(found[0]), found[0])
    }

    @Test fun `next to such a library the functions of korrekt and of Kotlin are what they are`() {
        // The same class path. `parallel` with three arguments is korrekt's, and `let` for a Boolean is Kotlin's.
        compile("whole-names-real", "Core.kt" to head + """
            fun once(): Int {
                ensures { r: Int -> r == 1 }
                var n = 0
                return parallel({ n = n + 1; n }, { 0 }, { x: Int, y: Int -> x + y })
            }
            fun flip(x: Boolean): Boolean { ensures { r: Boolean -> r == !x }; return x.let { !it } }
        """.trimIndent(), behind = listOf(fakeKorrekt("whole-fake-korrekt-real"), fakeKotlin("whole-fake-kotlin-real"))).proved(2)
    }

    @Test fun `a class of a library of the build that is named like one of korrekt is not that class`() {
        // Never proved. In front of korrekt-api on the class path, the annotation of the library is what `@Borrow` names, and the
        // stage for objects knows `korrekt.Borrow` by its full name.
        val fake = compile("whole-fake-class", "Fake.kt" to "package korrekt\n@Target(AnnotationTarget.VALUE_PARAMETER)\nannotation class Borrow\n", library = true).also { assertEquals(emptyList<String>(), it.errors) }.classes
        val code = "class Counter(var n: Int)\nfun read(@Borrow c: Counter): Int { ensures { r: Int -> r == c.n }; return c.n }\n"
        val found = compile("whole-names-class", "Core.kt" to head + code, front = listOf(fake)).errors
        assertEquals(listOf("Core.kt:4: outside the strict core: korrekt.Borrow here is not the one of korrekt: a declaration that only has that name is not supported"), found)
        // Behind korrekt-api it is nothing: the class of that name is korrekt's.
        compile("whole-names-class-real", "Core.kt" to head + code, behind = listOf(fake)).proved(1)
    }

    // ---------------------------------------------------------------- a field that Java assigns

    private val field = "it is a public field of its class then, which Java assigns without the setter, so a null where the type has none, or a value that an 'init' condition forbids, gets into the object whatever the setter allows, and a proof takes every object for one that only the core has changed. This is not supported in a core; without '@JvmField' only the setter assigns it"

    @Test fun `a var with JvmField is a field that Java assigns without the setter`() {
        // On the JVM, after `b.name = null` and `p.n = -1` in Java: read(b) throws a NullPointerException, and dist(p) is -1.
        val found = compile("whole-field", "Core.kt" to head + """
            data class Name(val s: Int)
            class Box(@JvmField var name: Name, var n: Int)
            fun read(@Borrow b: Box): Int { ensures { r: Int -> r == b.name.s }; return b.name.s }
            class Pos(@JvmField internal var n: Int) { init { require(n >= 0) } }
            fun dist(@Borrow p: Pos): Int { ensures { r: Int -> r >= 0 }; return p.n }
        """.trimIndent(), options = listOf("boundary=total")).errors
        assertEquals(listOf("Core.kt:4: outside the strict core: the 'var' name has '@JvmField': $field", "Core.kt:6: outside the strict core: the 'var' n has '@JvmField': $field"), found)
    }

    @Test fun `a val with JvmField is a field that nobody assigns`() {
        compile("whole-field-real", "Core.kt" to head + """
            data class Name(val s: Int)
            class Box(@JvmField val name: Name, var n: Int)
            fun read(@Borrow b: Box): Int { ensures { r: Int -> r == b.name.s }; return b.name.s }
        """.trimIndent(), options = listOf("boundary=total")).proved(1)
    }

    // ---------------------------------------------------------------- what a function value returns

    private val shapes = "sealed interface Sh\ndata class Ci(val r: Int) : Sh\ndata class Sq(val s: Int) : Sh\n@JvmInline value class Meters(val m: Int)\n"
    private fun unchecked(name: String, result: String) = "outside the strict core: the '@Trusted' function $name returns $result: a function that is not written in Kotlin (a lambda of Java) can return null there although the type has none, nothing checks its result, and a proof takes the result for what its type says. This is not supported in a core yet; the result of a '@Trusted' function can be an Int, a Long, a Boolean, a value class, Unit, or a type with '?'"

    @Test fun `a trusted function whose result is an object can return null unseen`() {
        // On the JVM, with a lambda of Java that returns null: kind is 3, pick throws a NullPointerException in verified code, and
        // seen is 2.
        val found = compile("whole-trusted", "Core.kt" to head + shapes + """
            fun kind(@Trusted f: (Int) -> Sh): Int {
                ensures { r: Int -> r == 1 || r == 2 }
                val x = f(0)
                return if (x is Ci) 1 else if (x is Sq) 2 else 3
            }
            fun pick(@Trusted f: (Int) -> Ci): Int { ensures { r: Int -> r == f(1).r }; val n = f(1); return n.r }
            fun seen(@Trusted f: (Int) -> ((Int) -> Int)): Int { ensures { r: Int -> r == 1 }; val y: ((Int) -> Int)? = f(0); return if (y == null) 2 else 1 }
        """.trimIndent(), options = listOf("boundary=total")).errors
        assertEquals(listOf("Core.kt:7: ${unchecked("f", "bank.core.Sh")}", "Core.kt:12: ${unchecked("f", "bank.core.Ci")}", "Core.kt:13: ${unchecked("f", "kotlin.Function1<kotlin.Int, kotlin.Int>")}"), found)
    }

    @Test fun `a trusted function whose result is a number, a value class, nothing or a type with a null is what its type says`() {
        // On the JVM, with a lambda of Java that returns null: boxed, flag and deep end with a BrokenPromise (the result is taken out
        // of its box at the call), unit is 1, and maybe is 2, which its claim allows.
        compile("whole-trusted-real", "Core.kt" to head + shapes + """
            fun boxed(@Trusted f: (Int) -> Int): Int { ensures { r: Int -> r == 1 }; val y: Int? = f(0); return if (y == null) 2 else 1 }
            fun flag(@Trusted f: (Int) -> Boolean): Int { ensures { r: Int -> r == 1 }; val y: Boolean? = f(0); return if (y == null) 2 else 1 }
            fun deep(@Trusted f: (Int) -> Meters): Int { ensures { r: Int -> r == 1 }; val y: Meters? = f(0); return if (y == null) 2 else 1 }
            fun unit(@Trusted f: (Int) -> Unit): Int { ensures { r: Int -> r == 1 }; val u = f(0); return if (u == Unit) 1 else 2 }
            fun maybe(@Trusted f: (Int) -> Ci?): Int { ensures { r: Int -> r == 1 || r == 2 }; val y = f(0); return if (y == null) 2 else 1 }
        """.trimIndent(), options = listOf("boundary=total")).proved(5)
    }
}
