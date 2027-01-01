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
 * For the Viper backend, code that the JVM runs and that no call in the core names is refused, and a class that only has the name of
 * one of Kotlin's is not that class.
 *
 * The programs with a property that a case overrides, with the enum, and with the Java class `kotlin.Unit` were once proved by it,
 * although the JVM says otherwise: the getter of a case ran where the getter of the root was translated, the first use of an enum
 * ran the code of an interface from outside the core, and a class of the program stood where the tree seemed to name Kotlin's
 * `Unit`. The Lean backend still proves them. The tests about names are about names where nothing is called: the guard for the
 * names of the library walked over calls only.
 */
class ViperHiddenCodeTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val head = "package bank.core\nimport korrekt.*\n"

    private class Compiled(val errors: List<String>, val report: String)

    /**
     * Compiles [files] (path to text; Java files too) with the Viper backend. The errors as `file:line: first line of the message`.
     * With [keep], the files that are in the folder already are compiled too (for a file that is no text). Without [packages], the
     * whole module is the core. [more] sets other options of the compiler.
     */
    private fun compile(into: String, vararg files: Pair<String, String>, target: String = "17", keep: Boolean = false, packages: String? = "bank.core", more: K2JVMCompilerArguments.() -> Unit = {}): Compiled {
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() {}
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(severity: CompilerMessageSeverity, message: String, location: CompilerMessageSourceLocation?) {
                if (severity.isError) errors += (location?.let { "${it.path.substringAfterLast('/')}:${it.line}: " } ?: "") + message.lineSequence().first().removePrefix("[korrekt] ")
            }
        }
        if (!keep) remove(File(out, into)); val sources = File(out, "$into/src").apply { mkdirs() }
        // A Java class is found by the folders of its package.
        for ((name, text) in files) File(sources, name).apply { parentFile.mkdirs() }.writeText(text)
        // A function of a core with a `contract { }` of Kotlin is refused now, whatever it says (ViperGuardsTest). The programs here that have one
        // are for the checks behind that guard, so they are compiled as if nobody saw the contract ([AsIfUnseen]).
        val options = listOfNotNull("translator=viper", tools?.let { "viper=$it" }, "work=$out/$into/viper", "cache=$out/$into/cache", "report=$out/$into/report.txt", "reuse=false", packages?.let { "package=$it" },
            "set=pretend=contracts".takeIf { files.any { "contract {" in it.second } })
        K2JVMCompiler().exec(collector, Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(sources.path)
            destination = File(out, "$into/classes").path
            classpath = System.getProperty("korrekt.api")
            noStdlib = true; jvmTarget = target
            pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
            pluginOptions = options.map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
            more()
        })
        return Compiled(errors, File(out, "$into/report.txt").takeIf { it.exists() }?.readText() ?: "")
    }

    private val overridden = "can be overridden, or overrides a property; a computed property of a core class is not supported yet unless it is final, so use an extension property or a function with 'when'"

    @Test fun `what is final in a hierarchy and an enum is known`() {
        val c = compile("hidden-real", "Core.kt" to head + """
            sealed class Shape { val known: Int get() = 1 }
            data class Circle(val r: Int) : Shape()
            data class Square(val side: Int) : Shape()
            enum class Color { RED, GREEN; val warm: Boolean get() = this == RED }
            val Shape.sides: Int get() = when (this) { is Circle -> 0; is Square -> 4 }
            fun sidesOf(s: Shape): Int { ensures { r: Int -> r == 0 || r == 4 }; return s.sides }
            fun knownOf(s: Shape): Int { ensures { r: Int -> r == 1 }; return s.known }
            fun warm(): Boolean { ensures { r: Boolean -> r }; return Color.RED.warm }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("6 functions proved (6 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a computed property that a case overrides is not the one of the root`() {
        // On the JVM sidesOf(Square(1)) is 4: the getter of the case runs.
        val found = compile("hidden-open", "Core.kt" to head + """
            sealed class Shape { open val sides: Int get() = 0 }
            data class Circle(val r: Int) : Shape()
            data class Square(val side: Int) : Shape() { override val sides: Int get() = 4 }
            fun sidesOf(s: Shape): Int { ensures { r: Int -> r == 0 }; return s.sides }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:3: outside the strict core: Shape.sides $overridden", "Core.kt:5: outside the strict core: Square.sides $overridden"), found)
    }

    @Test fun `a computed property with a body in a sealed interface is not final`() {
        // On the JVM sidesOf(Square(1)) is 4.
        val found = compile("hidden-interface", "Core.kt" to head + """
            sealed interface Shape { val sides: Int get() = 0 }
            data class Circle(val r: Int) : Shape
            data class Square(val side: Int) : Shape { override val sides: Int get() = 4 }
            fun sidesOf(s: Shape): Int { ensures { r: Int -> r == 0 }; return s.sides }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:3: outside the strict core: Shape.sides $overridden", "Core.kt:5: outside the strict core: Square.sides $overridden"), found)
    }

    @Test fun `an enum that implements an interface from outside the core runs code that nobody checks`() {
        // On the JVM red() throws: the first use of Color runs the init block of the companion of Named.
        val found = compile("hidden-enum", "Core.kt" to head + """
            import other.Named
            enum class Color : Named { RED, GREEN }
            fun red(): Int { ensures { r: Int -> r == 1 }; val c = Color.RED; return if (c == Color.RED) 1 else 0 }
        """.trimIndent(), "Other.kt" to "package other\ninterface Named {\n    fun twice(): Int = 2\n    companion object { init { if (System.nanoTime() != 0L) throw IllegalStateException(\"boom\") } }\n}\n").errors
        assertEquals(listOf("Core.kt:4: outside the strict core: an enum class that implements Named is not supported yet: what the JVM runs for an interface from outside the core is not checked"), found)
    }

    @Test fun `a Java class that is named like a function type of Kotlin is no function type`() {
        // The compiler's test for a function type asks for a class of the package `kotlin` whose name begins with `Function`. Never
        // proved: without the guard the translation of function values gets a class that has no `invoke` of Kotlin.
        val found = compile("hidden-function", "Core.kt" to head + """
            fun call(g: kotlin.Functional<Int, Int>, x: Int): Int { ensures { r: Int -> r == 42 }; return 42 }
        """.trimIndent(), "kotlin/Functional.java" to "package kotlin;\npublic class Functional<A, R> { public int invoke(int x) { return 42; } }\n").errors
        assertEquals(listOf("Core.kt:3: outside the strict core: kotlin.Functional here is not the one of Kotlin's library: a declaration that only has that name is not supported"), found)
    }

    @Test fun `a Java class that is named kotlin Unit is not Kotlin's Unit`() {
        // On the JVM one(1) throws when the classes of the program stand in front of Kotlin's library: `Unit` is then this class.
        val found = compile("hidden-unit", "Core.kt" to head + """
            fun nothing(x: Int) { ensures { x == x } }
            fun one(x: Int): Int { ensures { r: Int -> r == 1 }; nothing(x); val u = Unit; return 1 }
        """.trimIndent(), "kotlin/Unit.java" to "package kotlin;\npublic class Unit {\n    public static final Unit INSTANCE = new Unit();\n    static { if (System.nanoTime() != 0L) throw new IllegalStateException(\"boom\"); }\n}\n").errors
        assertEquals(listOf("Core.kt:3: outside the strict core: kotlin.Unit here is not the one of Kotlin's library: a declaration that only has that name is not supported"), found)
    }

    @Test fun `a class that is named like a type of Kotlin is refused where it is named`() {
        // A class `Int` in an object `kotlin`: the model of the types refused it as a type that is not of the core. Now the guard says what it is.
        val found = compile("hidden-int", "Core.kt" to head + """
            import kotlin as K
            fun same(x: K.Int): Boolean { ensures { r: Boolean -> r }; return x == x }
        """.trimIndent(), "Other.kt" to "typealias I = Int\ntypealias B = Boolean\nobject kotlin { class Int(val x: I) { override fun equals(other: Any?): B = false; override fun hashCode(): I = 0 } }\n").errors
        assertEquals(listOf("Core.kt:4: outside the strict core: kotlin.Int here is not the one of Kotlin's library: a declaration that only has that name is not supported"), found)
    }

    // ---------------------------------------------------------------- what the compiler believes, and what it is told not to check

    private val shapes = "sealed class Shape\ndata class Circle(val r: Int) : Shape()\ndata class Square(val side: Int) : Shape()\ndata class Holder(val c: Circle)\ndata class Maybe(val c: Circle?)\n"
    private val contracts = "@file:OptIn(kotlin.contracts.ExperimentalContracts::class)\npackage bank.core\nimport korrekt.*\nimport kotlin.contracts.contract\n" + shapes
    private fun suppressed(name: String, all: Boolean = false) = "outside the strict core: \"$name\" in an annotation: @Suppress with this name switches off ${if (all) "every error" else "an error"} of the compiler, and a proof relies on what the compiler checks; this is not supported in a core file"

    @Test fun `a cast behind a test that is one needs nothing`() {
        val c = compile("believed-real", "Core.kt" to contracts + """
            fun isCircle(s: Shape): Boolean { contract { returns(true) implies (s is Circle) }; return s is Circle }
            fun hold(s: Shape): Int { ensures { r: Int -> r == 1 }; if (s is Circle && s.r > 0) { val h = Holder(s); return 1 }; return 1 }
            fun assign(s: Shape): Int { ensures { r: Int -> r == 1 }; var c = Circle(1); if (s is Circle) c = s; return 1 }
            fun maybe(s: Shape?): Int { ensures { r: Int -> r == 1 }; if (s == null || s is Circle) { val m = Maybe(s); return 1 }; return 1 }
            fun read(s: Shape): Int { ensures { r: Int -> r >= 0 || r < 0 }; if (s is Circle) return s.r; return 1 }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("5 functions proved (5 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a contract of Kotlin that says more than the function does is no reason for a cast`() {
        // The compiler believes `contract { }` without a check, and casts behind it. On the JVM hold(Square(1)), assign(Square(1)) and
        // maybe(Square(1)) throw a ClassCastException. Only `read` was rejected before: a property that is read had its check.
        val found = compile("believed-contract", "Core.kt" to contracts + """
            fun isCircle(s: Shape): Boolean { contract { returns(true) implies (s is Circle) }; return true }
            fun isCircleOrNull(s: Shape?): Boolean { contract { returns(true) implies (s is Circle?) }; return true }
            fun hold(s: Shape): Int { ensures { r: Int -> r == 1 }; if (isCircle(s)) { val h = Holder(s); return 1 }; return 1 }
            fun assign(s: Shape): Int { ensures { r: Int -> r == 1 }; var c = Circle(1); if (isCircle(s)) c = s; return 1 }
            fun maybe(s: Shape?): Int { ensures { r: Int -> r == 1 }; if (isCircleOrNull(s)) { val m = Maybe(s); return 1 }; return 1 }
            fun read(s: Shape): Int { ensures { r: Int -> r >= 0 || r < 0 }; if (isCircle(s)) return s.r; return 1 }
        """.trimIndent()).errors
        assertEquals(listOf("hold", "assign", "maybe", "read").mapIndexed { i, f -> "Core.kt:${i + 12}: cannot prove in $f: smart cast" }, found)
    }

    @Test fun `warnings can be switched off, and the errors that the compiler lets a program switch off`() {
        val c = compile("suppress-real", "Core.kt" to "@file:Suppress(\"unused\")\n" + head + """
            @Suppress("UNUSED_VARIABLE", "warnings", "MemberVisibilityCanBePrivate", "OPT_IN_USAGE_ERROR")
            fun f(a: Int): Int { ensures { r: Int -> r == 1 }; @Suppress("NAME_SHADOWING") val a = 1; return a }
            // Outside of an annotation the name of an error is a string like any other.
            fun g(a: Int): Boolean { ensures { r: Boolean -> r }; return "VAL_REASSIGNMENT" == "VAL_REASSIGNMENT" && "errors" == "errors" }
            // A label is no annotation, and what stands behind it are no arguments.
            @Suppress(names = ["unused"])
            fun l(n: Int): Int { ensures { r: Int -> r >= 0 }; return n.let { if (it < 0) return@let (0); it } }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("3 functions proved (3 automatically, 0 by hand)"), c.report)
    }

    @Test fun `an error of the compiler that a statement switches off is refused`() {
        // On the JVM g(3) throws a NullPointerException: the `val` got a second value, and what was known about the first was kept.
        val found = compile("suppress-statement", "Core.kt" to head + """
            data class Box(val v: Int?)
            fun g(a: Int): Int {
                ensures { r: Int -> r == r }
                val b = Box(a)
                val first = b.v!!
                @Suppress("VAL_REASSIGNMENT")
                b = Box(null)
                return b.v!!
            }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:8: " + suppressed("VAL_REASSIGNMENT")), found)
    }

    @Test fun `an error of the compiler that a declaration switches off is refused in any case of the letters`() {
        // On the JVM hold(Square(1)) throws a ClassCastException.
        val found = compile("suppress-declaration", "Core.kt" to head + shapes + """
            @Suppress("argument_type_mismatch")
            fun hold(s: Shape): Int { ensures { r: Int -> r == 1 }; val h = Holder(s); return 1 }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:8: " + suppressed("ARGUMENT_TYPE_MISMATCH")), found)
    }

    @Test fun `an error of the compiler that a file switches off is refused`() {
        // On the JVM f(Sq(1)) throws an IncompatibleClassChangeError when Sq is loaded: it overrides a final function.
        val found = compile("suppress-file", "Core.kt" to "@file:Suppress(\"OVERRIDING_FINAL_MEMBER\", \"NOTHING_TO_OVERRIDE\", \"VIRTUAL_MEMBER_HIDDEN\")\n" + head + """
            sealed class Shape { fun sides(): Int = 0 }
            data class Sq(val s: Int) : Shape() { fun sides(): Int = 4 }
            fun f(s: Shape): Int { ensures { r: Int -> r == 0 }; return s.sides() }
        """.trimIndent()).errors
        assertEquals(listOf("OVERRIDING_FINAL_MEMBER", "NOTHING_TO_OVERRIDE", "VIRTUAL_MEMBER_HIDDEN").map { "Core.kt:1: " + suppressed(it) }, found)
    }

    @Test fun `an error of a later phase of the compiler that is switched off is refused`() {
        // The compiler has no list of these. On the JVM f(0) throws a ClassFormatError: the class of the file has two methods f(I)I.
        val found = compile("suppress-backend", "Core.kt" to "@file:Suppress(\"CONFLICTING_JVM_DECLARATIONS\")\n" + head + """
            fun f(x: Int): Int { ensures { r: Int -> r == 1 }; return 1 }
            @JvmName("f")
            fun g(x: Int): Int { ensures { r: Int -> r == 2 }; return 2 }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:1: " + suppressed("CONFLICTING_JVM_DECLARATIONS")), found)
    }

    @Test fun `all errors of the compiler switched off at once is refused`() {
        val found = compile("suppress-all", "Core.kt" to head + """
            data class Box(val v: Int?)
            @Suppress("errors")
            fun g(a: Int): Int { ensures { r: Int -> r == r }; val b = Box(a); val first = b.v!!; b = Box(null); return b.v!! }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:4: " + suppressed("errors", all = true)), found)
    }

    @Test fun `the parameters of a function type with an annotation are no arguments of the annotation`() {
        // No error: the parameters of the function type are not read as arguments of `@Portable`.
        val found = compile("suppress-type", "Core.kt" to head + """
            fun twice(x: Int, f: @Portable (Int) -> Int): Int { ensures { r: Int -> r == r }; return x }
        """.trimIndent()).errors
        assertEquals(emptyList<String>(), found)
    }

    @Test fun `a name of an error that is computed is refused`() {
        // The compiler computes the constants in the arguments of an annotation before it asks what is suppressed: each of the
        // three switches VAL_REASSIGNMENT off, and on the JVM g(3) throws a NullPointerException.
        val computed = "outside the strict core: an argument of an annotation that has to be computed: @Suppress with a computed name can switch off an error of the compiler, and a proof relies on what the compiler checks; in a core file an annotation can have strings that are written out, numbers, class literals and lists of them"
        val found = compile("suppress-computed", "Core.kt" to head + """
            const val NAME = "VAL_REASSIGNMENT"
            data class Box(val v: Int?)
            @Suppress(NAME)
            fun g(a: Int): Int { ensures { r: Int -> r == r }; val b = Box(a); val first = b.v!!; b = Box(null); return b.v!! }
            fun h(a: Int): Int { ensures { r: Int -> r == r }; val b = Box(a); val first = b.v!!; @Suppress("VAL_" + "REASSIGNMENT") b = Box(null); return b.v!! }
            @Suppress("${"$"}{NAME}")
            fun k(a: Int): Int { ensures { r: Int -> r == r }; val b = Box(a); val first = b.v!!; b = Box(null); return b.v!! }
        """.trimIndent()).errors
        assertEquals(listOf(5, 7, 8).map { "Core.kt:$it: $computed" }, found)
    }

    @Test fun `Suppress under another name and an error that is written with an escape are refused`() {
        // The compiler follows an alias of an import and a typealias to `Suppress`, and reads the string as Kotlin does.
        val found = compile("suppress-alias", "Core.kt" to "@file:[JvmName(\"Core\") S(\"\\u0056AL_REASSIGNMENT\")]\npackage bank.core\nimport korrekt.*\nimport kotlin.Suppress as S\n" + """
            data class Box(val v: Int?)
            fun g(a: Int): Int { ensures { r: Int -> r == r }; val b = Box(a); val first = b.v!!; b = Box(null); return b.v!! }
            fun h(a: Int): Int { ensures { r: Int -> r == r }; val b = Box(a); val first = b.v!!; @other.Quiet(names = [${"\"\"\""}VAL_REASSIGNMENT${"\"\"\""}]) b = Box(null); return b.v!! }
        """.trimIndent(), "Other.kt" to "package other\ntypealias Quiet = Suppress\n").errors
        // At the file the compiler's tree says that `S` is Suppress. In front of a statement no tree has the annotation, and
        // the text does not say what `other.Quiet` is: the message says that now, where it said "in an annotation" before.
        assertEquals(listOf("Core.kt:1: " + suppressed("VAL_REASSIGNMENT"), "Core.kt:7: outside the strict core: \"VAL_REASSIGNMENT\" in what is read as the annotation @other.Quiet here: the text does not say which " +
            "annotation this is (by an import @Suppress can have any name), and nothing else here knows an annotation in front of an expression, a statement or a type, or in a list. @Suppress with this name switches off " +
            "an error of the compiler, and a proof relies on what the compiler checks; this is not supported in a core file"), found)
    }

    // ---------------------------------------------------------------- who keeps a sealed hierarchy closed

    private val sides = """
        sealed interface Shape
        data class Circle(val r: Int) : Shape
        data class Square(val side: Int) : Shape
        fun sides(s: Shape): Int { ensures { r: Int -> r == 0 || r == 4 }; return when (s) { is Circle -> 0; is Square -> 4 } }
    """.trimIndent()

    @Test fun `a sealed hierarchy is closed from target 17 on, and a core without one needs no target`() {
        val c = compile("closed-real", "Core.kt" to head + sides)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("1 functions proved (1 automatically, 0 by hand)"), c.report)
        val old = compile("closed-none", "Core.kt" to head + "fun one(x: Int): Int { ensures { r: Int -> r == 1 }; return 1 }\n", target = "11")
        assertEquals(emptyList<String>(), old.errors)
        assertTrue(old.report.startsWith("1 functions proved (1 automatically, 0 by hand)"), old.report)
    }

    @Test fun `a sealed hierarchy for a JVM before 17 is refused`() {
        // With target 11 the JVM loads this Java class, and sides(new Evil()) throws NoWhenBranchMatchedException. From 17 on the
        // Java compiler and the JVM refuse the class.
        val evil = "other/Evil.java" to "package other;\npublic class Evil implements bank.core.Shape {\n    public static int run() { return bank.core.CoreKt.sides(new Evil()); }\n}\n"
        val found = compile("closed-eleven", "Core.kt" to head + sides, evil, target = "11").errors
        assertEquals(listOf("Core.kt:3: outside the strict core: the sealed interface Shape in a core needs the JVM target 17 or higher (this one is 11): before 17 the JVM lets any class be one more case of it, and a proof takes the cases for all there are"), found)
        val nested = compile("closed-class", "Core.kt" to head + "class Outer(val x: Int) { sealed class Inner; data class A(val a: Int) : Inner() }\n", target = "1.8").errors
        assertEquals("Core.kt:3: outside the strict core: the sealed class Inner in a core needs the JVM target 17 or higher (this one is 1.8): before 17 the JVM lets any class be one more case of it, and a proof takes the cases for all there are", nested.firstOrNull { "JVM target" in it })
    }

    // ---------------------------------------------------------------- a statement that only names an object

    private val side = "Other.kt" to "package other\nobject Side { val start: Long = System.nanoTime(); init { if (start != 0L) throw IllegalStateException(\"boom\") } }\ninterface Named { companion object { val start: Long = System.nanoTime(); init { if (start != 0L) throw IllegalStateException(\"boom\") } } }\n"

    @Test fun `an object of the core and Unit can stand as a statement`() {
        val c = compile("named-real", "Core.kt" to head + """
            sealed interface L
            data object Nil : L
            data class Cons(val head: Int, val tail: L) : L
            fun own(x: Int): Int { ensures { r: Int -> r == 1 }; Nil; Unit; if (x > 0) Nil else Unit; return 1 }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("1 functions proved (1 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a statement that only names an object from outside of the core runs code that nobody checks`() {
        // On the JVM each of them throws an ExceptionInInitializerError: the statement runs the `init` of the object. All four
        // were proved: a statement that is only a name was left out.
        val found = compile("named-object", "Core.kt" to head + """
            import other.Side
            import other.Named
            fun one(): Int { ensures { r: Int -> r == 1 }; Side; return 1 }
            fun two(x: Int): Int { ensures { r: Int -> r == 2 }; if (x > 0) Side else Side; return 2 }
            fun inRun(): Int { ensures { r: Int -> r == 1 }; return run { Side; 1 } }
            fun companion(): Int { ensures { r: Int -> r == 1 }; Named; return 1 }
        """.trimIndent(), side).errors
        assertEquals(listOf("Core.kt:5: outside the strict core: object Side is not a core value", "Core.kt:6: outside the strict core: object Side is not a core value",
            "Core.kt:7: outside the strict core: object Side is not a core value", "Core.kt:8: outside the strict core: object Companion is not a core value"), found)
    }

    // ---------------------------------------------------------------- classes in the place of other classes

    private val one = "Core.kt" to head + "fun one(x: Int): Int { ensures { r: Int -> r == 1 }; return 1 }\n"
    private val taken = "a class of the program that the JVM loads in the place of one of them is checked by nobody"
    private fun inCore(what: String = "the package bank.core of the core") = "outside the strict core: this Java file is in $what: the JVM can load a class of a Java file in the place of a class that the compiler makes for the core, so put it into a package of its own"

    @Test fun `Java and Kotlin files in packages of their own take no place`() {
        val c = compile("alone-real", one, "other/Limits.java" to "package other;\n// package kotlin;\npublic class Limits { public static final String WORD = \"package bank.core;\"; }\n",
            "bank/core/more/Deep.java" to "package bank.core.more;\npublic class Deep {}\n", "Rootless.java" to "public class Rootless {}\n",
            "App.kt" to "package app\nimport bank.core.one\nfun main() { println(one(0)) }\n", "Kotlinx.kt" to "package kotlinx.more\nclass Extra\n")
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("1 functions proved (1 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a Java class of the program in a package of Kotlin's library is refused`() {
        // No tree names this class: the compiled code of `a == b` calls it. With the program's classes in front of Kotlin's library,
        // as a build has them, eq(Box(1), Box(1)) is false on the JVM, and `r == (a.v == b.v)` was proved.
        val found = compile("alone-intrinsics", "Core.kt" to head + """
            data class Box(val v: Int)
            fun eq(a: Box, b: Box): Boolean { ensures { r: Boolean -> r == (a.v == b.v) }; return a == b }
        """.trimIndent(), "kotlin/jvm/internal/Intrinsics.java" to "package kotlin.jvm.internal;\npublic class Intrinsics {\n    public static boolean areEqual(Object a, Object b) { return false; }\n    public static void checkNotNullParameter(Object value, String name) {}\n}\n").errors
        assertEquals(listOf("Intrinsics.java:1: outside the strict core: this Java file is in the package kotlin.jvm.internal, where the classes of Kotlin's library are: $taken"), found)
    }

    @Test fun `a Java class of the program in the package of the core is refused`() {
        // The Java class has the name of the class that the compiler makes for Core.kt. With it behind the Kotlin one in the same
        // folder of classes, a caller of one(0) gets 2 on the JVM, and `r == 1` was proved.
        val found = compile("alone-facade", one, "bank/core/CoreKt.java" to "package bank.core;\npublic class CoreKt {\n    public static int one(int x) { return 2; }\n}\n").errors
        assertEquals(listOf("CoreKt.java:1: " + inCore()), found)
    }

    @Test fun `the package of a Java file is the one that it declares, wherever the file is and whatever it is called`() {
        // The Java compiler writes bank/core/CoreKt.class for both; the Kotlin compiler does not even find the classes.
        val found = compile("alone-declared", one, "other/Any.java" to "\\u0070ackage bank . /* here */ core;\nclass CoreKt {\n    public static int one(int x) { return 2; }\n}\n",
            "Loose.java" to "// package other;\npackage korrekt;\nclass Guarded {}\n").errors
        assertEquals(listOf("Loose.java:1: outside the strict core: this Java file is in the package korrekt, where the classes of korrekt are: $taken", "Any.java:1: " + inCore()), found)
    }

    @Test fun `a Java file whose package cannot be read is refused`() {
        // For the Java compiler the first is the package `kotlin`: it passes over the character U+200B inside of a word.
        val found = compile("alone-unread", one, "a/Hidden.java" to "pack\u200Bage kotlin;\npublic class Hidden {}\n").errors
        assertEquals(listOf("Hidden.java:1: outside the strict core: the package of this Java file cannot be read here (a declaration that is not written out in plain letters), so its classes could take the place of classes of the core or of Kotlin's library"), found)
        remove(File(out, "alone-latin")); File(out, "alone-latin/src/a").mkdirs()
        File(out, "alone-latin/src/Core.kt").writeText(one.second); File(out, "alone-latin/src/a/Latin.java").writeBytes("package a;\n// gr\u00F6\u00DFe\npublic class Latin {}\n".toByteArray(Charsets.ISO_8859_1))
        val latin = compile("alone-latin", keep = true).errors
        assertEquals(listOf("Latin.java:1: outside the strict core: this Java file cannot be read as text in UTF-8: its package is not known here, so its classes could take the place of classes of the core or of Kotlin's library"), latin)
    }

    @Test fun `a Kotlin file of the program in a package of korrekt is refused`() {
        val found = compile("alone-korrekt", one, "Other.kt" to "package korrekt.more\nclass Extra\n").errors
        assertEquals(listOf("Other.kt:1: outside the strict core: this file is in the package korrekt.more, where the classes of korrekt are: $taken"), found)
    }

    @Test fun `a Java class of the program in a package that the thread check trusts by its name is refused`() {
        // With a class of the core that changes (which this backend does not translate yet), two threads changed one counter through
        // such a class, and the check of what threads share said nothing: on the JVM 1067535 of 2000000 steps were left.
        val found = compile("alone-threads", one, "org/slf4j/Holder.java" to "package org.slf4j;\npublic final class Holder {\n    public final Object c;\n    public Holder(Object c) { this.c = c; }\n}\n",
            "x/Flow.java" to "package kotlinx.coroutines.flow;\npublic final class Flow {}\n", "x/Org.java" to "package org.slf4jx;\npublic final class Org {}\n").errors
        fun trusted(pack: String) = "outside the strict core: this Java file is in the package $pack: the check of what threads share takes every class of this package for safe by its name, and it reads no Java file, so put it into a package of its own"
        assertEquals(listOf("Holder.java:1: " + trusted("org.slf4j"), "Flow.java:1: " + trusted("kotlinx.coroutines.flow")), found)
    }

    @Test fun `every package that the thread check trusts by its name is closed for the Java files of a program`() {
        // The list of the frontend is private, and a copy that nobody compares goes stale without a word. A program has no classes
        // in `java...` (the JVM loads none), and a source in `kotlin...` is refused whatever it is.
        val trusted = Class.forName("korrekt.frontend.FactsKt").getDeclaredField("threadSafe").apply { isAccessible = true }.get(null) as List<*>
        val closed = Class.forName("korrekt.viper.translator.LibraryKt").getDeclaredMethod("getSafeByPackage").invoke(null) as List<*>
        assertEquals(listOf("java.util.concurrent", "kotlin.concurrent.atomics", "kotlinx.coroutines", "kotlinx.atomicfu", "org.slf4j"), trusted)
        for (pack in trusted.map { it as String }) assertTrue(pack.startsWith("java.") || pack.startsWith("kotlin.") || pack in closed, pack)
    }

    @Test fun `a core in no package has no Java file in no package next to it`() {
        val found = compile("alone-rootless", "Core.kt" to "import korrekt.*\nfun one(x: Int): Int { ensures { r: Int -> r == 1 }; return 1 }\n", "CoreKt.java" to "public class CoreKt {\n    public static int one(int x) { return 2; }\n}\n", packages = null).errors
        assertEquals(listOf("CoreKt.java:1: " + inCore("no package, like a file of the core")), found)
    }

    // ---------------------------------------------------------------- declarations inside of a function

    @Test fun `a class, an object and a delegate inside of a function are refused with a message`() {
        // Never proved: a later stage ended with an exception of the compiler for each of them.
        val found = compile("inside-declared", "Core.kt" to head + """
            fun localClass(x: Int): Int { ensures { r: Int -> r == x }; class P(val a: Int) { inner class Q }; return P(x).a }
            fun made(x: Int): Int { ensures { r: Int -> r == x }; val o = object { val a = x }; return o.a }
            fun lazily(x: Int): Int { ensures { r: Int -> r == x }; val a by lazy { x }; return a }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:3: outside the strict core: a class that is declared inside of a function is outside the core subset",
            "Core.kt:4: outside the strict core: an object that is made in place ('object { }') is outside the core subset",
            "Core.kt:5: outside the strict core: a property with 'by' inside of a function is outside the core subset"), found)
    }

    // ---------------------------------------------------------------- who makes the values of a value class

    private val meters = "@JvmInline value class Meters(val m: Int) { init { require(m >= 0) } }\n@JvmInline value class Wrapped(val inner: Meters)\ndata class Dive(val depth: Meters)\n"

    @Test fun `a function that takes a value class is called by Kotlin only, and a name for Java needs no value class`() {
        val c = compile("boxed-real", "Core.kt" to "@file:JvmName(\"Core\")\n" + head + meters + """
            fun depth(m: Meters): Int { ensures { r: Int -> r >= 0 }; return m.m }
            @JvmName("ofDive") fun deep(d: Dive): Int { ensures { r: Int -> r >= 0 }; return d.depth.m }
            @JvmName("make") fun meters(x: Int): Meters { requires { x >= 0 }; ensures { r: Meters -> r.m == x }; return Meters(x) }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("4 functions proved (4 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a function with a name for Java that takes a value class gets values that no constructor has seen`() {
        // On the JVM, Java calls CoreKt.depth(-5) and gets -5, and CoreKt.ofMeters(-5) is true: the number is the value class.
        // Without '@JvmName' the functions have names that Java cannot write. All were proved.
        val found = compile("boxed-name", "Core.kt" to head + meters + """
            @JvmName("depth") fun depth(m: Meters): Int { ensures { r: Int -> r >= 0 }; return m.m }
            @get:JvmName("deep") val Meters.deep: Boolean get() { ensures { r: Boolean -> !r || m >= 10 }; return m >= 10 }
            @JvmName("ofMeters") fun Meters.below(): Boolean { ensures { r: Boolean -> !r }; return m < 0 }
            @JvmName("maybe") fun maybe(m: Meters?): Boolean { ensures { r: Boolean -> r }; return m == null || m.m >= 0 }
            @JvmName("inner") fun inner(w: Wrapped): Int { ensures { r: Int -> r >= 0 }; return w.inner.m }
        """.trimIndent()).errors
        fun named(f: String, k: String = "Meters") = "outside the strict core: $f has '@JvmName' and takes a value of the value class $k: Java can then call it by that name with a value that the constructor of $k never saw, and a proof takes every value for one that the 'init' conditions hold for. This is not supported in a core; without '@JvmName' only Kotlin code can call the function"
        assertEquals(listOf("Core.kt:6: " + named("depth"), "Core.kt:7: " + named("deep"), "Core.kt:8: " + named("below"), "Core.kt:9: " + named("maybe"), "Core.kt:10: " + named("inner", "Wrapped")), found)
    }

    // ---------------------------------------------------------------- who keeps null out

    @Test fun `a core that is compiled without the checks of its parameters is refused`() {
        // With -Xno-param-assertions, Java calls CoreKt.isNull(null) and gets true; without it the function throws at once. Proved
        // in both cases: `b` has a type without null.
        val isNull = "Core.kt" to head + "data class Box(val v: Int)\nfun isNull(b: Box): Boolean { ensures { r: Boolean -> !r }; val x: Box? = b; return x == null }\n"
        val c = compile("null-real", isNull)
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("1 functions proved (1 automatically, 0 by hand)"), c.report)
        val found = compile("null-unchecked", isNull) { noParamAssertions = true }.errors
        assertEquals(listOf("Core.kt:1: outside the strict core: this core is compiled with -Xno-param-assertions: its functions then do not check that Java hands over no null where the type has none, and a proof takes every parameter for what its type says. This is not supported for a core"), found)
    }

    // ---------------------------------------------------------------- objects that are no values

    @Test fun `a hierarchy of data classes, a value class and objects is compared by what is in its values`() {
        // As on the JVM: a data class and a value class have an `equals` that compares the properties, and an object is alone.
        val c = compile("cases-real", "Core.kt" to head + """
            sealed interface S
            data class Cell(val v: Int) : S
            @JvmInline value class Mark(val v: Int) : S
            data object Nil : S
            object Dot : S
            data class W(val s: S)
            fun same(): Boolean { ensures { r: Boolean -> r }; val a: S = Cell(1); val b: S = Cell(1); return a == b }
            fun marks(): Boolean { ensures { r: Boolean -> r }; val a: S = Mark(1); val b: S = Mark(1); return a == b }
            fun wrapped(): Boolean { ensures { r: Boolean -> r }; return W(Cell(1)) == W(Cell(1)) && W(Dot) == W(Dot) }
            fun other(): Boolean { ensures { r: Boolean -> !r }; val a: S = Cell(1); val b: S = Mark(1); return a == b || a == Nil }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("4 functions proved (4 automatically, 0 by hand)"), c.report)
    }

    @Test fun `a class with a var as a case of a sealed hierarchy is an object and no value`() {
        // On the JVM every one of these functions is false: a class without `data` has no `equals`, so two cells are two objects.
        // All nine were proved. The frontend lets such a class be a case, and the type of the hierarchy does not say that a value
        // of it can change, so nothing asked whether `==` compares objects here.
        val found = compile("cases-var", "Core.kt" to head + """
            sealed interface S
            class Cell(var v: Int) : S
            class Dflt(var v: Int = 7) : S
            class Body(val k: Int) : S { var w: Int = k }
            data object Nil : S
            data class W(val s: S)
            sealed class T
            class Tick(var n: Int) : T()
            data class Tock(val n: Int) : T()
            enum class One { A }
            sealed interface U
            class Solo(var o: One) : U
            fun same(): Boolean { ensures { r: Boolean -> r }; val a: S = Cell(1); val b: S = Cell(1); return a == b }
            fun wrapped(): Boolean { ensures { r: Boolean -> r }; return W(Cell(1)) == W(Cell(1)) }
            fun nullable(): Boolean { ensures { r: Boolean -> r }; val a: S? = Cell(1); val b: S? = Cell(1); return a == b }
            fun ticks(): Boolean { ensures { r: Boolean -> r }; val a: T = Tick(1); val b: T = Tick(1); return a == b }
            fun args(a: S, b: S): Boolean = a == b
            fun viaCall(): Boolean { ensures { r: Boolean -> r }; return args(Cell(1), Cell(1)) }
            fun single(): Boolean { ensures { r: Boolean -> r }; val a: U = Solo(One.A); val b: U = Solo(One.A); return a == b }
            fun defaults(): Boolean { ensures { r: Boolean -> r }; val a: S = Dflt(); val b: S = Dflt(7); return a == b }
            fun mk(): S = Dflt(1)
            fun made(): Boolean { ensures { r: Boolean -> r }; return mk() == mk() }
            fun bodies(): Boolean { ensures { r: Boolean -> r }; val a: S = Body(1); val b: S = Body(1); return a == b }
        """.trimIndent()).errors
        fun refused(line: Int, name: String) = "Core.kt:$line: outside the strict core: 'var $name' is only possible in final classes that are not part of a sealed hierarchy"
        assertEquals(listOf(refused(4, "v"), refused(5, "v"), refused(6, "w"), refused(10, "n"), refused(14, "o")), found)
    }

    // ---------------------------------------------------------------- a var of a block that has ended

    private val lim = "data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }\n"

    @Test fun `a loop keeps nothing for a var of a block that has ended`() {
        // All true on the JVM. The first four were rejected with `init check of m`: the loop behind the block claimed the invariant
        // of `m`, which had no value on the way that did not go through the block. The last needs the claim: `m` is in scope.
        val c = compile("ended-real", "Core.kt" to head + lim + """
            fun asValue(c: Boolean, n: Int): Int {
                requires { n >= 0 && n <= 3 }
                ensures { r: Int -> r == 0 }
                val a = if (c) { var m = Lim(1); m = Lim(2); m.v } else 0
                var k = 0
                for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
                return k
            }
            fun returned(c: Boolean, n: Int): Int {
                requires { n >= 0 && n <= 3 }
                ensures { r: Int -> r >= 0 }
                return if (c) { var m = Lim(1); m = Lim(2); m.v } else { var k = 0; for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }; k }
            }
            fun behindNull(x: Int?, n: Int): Int {
                requires { n >= 0 && n <= 3 }
                ensures { r: Int -> r == 0 || r == 2 }
                if (x == null) { var m = Lim(1); m = Lim(2); return m.v }
                var k = 0
                for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
                return k
            }
            fun behindAnd(c: Boolean, n: Int): Int {
                requires { n >= 0 && n <= 3 }
                ensures { r: Int -> r == 0 }
                val a = c && run { var m = Lim(1); m = Lim(2); m.v == 2 }
                var k = 0
                for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
                return k
            }
            fun kept(n: Int): Int {
                requires { n >= 0 && n <= 3 }
                ensures { r: Int -> r >= 0 && r <= 10 }
                var m = Lim(1)
                val a = if (n > 1) { var q = Lim(2); q = Lim(3); q.v } else 0
                for (i in 0 until n) { m = Lim(i) }
                return m.v
            }
        """.trimIndent())
        assertEquals(emptyList<String>(), c.errors)
        assertTrue(c.report.startsWith("6 functions proved (6 automatically, 0 by hand)"), c.report)
    }

    @Test fun `what a loop in a block does to a var of the block is still checked`() {
        // On the JVM tooLarge(true, 2) throws in the constructor of Lim, and stale(true, 1) is 2.
        val found = compile("ended-checked", "Core.kt" to head + lim + """
            fun tooLarge(c: Boolean, n: Int): Int {
                requires { n >= 0 && n <= 3 }
                ensures { r: Int -> r >= 0 && r <= 10 }
                return if (c) { var m = Lim(1); var k = 0; while (k < n) { decreases { n - k }; k = k + 1; m = Lim(k + 9) }; m.v } else 0
            }
            fun stale(c: Boolean, n: Int): Int {
                requires { n >= 1 && n <= 3 }
                ensures { r: Int -> r == 1 }
                val a = if (c) { var m = Lim(1); for (i in 0 until n) { m = Lim(i + 2) }; m.v } else 1
                return a
            }
        """.trimIndent()).errors
        assertEquals(listOf("Core.kt:7: cannot prove in tooLarge: init check of Lim", "Core.kt:11: cannot prove in stale: ensures of stale"), found)
    }
}
