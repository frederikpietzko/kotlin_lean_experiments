package app.more

// Code that a portable function runs without calling it by name, and other parts of Kotlin.
import bank.core.*
import korrekt.*
import kotlin.concurrent.thread
import kotlin.properties.Delegates
fun anywhere(f: @Portable () -> Unit) { thread { f() } }
var hits = 0
class Observed { var n by Delegates.observable(0) { _, _, _ -> hits++ }; val m by lazy { hits++ } }
class Screen(val title: String, var draft: String)
fun d01(o: Observed) = anywhere { println(o.m) } // ! a '@Portable' function cannot use 'hits' (in m, which it uses): it is
fun d02(o: Observed) = anywhere { o.n = 3 } // ! a '@Portable' function cannot use 'hits' (in n, which it uses): it is
val byLazy by lazy { hits++ }
fun d03() = anywhere { println(byLazy) } // ! a '@Portable' function cannot use 'hits' (in byLazy, which it uses): i
var Int.ext: Int get() = hits; set(v) { hits = v }
fun d04() = anywhere { 3.ext = 4 } // ! a '@Portable' function cannot use 'ext': it is a 'var', and another th
fun d05() = anywhere { println(3.ext) } // ! a '@Portable' function cannot use 'ext': it is a 'var', and another th
operator fun Int.invoke() { hits++ }
fun d06() = anywhere { 3() } // ! a '@Portable' function cannot use 'hits' (in invoke, which it uses): i
infix fun Int.bump(n: Int) { hits += n }
fun d07() = anywhere { 3 bump 4 } // ! a '@Portable' function cannot use 'hits' (in bump, which it uses): it
fun d08() = anywhere { val f = ::hits; f.set(3) } // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d09() = anywhere { val r = Runnable { hits++ }; r.run() } // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d10() = anywhere { val o = object : Runnable { override fun run() { hits++ } }; o.run() } // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d11() = anywhere { class L { init { hits++ } }; L() } // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
class Sup { constructor(n: Int) { hits += n } }
fun d12() = anywhere { Sup(1) } // ! a '@Portable' function cannot use 'hits' (in Sup, which it uses): it i
open class SupInit { init { hits++ } }; class SubInit : SupInit()
fun d13() = anywhere { SubInit() } // ! a '@Portable' function cannot use 'hits' (in SupInit, which it uses):
fun withDefault(n: Int = hits++) = n
fun d14() = anywhere { withDefault() } // ! a '@Portable' function cannot use 'hits' (in withDefault, which it use
fun d15() = anywhere { withDefault(3) } // ! a '@Portable' function cannot use 'hits' (in withDefault, which it use
enum class E { A { override fun f() { hits++ } }; abstract fun f() }
fun d16() = anywhere { E.A.f() } // ! a '@Portable' function cannot use 'hits' (in f, which it uses): it is
enum class E2 { A; var n = 0 }
fun d17() = anywhere { E2.A.n++ } // ! a '@Portable' function cannot use 'A': its property 'n' is a 'var'; ma
object Lazy1 { init { hits++ }; val x = 1 }
fun d18() = anywhere { println(Lazy1.x) } // ! a '@Portable' function cannot use 'hits' (in Lazy1, which it uses): it
class Comp { companion object { var c = 0; val list = ArrayList<Int>() } }
fun d19() = anywhere { Comp.c++ } // ! a '@Portable' function cannot use 'Companion.c': it is a 'var', and an
fun d20() = anywhere { Comp.list.add(1) } // ! a '@Portable' function cannot use 'Companion.list': nobody knows if se
fun d21(s: Screen) = anywhere { with(s) { draft = "x" } } // ! a '@Portable' function cannot use 's': its property 'draft' is a 'var'
fun d22(s: Screen) = anywhere { s.apply { draft = "x" } } // ! a '@Portable' function cannot use 's': its property 'draft' is a 'var'
fun d23(s: Screen) = anywhere { val (a) = listOf(s); a.draft = "x" } // ! a '@Portable' function cannot use 's': its property 'draft' is a 'var'
fun d24(s: Array<Int>) = anywhere { s[0] = 3 } // ! a '@Portable' function cannot use 's': nobody knows if several threads
fun d25(s: IntArray) = anywhere { s[0]++ } // ! a '@Portable' function cannot use 's': nobody knows if several threads
fun d26(s: Iterator<Int>) = anywhere { s.next() } // ! a '@Portable' function cannot use 's': nobody knows if several threads
fun d27(s: Sequence<Int>) = anywhere { s.forEach { println(it) } } // ! a '@Portable' function cannot use 's': nobody knows if several threads
fun d28(s: Pair<Screen, Int>) = anywhere { s.first.draft = "x" } // ! a '@Portable' function cannot use 's': there is Screen inside: its pro
fun d29(s: Lazy<Screen>) = anywhere { s.value.draft = "x" } // ! a '@Portable' function cannot use 's': there is Screen inside: its pro
fun d30() { var n = 0; val f = object { fun g() { n++ } }; anywhere { f.g() } } // ! a '@Portable' function cannot use 'n' (in g, which it uses): it is a '
fun d31() { val c = object { var n = 0 }; anywhere { c.n++ } } // ! a '@Portable' function cannot use 'c.n': it is a 'var', and another th
data class Dat(val xs: MutableList<Int>); fun d32(d: Dat) = anywhere { val (xs) = d; xs.add(1) } // ! a '@Portable' function cannot use 'd': Dat.xs: nobody knows if several
fun d33(d: Dat) = anywhere { d.component1().add(1) } // ! a '@Portable' function cannot use 'd': Dat.xs: nobody knows if several
fun d34(d: Dat) = anywhere { d.copy() } // ! a '@Portable' function cannot use 'd': Dat.xs: nobody knows if several
lateinit var late: Screen
fun d35() = anywhere { println(late) } // ! a '@Portable' function cannot use 'late': it is a 'var', and another t
fun d36(vararg s: Int) = anywhere { s[0] = 1 } // ! a '@Portable' function cannot use 's': nobody knows if several threads
suspend fun sus() { hits++ }
fun d37() { val f: @Portable suspend () -> Unit = { sus() } } // ! a '@Portable' function cannot use 'hits' (in sus, which it uses): it i
fun d38() { val f: @Portable suspend () -> Unit = { hits++ } } // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
context(s: Screen) fun d39() = anywhere { s.draft = "x" } // ! a '@Portable' function cannot use 's': its property 'draft' is a 'var'
fun <T : Screen> d40(s: T) = anywhere { s.draft = "x" } // ! a '@Portable' function cannot use 's': its type is not known
fun <T : Int> d41(s: T) = anywhere { println(s) } // ! a '@Portable' function cannot use 's': its type is not known
fun d42(e: Exception) = anywhere { println(e.message) } // ! a '@Portable' function cannot use 'e': nobody knows if several threads
fun d43(s: Set<Any>) = anywhere { println(s) } // ! a '@Portable' function cannot use 's': there is Any inside: nobody kno
inline fun twice(f: () -> Unit) { f(); f() }
fun d44() { var n = 0; anywhere { twice { n++ } } } // ! a '@Portable' function cannot use 'n': it is a 'var', and another thre
inline fun <reified T> typed() = hits
fun d45() = anywhere { println(typed<Int>()) } // ! a '@Portable' function cannot use 'hits' (in typed, which it uses): it
fun d46() = anywhere(fun() { hits++ }) // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d47() = anywhere(@Suppress("x") { hits++ }) // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d48() = anywhere(f = { hits++ }) // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d49(b: Boolean) = anywhere(if (b) { { hits++ } } else { {} }) // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d50(b: Boolean) = anywhere(when { b -> run { { hits++; Unit } } else -> { {} } }) // ! 'run' is not known to be '@Portable', but this place needs a function
class Fn : () -> Unit { var n = 0; override fun invoke() { n++ } }
fun d51() = anywhere(Fn()) // ! this function is not known to be '@Portable', but this place needs a f
fun d52() = anywhere(object : () -> Unit { override fun invoke() { hits++ } }) // ! this function is not known to be '@Portable', but this place needs a f
fun d53() = anywhere { "a".apply { hits++ } } // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
val table: Map<String, MutableList<Int>> = mapOf()
fun d54() = anywhere { table["a"]!!.add(1) } // ! a '@Portable' function cannot use 'table': there is MutableList inside
val String.shout get() = hits
fun d55() = anywhere { "a".shout } // ! a '@Portable' function cannot use 'hits' (in shout, which it uses): it
fun d56() = anywhere { buildString { append(hits) } } // ! a '@Portable' function cannot use 'hits': it is a 'var', and another t
fun d57() = anywhere { println(Lazy1.x) } // ! a '@Portable' function cannot use 'hits' (in Lazy1, which it uses): it
enum class E3 { A { override fun f() = 1 }, B { var k = 0; override fun f() = k++ }; abstract fun f(): Int }
fun d58(e: E3) = anywhere { println(e) } // ! a '@Portable' function cannot use 'e': its property 'k' is a 'var'; ma
enum class E4(val s: String) { A("a") { override fun f() = 1 }, B("b") { override fun f() = 2 }; abstract fun f(): Int }
fun d59(e: E4) = anywhere { println(e.f() + E4.A.f() + E4.entries.size + e.s.length + E4.valueOf("A").ordinal) }
object Plain2 { val names = listOf("a"); fun f() = names.size; init { require(names.size == 1) } }
val lazily by lazy { listOf(1, 2) }
fun d60(n: Int = 3) = anywhere { println(lazily.size + Plain2.f() + Plain2.names.size + n) }
class Def(val n: Int = hits++) { constructor(s: String, m: Int = hits++) : this(m + s.length) }
fun d61() = anywhere { Def() } // ! a '@Portable' function cannot use 'hits' (in Def, which it uses): it i
fun d62() = anywhere { Def("a") } // ! a '@Portable' function cannot use 'hits' (in Def, which it uses): it i
fun d63() = anywhere { println(Lazy1) } // ! a '@Portable' function cannot use 'hits' (in Lazy1, which it uses)
