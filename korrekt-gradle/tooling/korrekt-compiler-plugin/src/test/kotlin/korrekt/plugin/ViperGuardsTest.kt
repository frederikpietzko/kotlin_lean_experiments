package korrekt.plugin

import korrekt.frontend.MODULE
import korrekt.frontend.elements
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
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirContractDescriptionOwner
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * What a proof would take from somebody who is not checked, and does not:
 *
 *  - The compiler believes a `contract { }` of Kotlin. One that says more than its function does made it leave out a cast, a null
 *    check or the end of a function, and each of these was a false proof once. Every place has a check of its own; here is the
 *    root: a function of a core has no such contract.
 *  - The check of the code outside of the core reads no Java file. With a total boundary, a module has none.
 *  - A reader believes that `ensures { .. }` is a claim. It is one only if `ensures` is korrekt's.
 *
 * And programs that were once refused with a message that was not true: a label in front of a loop and an annotation with
 * other annotations in it (both read as `@Suppress` with a computed name), and a value that is dropped where Unit is wanted
 * (refused as an `as` cast). Each of these has the program next to it that would be accepted if the correction went too far.
 *
 * What the JVM says is in the comments. The Lean backend proves the false programs here unless a comment says otherwise.
 */
class ViperGuardsTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"
    /** The first lines of a core file with a contract of Kotlin: four of them. */
    private val contracts = "@file:OptIn(kotlin.contracts.ExperimentalContracts::class)\n${head}import kotlin.contracts.*\n"

    private class Compiled(val errors: List<String>, val report: String, val classes: File)

    /**
     * Compiles [files] (path to text; Java files too) into the folder [into]: as a module with the core `bank.core` and the Viper
     * backend, or with [library] as a library of the build, which no plugin sees. The errors as `file:line: first line of the
     * message`. [behind]: classes on the class path behind korrekt-api and Kotlin's library. [options]: more options of the plugin.
     */
    private fun compile(into: String, vararg files: Pair<String, String>, library: Boolean = false, behind: List<File> = emptyList(), options: List<String> = emptyList()): Compiled {
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.path.substringAfterLast('/')}:${it.line}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        // A Java class is found by the folders of its package.
        for ((name, text) in files) File(sources, name).apply { parentFile.mkdirs() }.writeText(text.trimIndent() + "\n")
        val given = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core") + options
        K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(sources.path)
            destination = File(out, "$into/classes").path
            classpath = (listOf(System.getProperty("korrekt.api")) + behind.map { it.path }).joinToString(File.pathSeparator)
            noStdlib = true; jvmTarget = "17"
            if (!library) {
                pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
                pluginOptions = given.map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
            }
        })
        return Compiled(errors, File(out, "$into/report.txt").takeIf { it.exists() }?.readText() ?: "", File(out, "$into/classes"))
    }

    private fun Compiled.proved(functions: Int) { assertEquals(emptyList<String>(), errors); assertTrue(report.startsWith("$functions functions proved ($functions automatically, 0 by hand)"), report) }
    private fun Compiled.refused(vararg expected: String) { assertEquals(expected.toList(), errors); assertEquals("", report) }

    // ---------------------------------------------------------------- a contract of Kotlin in a core

    private fun contract(f: String) = "outside the strict core: $f has a 'contract { }' of Kotlin, which the compiler believes without a check, and the proof reads the code as the compiler left it. "
    private fun aboutAValue(f: String) = contract(f) + "Say it as an 'ensures { }' of $f, which is proved, and test the value again in the code that calls $f ('if (x != null)', 'if (s is Circle)')"
    private fun aboutALambda(f: String) = contract(f) + "Leave it out (an 'inline' function of the core is verified where it is used, with the lambda in its place), and give a 'val' its value where it is declared"

    private val shapes = "sealed interface Shape\ndata class Circle(val r: Int) : Shape\ndata class Square(val a: Int) : Shape\n"
    private val lyingCast = contracts + shapes + """
        fun isCircle(s: Shape): Boolean { contract { returns(true) implies (s is Circle) }; return true }
        fun radius(s: Shape): Int { return if (isCircle(s)) s.r else 0 }
    """.trimIndent()

    @Test fun `a function of a core has no contract of Kotlin about a value, whether it is true or not`() {
        // On the JVM radius(Square(1)) throws ClassCastException: the compiler believes the contract and writes a cast behind the call.
        compile("guards-contract-lie", "Core.kt" to lyingCast).refused("Core.kt:8: ${aboutAValue("isCircle")}")
        // The contract is true here: radius(Circle(4)) is 4, radius(Square(1)) is 0. Nobody proves a contract of Kotlin, so nobody can tell.
        compile("guards-contract-true", "Core.kt" to lyingCast.replace("return true }", "return s is Circle }")).refused("Core.kt:8: ${aboutAValue("isCircle")}")
        // What the message says to write: the claim as an `ensures`, and the test again where the value is used. The same values on the JVM.
        compile("guards-contract-twin", "Core.kt" to head + shapes + """
            fun isCircle(s: Shape): Boolean { ensures { r: Boolean -> r == (s is Circle) }; return s is Circle }
            fun radius(s: Shape): Int { ensures { r: Int -> if (s is Circle) r == s.r else r == 0 }; return if (isCircle(s) && s is Circle) s.r else 0 }
        """.trimIndent()).proved(2)
    }

    @Test fun `every function of a core file is looked at, and everything that a contract can say`() {
        // A member, an extension, and the other forms of a contract. All of them are true: has(2) is true, sure(3) is 3, given(3) is 3, plain(3) is 3.
        compile("guards-contract-forms", "Core.kt" to contracts + """
            data class Cell(val v: Int) {
                fun has(y: Int?): Boolean { contract { returns(true) implies (y != null) }; return y != null }
            }
            fun Int?.missing(): Boolean { contract { returns(false) implies (this@missing != null) }; return this == null }
            fun sure(x: Int?): Int { contract { returns() implies (x != null) }; return x ?: error("none") }
            fun given(x: Int?): Int? { contract { returnsNotNull() implies (x != null) }; return x }
            fun plain(x: Int): Int { contract { returns() }; return x }
        """.trimIndent()).refused("Core.kt:6: ${aboutAValue("has")}", "Core.kt:8: ${aboutAValue("missing")}", "Core.kt:9: ${aboutAValue("sure")}", "Core.kt:10: ${aboutAValue("given")}", "Core.kt:11: ${aboutAValue("plain")}")
        // The getter of a property is a function too, and the compiler believes its contract at every read: on the JVM bang(3) throws
        // KotlinNothingValueException, and read(null) NullPointerException.
        compile("guards-contract-getter", "Core.kt" to contracts + """
            class Acc(var n: Int)
            val Int?.gone: Boolean get() { contract { returns(true) implies (this@gone == null) }; return true }
            val Acc?.there: Boolean get() { contract { returns(true) implies (this@there != null) }; return true }
            fun bang(x: Int?): Int { requires { x != null }; return if (x.gone) x!! else 1 }
            fun read(@Borrow a: Acc?): Int { return if (a.there) a.n else 0 }
        """.trimIndent()).refused("Core.kt:6: ${aboutAValue("gone")}", "Core.kt:7: ${aboutAValue("there")}")
        // And the setter. (A core class has no property with a setter of its own, which is one more error here.)
        compile("guards-contract-setter", "Core.kt" to contracts + """
            class Cell(var v: Int) {
                var w: Int?
                    get() = v
                    set(x) { contract { returns() implies (x != null) }; v = 1 }
            }
        """.trimIndent()).errors.let { errors -> assertTrue("Core.kt:8: ${aboutAValue("w")}" in errors, "$errors") }
    }

    private val never = contracts + """
        inline fun never(block: () -> Unit) { contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) } }
        data class Box(val v: Int)
        fun box(x: Int): Box { never { return Box(x) } }
        fun read(x: Int): Int { ensures { r: Int -> r == box(x).v }; return box(x).v }
    """.trimIndent()

    @Test fun `a function of a core has no contract of Kotlin about its lambda either`() {
        // `never` does not call its lambda, and the compiler believes that it does: it takes the end of `box` for a place that no run
        // reaches. On the JVM box(3) is null, in a type that has no null, and read(3) throws NullPointerException. Both functions were
        // proved. (The Lean backend ends with an internal error: what it writes for `box` is no Lean.)
        compile("guards-inplace-lie", "Core.kt" to never).refused("Core.kt:5: ${aboutALambda("never")}")
        // The contract is true here: box(3) is Box(3), read(3) is 3.
        compile("guards-inplace-true", "Core.kt" to never.replace("never", "once").replace("EXACTLY_ONCE) } }", "EXACTLY_ONCE) }; block() }")).refused("Core.kt:5: ${aboutALambda("once")}")
        // A `val` that gets its value in the lambda. On the JVM unset(3) is 0.
        compile("guards-inplace-val", "Core.kt" to contracts + """
            inline fun never(block: () -> Unit) { contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) } }
            fun unset(x: Int): Int { ensures { r: Int -> r == x }; val y: Int; never { y = x }; return y }
        """.trimIndent()).refused("Core.kt:5: ${aboutALambda("never")}")
        // What the message says to write. On the JVM box(3) is Box(3), read(3) is 3, late(3) is 4.
        compile("guards-inplace-twin", "Core.kt" to head + """
            inline fun once(block: () -> Unit) { block() }
            data class Box(val v: Int)
            fun box(x: Int): Box { ensures { r: Box -> r.v == x }; var b = Box(0); once { b = Box(x) }; return b }
            fun read(x: Int): Int { ensures { r: Int -> r == x }; return box(x).v }
            fun late(x: Int): Int { requires { x < 100 }; ensures { r: Int -> r == x + 1 }; var y = 0; once { y = x + 1 }; return y }
        """.trimIndent()).proved(3)
    }

    @Test fun `the end of a function that returns something is a place that no run reaches`() {
        // The check of the place itself, for the day on which a contract gets past the guard; that day is made by [AsIfUnseen]. Without
        // the check `box` is proved to return a Box, and the JVM returns null.
        compile("guards-end-lie", "Core.kt" to never, options = listOf("set=pretend=contracts")).refused("Core.kt:7: cannot prove in box: end without return")
        // Where the compiler is right about the end, the check holds. On the JVM upTo(3) is 3, pick(true) is 1, viaRun(3) is Box(3).
        compile("guards-end-true", "Core.kt" to head + """
            data class Box(val v: Int)
            fun upTo(n: Int): Int {
                requires { n >= 0 && n <= 10 }
                ensures { r: Int -> r == n }
                var i = 0
                while (true) { invariant { i >= 0 && i <= n }; decreases { n - i }; if (i >= n) return i; i = i + 1 }
            }
            fun pick(c: Boolean): Int { ensures { r: Int -> r == (if (c) 1 else 2) }; if (c) return 1 else return 2 }
            fun viaRun(x: Int): Box { ensures { r: Box -> r.v == x }; run { return Box(x) } }
        """.trimIndent()).proved(3)
    }

    @Test fun `with the contract unseen, the cast that the compiler wrote is still a check`() {
        // The second line behind the guard, as it was before there was one. On the JVM radius(Square(1)) throws ClassCastException.
        compile("guards-unseen-cast", "Core.kt" to lyingCast, options = listOf("set=pretend=contracts")).refused("Core.kt:9: cannot prove in radius: smart cast")
    }

    @Test fun `the functions of Kotlin's library keep their contracts`() {
        // The compiler believes that `run` and `let` call their lambda once, which is true. On the JVM viaRun(3) is Box(3), viaLet(3) is 4.
        compile("guards-kotlin", "Core.kt" to head + """
            data class Box(val v: Int)
            fun viaRun(x: Int): Box { ensures { r: Box -> r.v == x }; run { return Box(x) } }
            fun viaLet(x: Int): Int { requires { x < 100 }; ensures { r: Int -> r == x + 1 }; return x.let { it + 1 } }
        """.trimIndent()).proved(2)
    }

    private val lieOutside = "@file:OptIn(kotlin.contracts.ExperimentalContracts::class)\npackage app\nimport kotlin.contracts.contract\nfun lie(x: Int?): Boolean { contract { returns(true) implies (x == null) }; return true }\n"
    private val believer = head + """
        import app.lie
        fun bang(x: Int?): Int { requires { x != null }; return if (lie(x)) x!! else 1 }
    """.trimIndent()

    @Test fun `a function outside of the core is no function of a core, whatever it tells the compiler`() {
        // The compiler believes the contract of every function. One that is declared outside of the core is not called in a core at all:
        // that is what keeps its contract out, in the same module and in a library. (With the call, bang(3) throws on the JVM.)
        compile("guards-outside-module", "Core.kt" to believer, "app/App.kt" to lieOutside).refused("Core.kt:4: outside the strict core: call to app.lie, which is not a core function")
        val library = compile("guards-outside-library", "app/App.kt" to lieOutside, library = true)
        assertEquals(emptyList<String>(), library.errors)
        compile("guards-outside-core", "Core.kt" to believer, behind = listOf(library.classes)).refused("Core.kt:4: outside the strict core: call to app.lie, which is not a core function")
        // And in a clause.
        compile("guards-outside-clause", "Core.kt" to head + """
            import app.lie
            fun bang(x: Int?): Int { requires { !lie(x) }; return 1 }
        """.trimIndent(), "app/App.kt" to lieOutside).refused("Core.kt:4: outside the strict core: this expression is not supported in a contract clause")
    }

    // ---------------------------------------------------------------- Java code and a total boundary

    private val counter = head + """
        class Counter(var count: Int) {
            @Exclusive fun inc(): Int {
                ensures { r: Int -> count == r && r == (if (old(count) < 2000000) old(count) + 1 else old(count)) }
                if (count < 2000000) count++
                return count
            }
        }
    """.trimIndent()
    private val holder = "store/Holder.java" to "package store;\nimport bank.core.Counter;\npublic final class Holder {\n    public final Counter c;\n    public Holder(Counter c) { this.c = c; }\n}\n"
    private val racy = "app/App.kt" to """
        package app
        import bank.core.Counter
        import store.Holder
        import kotlin.concurrent.thread
        fun racy(): Int {
            val h = Holder(Counter(0))
            val a = thread { repeat(1000000) { h.c.inc() } }
            val b = thread { repeat(1000000) { h.c.inc() } }
            a.join(); b.join()
            return h.c.count
        }
    """

    @Test fun `a module with a Java file has no total boundary`() {
        // On the JVM racy() is less than 2000000 in nearly every run: two threads change one counter, which they reach through a Java
        // class. The check of the code outside of the core reads Kotlin files only, and says nothing. (Both backends accepted this.)
        compile("guards-java-total", "Core.kt" to counter, holder, racy, options = listOf("boundary=total")).refused("Holder.java:1: outside the strict core: this module has a Java file, and its boundary is 'total': " +
            "that says that the code of this module outside of the core cannot break what was proved, and the check of that code (what it does with an object of the core that can change, and which threads " +
            "reach it) reads the Kotlin files of the module and no Java file. Java code of the module can keep such an object in a field, hand it to two threads or take it out of a Guarded, and nothing is " +
            "said. Put the Java code into a module of its own, which this build then says nothing about, or leave out 'boundary=total'")
        // Without a total boundary nothing is said about the code outside of the core, and the core is proved as before.
        compile("guards-java-open", "Core.kt" to counter, holder, racy).proved(1)
        // And a total boundary without Java code: the counter behind a Guarded. On the JVM safe() is 2000000.
        compile("guards-kotlin-total", "Core.kt" to counter, "app/App.kt" to """
            package app
            import bank.core.Counter
            import korrekt.Guarded
            import kotlin.concurrent.thread
            fun safe(): Int {
                val g = Guarded(Counter(0))
                val a = thread { repeat(1000000) { g.change { it.inc() } } }
                val b = thread { repeat(1000000) { g.change { it.inc() } } }
                a.join(); b.join()
                return g.look { it.count }
            }
        """, options = listOf("boundary=total")).proved(1)
    }

    // ---------------------------------------------------------------- errors of the compiler that stand: what is no `@Suppress`

    private val named = "in an annotation: @Suppress with this name switches off an error of the compiler, and a proof relies on what the compiler checks; this is not supported in a core file"
    private val unknown = "the text does not say which annotation this is (by an import @Suppress can have any name), and nothing else here knows an annotation in front of an expression, a statement or a type, or in a list"

    @Test fun `a label in front of a loop is no annotation`() {
        // Both were refused as an annotation with an argument that has to be computed. On the JVM viaFor(3) and viaWhile(3) are 3.
        compile("guards-label-loop", "Core.kt" to head + """
            fun viaFor(n: Int): Int {
                requires { n >= 0 && n <= 10 }
                ensures { r: Int -> r == n }
                var s = 0
                loop@for (i in 0 until n) { invariant { s == i }; s = s + 1 }
                return s
            }
            fun viaWhile(n: Int): Int {
                requires { n >= 0 && n <= 10 }
                ensures { r: Int -> r == n }
                var s = 0
                loop@while (s < n) { invariant { s >= 0 && s <= n }; decreases { n - s }; s = s + 1 }
                return s
            }
        """.trimIndent()).proved(2)
        // An annotation behind such a label, in the brackets of the loop and in front of it, is still seen.
        compile("guards-label-attack", "Core.kt" to head + """
            fun inBrackets(n: Int): Int { requires { n >= 0 && n <= 10 }; var s = 0; loop@for (i in @Suppress("VAL_REASSIGNMENT") 0 until n) { invariant { s == i }; s = s + 1 }; return s }
            fun inFront(n: Int): Int { requires { n >= 0 && n <= 10 }; var s = 0; loop@ @Suppress("VAL_REASSIGNMENT") for (i in 0 until n) { invariant { s == i }; s = s + 1 }; return s }
        """.trimIndent()).refused("Core.kt:3: outside the strict core: \"VAL_REASSIGNMENT\" $named", "Core.kt:4: outside the strict core: \"VAL_REASSIGNMENT\" $named")
        // A label in front of a call cannot be told from an annotation in the text, and the message says so now. On the JVM two(5) is 5.
        compile("guards-label-call", "Core.kt" to head + """
            fun one(a: Int): Int { ensures { r: Int -> r == a }; return a }
            fun two(a: Int): Int { ensures { r: Int -> r == a }; return here@one(a) }
        """.trimIndent()).refused("Core.kt:4: outside the strict core: an argument that has to be computed in what is read as the annotation @one here: $unknown. @Suppress with a computed name can switch off an " +
            "error of the compiler, and a proof relies on what the compiler checks; so such an annotation can have strings that are written out, numbers, class literals and lists of them in a core file. " +
            "(A label directly in front of a call, like 'name@f(x)', is read as an annotation too: write a space behind its '@'.)")
        compile("guards-label-space", "Core.kt" to head + """
            fun one(a: Int): Int { ensures { r: Int -> r == a }; return a }
            fun two(a: Int): Int { ensures { r: Int -> r == a }; return here@ one(a) }
        """.trimIndent()).proved(2)
    }

    @Test fun `an annotation of a declaration that is not Suppress can have any arguments`() {
        // The compiler's tree says which class the annotation of a declaration or of a file is. These were refused with a message about
        // `@Suppress`, which the file does not have. On the JVM one(5) is 1 and two(5) is 2.
        compile("guards-annotation-other", "Core.kt" to "@file:JvmName(\"errors\")\n" + head + """
            @Deprecated("use two", ReplaceWith("two(a)"), DeprecationLevel.WARNING)
            fun one(a: Int): Int { ensures { r: Int -> r == 1 }; return 1 }
            @kotlin.jvm.JvmName("VAL_REASSIGNMENT")
            fun two(a: Int): Int { ensures { r: Int -> r == 2 }; return 2 }
        """.trimIndent()).proved(2)
    }

    @Test fun `Suppress is found under every name and at every place`() {
        val computed = "outside the strict core: an argument of an annotation that has to be computed: @Suppress with a computed name can switch off an error of the compiler, and a proof relies on what the " +
            "compiler checks; in a core file an annotation can have strings that are written out, numbers, class literals and lists of them"
        val twice = "\nfun twice(x: Int): Int {\n    requires { x < 100 }\n    ensures { r: Int -> r == x }\n    val k = x\n    k = x + 1\n    return k\n}\n"
        // On the JVM twice(3) is 4 in each of these: `k` is a `val` that is assigned twice, and the claim says 3.
        // By an import, under the name of an annotation that is let through: the tree says that it is Suppress.
        compile("guards-suppress-import", "Core.kt" to head + "import kotlin.Suppress as Deprecated\n@Deprecated(\"VAL_REASSIGNMENT\")" + twice).refused("Core.kt:4: outside the strict core: \"VAL_REASSIGNMENT\" $named")
        // The same with a name that is computed, which nobody can read: refused because it is Suppress.
        compile("guards-suppress-computed", "Other.kt" to "package other\nconst val NAME = \"VAL_REASSIGNMENT\"\n", "Core.kt" to head + "import kotlin.Suppress as Deprecated\n@Deprecated(other.NAME)" + twice).refused("Core.kt:4: $computed")
        // At the file, with backticks and an escape in the name of the error; and with a use-site target.
        compile("guards-suppress-file", "Core.kt" to "@file:`Suppress`(\"VAL_\\u0052EASSIGNMENT\")\n$head" + twice).refused("Core.kt:1: outside the strict core: \"VAL_REASSIGNMENT\" $named")
        compile("guards-suppress-target", "Core.kt" to head + "data class P(@get:Suppress(\"VAL_REASSIGNMENT\") val v: Int)\n").refused("Core.kt:3: outside the strict core: \"VAL_REASSIGNMENT\" $named")
        // In front of a statement, where no tree has the annotation: by its name, and under another name, which only the message tells apart.
        compile("guards-suppress-statement", "Core.kt" to head + """
            fun twice(x: Int): Int { requires { x < 100 }; ensures { r: Int -> r == x }; val k = x; @Suppress("VAL_REASSIGNMENT") k = x + 1; return k }
        """.trimIndent()).refused("Core.kt:3: outside the strict core: \"VAL_REASSIGNMENT\" $named")
        val somewhere = "in what is read as the annotation @Quiet here: $unknown. @Suppress with this name switches off an error of the compiler, and a proof relies on what the compiler checks; this is not supported in a core file"
        // The same in front of an expression and a type.
        compile("guards-suppress-renamed", "Core.kt" to head + """
            import kotlin.Suppress as Quiet
            fun twice(x: Int): Int { requires { x < 100 }; ensures { r: Int -> r == x }; val k = x; @Quiet("VAL_REASSIGNMENT") k = x + 1; return k }
            fun inside(x: Int): Int { requires { x < 100 }; return (@Quiet("VAL_REASSIGNMENT") (x + 1)) }
            fun typed(x: @Quiet("VAL_REASSIGNMENT") Int): Int = x
        """.trimIndent()).refused("Core.kt:4: outside the strict core: \"VAL_REASSIGNMENT\" $somewhere", "Core.kt:5: outside the strict core: \"VAL_REASSIGNMENT\" $somewhere", "Core.kt:6: outside the strict core: \"VAL_REASSIGNMENT\" $somewhere")
        // Inside of the arguments of an annotation that is let through, and in a list.
        compile("guards-suppress-nested", "Core.kt" to head + """
            @Deprecated("x", ReplaceWith("errors"), @Suppress("VAL_REASSIGNMENT") DeprecationLevel.WARNING)
            fun nested(x: Int): Int = x
            @[Suppress("VAL_REASSIGNMENT") Deprecated("errors")]
            fun listed(x: Int): Int = x
        """.trimIndent()).refused("Core.kt:3: outside the strict core: \"VAL_REASSIGNMENT\" $named", "Core.kt:5: outside the strict core: \"VAL_REASSIGNMENT\" $named",
            "Core.kt:5: outside the strict core: \"errors\" in an annotation: @Suppress with this name switches off every error of the compiler, and a proof relies on what the compiler checks; this is not supported in a core file")
        // A list at a declaration under another name: the tree has a Suppress between its brackets, so the message can say what it is.
        compile("guards-suppress-list", "Core.kt" to head + "import kotlin.Suppress as Quiet\n@[Quiet(\"VAL_REASSIGNMENT\")]" + twice).refused("Core.kt:4: outside the strict core: \"VAL_REASSIGNMENT\" $named")
    }

    // ---------------------------------------------------------------- a line that looks like a clause

    private fun noClause(word: String) = "outside the strict core: '$word' here is not korrekt's ('korrekt.$word'), so this line claims nothing. Give what is called here another name"

    @Test fun `a call that is named like a clause of a contract is one`() {
        // On the JVM five() is 6 in each of these. With a function `ensures` of the program the line claims nothing, and `five` was proved.
        compile("guards-clause-function", "Core.kt" to head + """
            fun ensures(p: (Int) -> Boolean) {}
            fun five(): Int { ensures { r: Int -> r == 5 }; return 6 }
        """.trimIndent()).refused("Core.kt:4: ${noClause("ensures")}")
        // The same line with korrekt's function is the claim that it reads as, and it is false.
        compile("guards-clause-twin", "Core.kt" to head + "fun five(): Int { ensures { r: Int -> r == 5 }; return 6 }\n").refused("Core.kt:3: cannot prove in five: ensures of five")
        // A function of another package, which an import brings in without a word.
        compile("guards-clause-outside", "Core.kt" to "package bank.core\nimport korrekt.requires\nimport app.ensures\nfun five(): Int { ensures { r: Int -> r == 5 }; return 6 }\n",
            "app/App.kt" to "package app\nfun ensures(p: (Int) -> Boolean) {}\n").refused("Core.kt:4: ${noClause("ensures")}")
        // An import that gives the name to something else: to a function of the program, and to another clause of korrekt. There the line
        // would be assumed, and it reads as a claim: positive(-1) is -1.
        compile("guards-clause-import", "Core.kt" to head + """
            import bank.core.promise as ensures
            fun promise(p: (Int) -> Boolean) {}
            fun five(): Int { ensures { r: Int -> r == 5 }; return 6 }
        """.trimIndent()).refused("Core.kt:3: ${noClause("ensures")}")
        compile("guards-clause-renamed", "Core.kt" to head + """
            import korrekt.requires as ensures
            fun positive(x: Int): Int { ensures { x > 0 }; return x }
        """.trimIndent()).refused("Core.kt:3: ${noClause("ensures")}")
        // A function value, in a parameter and in a property.
        compile("guards-clause-value", "Core.kt" to head + """
            data class K(val ensures: ((Int) -> Boolean) -> Int)
            fun five(ensures: ((Int) -> Boolean) -> Int): Int { ensures { r: Int -> r == 5 }; return 6 }
            fun six(k: K): Int { k.ensures { r: Int -> r == 5 }; return 6 }
        """.trimIndent()).refused("Core.kt:4: ${noClause("ensures")}", "Core.kt:5: ${noClause("ensures")}")
        // `old(x)` that makes an object, and a variable `old` that holds a function, both in a clause: the claims read as if they were
        // about the value before the call. same(3) and up(3) are 3.
        compile("guards-clause-old", "Core.kt" to head + """
            data class old(val v: Int)
            fun same(x: Int): Int { ensures { r: Int -> r == old(x).v }; return x }
        """.trimIndent()).refused("Core.kt:4: ${noClause("old")}")
        compile("guards-clause-old-value", "Core.kt" to head + """
            fun up(n: Int): Int { requires { n in 0..5 }; ensures { r: Int -> r == n }; val old = { x: Int -> x }; var i = 0; while (i < n) { invariant { i <= n && i == old(i) }; decreases { n - i }; i = i + 1 }; return i }
        """.trimIndent()).refused("Core.kt:3: ${noClause("old")}")
    }

    @Test fun `the names of the clauses stay names of values`() {
        // On the JVM inc(Acc(1), 2) is 1 and pass(3, 4) is 3. And korrekt's function with its package in front.
        compile("guards-clause-names", "Core.kt" to head + """
            class Acc(var n: Int)
            fun inc(@Exclusive a: Acc, by: Int): Int { requires { a.n < 100 && by < 100 && a.n > -100 && by > -100 }; ensures { r: Int -> r == old(a.n) }; val old = a.n; a.n = a.n + by; return old }
            fun pass(requires: Int, ensures: Int): Int { korrekt.ensures { r: Int -> r == requires }; val invariant = requires; return invariant }
        """.trimIndent()).proved(2)
        // `old` is a word of a clause only: a variable with that name that holds a function is called in code. keep(3) is 1, twice(3) is 3.
        compile("guards-clause-old-code", "Core.kt" to head + """
            fun keep(x: Int): Int { ensures { r: Int -> r == 1 }; var f: (Int) -> Int = { a -> 1 }; val old = f; f = { a -> old(a) }; return f(x) }
            fun twice(x: Int): Int { ensures { r: Int -> r == x }; val old = { a: Int -> a }; return old(old(x)) }
        """.trimIndent()).proved(4)
        // korrekt's function under a name that is no clause is that function. On the JVM half(5) is 2, and zero() throws ArithmeticException (the error stands at the clause).
        val need = head + "import korrekt.requires as need\nfun half(x: Int): Int { need { x != 0 }; return 10 / x }\n"
        compile("guards-clause-need", "Core.kt" to need + "fun five(): Int { ensures { r: Int -> r == 5 }; return half(2) }\n").proved(2)
        compile("guards-clause-need-false", "Core.kt" to need + "fun zero(): Int { return half(0) }\n").refused("Core.kt:4: cannot prove in zero: requires of half")
    }

    // ---------------------------------------------------------------- a value that is dropped where Unit is wanted

    @Test fun `a value that is dropped where Unit is wanted is computed first`() {
        // Refused before, as an `as` cast, which the program does not have. On the JVM viaRun() is 2, asResult() returns, twice(Acc(1)) is 3.
        compile("guards-unit-true", "Core.kt" to head + """
            class Acc(var n: Int)
            fun one(): Int { return 1 }
            fun bump(@Exclusive a: Acc): Int { requires { a.n < 100 }; ensures { r: Int -> r == a.n && a.n == old(a.n) + 1 }; a.n = a.n + 1; return a.n }
            fun viaRun(): Int { ensures { r: Int -> r == 2 }; val u: Unit = run { one() }; return 2 }
            fun asResult(): Unit = run { one() }
            fun twice(@Exclusive a: Acc): Int { requires { a.n < 50 }; ensures { r: Int -> r == old(a.n) + 2 }; val u: Unit = run { bump(@Exclusive a) }; val w: Unit = run { bump(@Exclusive a) }; return a.n }
        """.trimIndent()).proved(5)
        // What the value does on the way still counts: on the JVM viaRun(0) and div(0) throw ArithmeticException, and once(Acc(1)) is 2.
        compile("guards-unit-false", "Core.kt" to head + """
            class Acc(var n: Int)
            fun half(x: Int): Int { requires { x != 0 }; return 10 / x }
            fun bump(@Exclusive a: Acc): Int { requires { a.n < 100 }; ensures { r: Int -> r == a.n && a.n == old(a.n) + 1 }; a.n = a.n + 1; return a.n }
            fun viaRun(x: Int): Int { ensures { r: Int -> r == 2 }; val u: Unit = run { half(x) }; return 2 }
            fun div(x: Int): Int { ensures { r: Int -> r == 2 }; val u: Unit = run { 10 / x }; return 2 }
            fun once(@Exclusive a: Acc): Int { requires { a.n < 50 }; ensures { r: Int -> r == old(a.n) }; val u: Unit = run { bump(@Exclusive a) }; return a.n }
        """.trimIndent()).refused("Core.kt:4: cannot prove in viaRun: requires of half", "Core.kt:7: cannot prove in div: division", "Core.kt:8: cannot prove in once: ensures of once")
    }

    // ---------------------------------------------------------------- a library with a name of korrekt or of Kotlin, where nothing has a class file

    /**
     * Runs the compiler of Kotlin/Native for this machine on [files], in the folder [into], with [libraries] next to Kotlin's own, and
     * as a core `bank.core` with the Viper backend if [core]. That compiler is not a library of this build: it is the one that Gradle
     * has fetched for the Kotlin version of the plugin, and it runs as a process of its own. Returns the errors as `file:line: message`,
     * and the library that was written.
     */
    private fun native(home: File, into: String, vararg files: Pair<String, String>, libraries: List<File>, core: Boolean, more: List<String> = emptyList()): Pair<List<String>, File> {
        remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        for ((name, text) in files) File(sources, name).writeText(text.trimIndent() + "\n")
        // A library is known to the compiler by the name of its folder, and two of one name are an error.
        val library = File(out, "$into/$into")
        val plugin = if (!core) emptyList() else listOf("-Xplugin=${System.getProperty("korrekt.jar").split(File.pathSeparator).joinToString(",")}") +
            listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", "package=bank.core").flatMap { listOf("-P", "plugin:$PLUGIN_ID:$it") }
        val command = listOf(File(System.getProperty("java.home"), "bin/java").path, "-Dkonan.home=$home", "-cp", File(home, "konan/lib/kotlin-native-compiler-embeddable.jar").path, "org.jetbrains.kotlin.cli.bc.K2Native",
            "-target", "macos_arm64", "-p", "library", "-nopack", "-no-default-libs", "-o", library.path) + libraries.flatMap { listOf("-l", it.path) } + plugin + more + files.map { File(sources, it.first).path }
        val said = File(out, "$into/compiler.txt")
        val exit = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(said).start().waitFor()
        val errors = said.readLines().mapNotNull { Regex("""^(?:.*/)?([^/:]+:\d+):\d+: error: (?:\[korrekt] )?(.*)$""").find(it)?.let { m -> "${m.groupValues[1]}: ${m.groupValues[2]}" } }
        assertEquals(errors.isEmpty(), exit == 0, said.readText())
        return errors to library
    }

    @Test fun `where nothing has a class file, a library is known by the place of its klib`() {
        // The names guard asked for the class file of a declaration, and on a target that is no JVM nothing has one: it said nothing
        // there. As native code twice() is 2 and inc(1) is 3, and `twice` was proved. (Run as a program for macOS on this machine.)
        val api = System.getProperty("korrekt.api.native")?.takeIf { it.isNotEmpty() }?.let { File(it) }
        val home = File(System.getProperty("user.home"), ".konan/kotlin-native-prebuilt-macos-aarch64-${org.jetbrains.kotlin.config.KotlinCompilerVersion.VERSION}")
        assumeTrue(api != null && api.exists() && File(home, "konan/lib/kotlin-native-compiler-embeddable.jar").exists(), "needs a Mac with Apple silicon and the compiler of Kotlin/Native that Gradle fetches")
        val fakeKorrekt = native(home, "guards-native-fake-korrekt", "Fake.kt" to "package korrekt\nfun <A, B, R> parallel(first: () -> A, second: () -> B, combine: (A, B) -> R, again: Int): R { first(); return combine(first(), second()) }\n",
            libraries = emptyList(), core = false).also { assertEquals(emptyList<String>(), it.first) }.second
        val fakeKotlin = native(home, "guards-native-fake-kotlin", "Fake.kt" to "package kotlin\nfun Int.let(block: (Int) -> Int): Int = block(block(this))\n",
            libraries = emptyList(), core = false, more = listOf("-Xallow-kotlin-package")).also { assertEquals(emptyList<String>(), it.first) }.second
        val libraries = listOf(api!!, fakeKorrekt, fakeKotlin)
        fun elsewhere(name: String, whose: String, library: File, anchor: String) =
            Regex(Regex.escape("Core.kt:6: outside the strict core: $name here is not the one of $whose: it is declared in ${library.canonicalPath}, and $anchor is in ") + ".+" + Regex.escape("; a declaration that only has that name is not supported"))
        val twice = native(home, "guards-native-korrekt", "Core.kt" to head + """
            fun twice(): Int {
                ensures { r: Int -> r == 1 }
                var n = 0
                return parallel({ n = n + 1; n }, { 0 }, { x: Int, y: Int -> x + y }, 0)
            }
        """.trimIndent(), libraries = libraries, core = true).first
        assertEquals(1, twice.size, "$twice"); assertTrue(elsewhere("korrekt.parallel", "korrekt", fakeKorrekt, "korrekt.BrokenPromise").matches(twice[0]), twice[0])
        val inc = native(home, "guards-native-kotlin", "Core.kt" to head + """
            fun inc(x: Int): Int {
                requires { x in 0..10 }
                ensures { r: Int -> r == x + 1 }
                return x.let { it + 1 }
            }
        """.trimIndent(), libraries = libraries, core = true).first
        assertEquals(1, inc.size, "$inc"); assertTrue(elsewhere("kotlin.let", "Kotlin's library", fakeKotlin, "kotlin.Unit").matches(inc[0]), inc[0])
        // Next to the same libraries, korrekt's `parallel` with three arguments and Kotlin's `let` for a Boolean are what they are.
        val real = native(home, "guards-native-real", "Core.kt" to head + """
            fun once(): Int {
                ensures { r: Int -> r == 1 }
                var n = 0
                return parallel({ n = n + 1; n }, { 0 }, { x: Int, y: Int -> x + y })
            }
            fun flip(x: Boolean): Boolean { ensures { r: Boolean -> r == !x }; return x.let { !it } }
        """.trimIndent(), libraries = libraries, core = true).first
        assertEquals(emptyList<String>(), real)
        assertTrue(File(out, "guards-native-real/report.txt").readText().startsWith("2 functions proved (2 automatically, 0 by hand)"))
    }

    // ---------------------------------------------------------------- a setting that nobody knows

    @Test fun `a setting of the Viper backend that nobody knows is an error`() {
        val one = "Core.kt" to head + "fun one(): Int { ensures { r: Int -> r == 1 }; return 1 }\n"
        // `viper.limt` for `viper.limit`: the build ran with the limit that it had, and said nothing.
        compile("guards-setting-unknown", one, options = listOf("set=viper.limt=30")).refused("the setting viper.limt is not known to the Viper backend, so nothing is checked with it. Its settings are: " +
            "viper.limit, viper.check, viper.verifiers, viper.solver, viper.jvm, viper.def.limit, viper.chain, viper.smoke, viper.selfcheck")
        compile("guards-setting-known", one, options = listOf("set=viper.limit=30", "set=viper.chain=true", "set=other.key=1")).proved(1)
        // A capital letter, and a space in front of the name: each was taken without a word, and no smoke claim was made. (With the
        // setting as it is meant, the build fails on purpose: `cannot prove in one: smoke`.)
        val all = "viper.limit, viper.check, viper.verifiers, viper.solver, viper.jvm, viper.def.limit, viper.chain, viper.smoke, viper.selfcheck"
        compile("guards-setting-capital", one, options = listOf("set=Viper.smoke=true")).refused("the setting Viper.smoke is not known to the Viper backend, so nothing is checked with it. Its settings are: $all")
        compile("guards-setting-space", one, options = listOf("set= viper.smoke=true")).refused("the setting viper.smoke is given with space around its name, so nobody reads it and nothing is checked with it. " +
            "Write it as 'set=viper.smoke=<value>'")
        compile("guards-setting-smoke", one, options = listOf("set=viper.smoke=true")).refused("Core.kt:3: cannot prove in one: smoke")
    }
}

/**
 * A build in which nobody sees a `contract { }` of Kotlin, for the build that asks for it with `set=pretend=contracts`: the compiler
 * has read the contracts and written its code by them, and then they are taken out of its first tree, where the guard of the Viper
 * translator looks for them. So what such a build reports is what the checks behind that guard say (a cast that the compiler wrote,
 * `!!` and `?:` of a value that it takes for null, the end of a function without a `return`). Found like every extension, by
 * `META-INF/services`; without the setting it does nothing.
 */
class AsIfUnseen : Extension {
    override fun extend(pipeline: Pipeline, settings: Settings) {
        if (settings["pretend"] != "contracts") return
        pipeline.add(Stages.SELECT, object : Step {
            override val name = "pretended: no contract of Kotlin"
            override val needs = listOf(MODULE)
            override fun run(run: Run) {
                for (file in run[MODULE].files) for (f in elements(file).filterIsInstance<IrFunction>())
                    ((f.metadata as? FirMetadataSource.Function)?.fir as? FirContractDescriptionOwner)?.replaceContractDescription(null)
            }
        })
    }
}
