package app

import bank.core.*
import korrekt.*
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

// Functions that several threads cannot call. Every line with "// !" has to be reported.

fun anywhere(f: @Portable () -> Unit) { thread { f() } }
class Listener(val onEvent: @Portable (Int) -> Unit)
class Plain(val onEvent: (Int) -> Unit)
class Screen(val title: String, var draft: String) { val list = ArrayList<Int>(); val computed get() = draft.length }
class Hidden(val s: Screen)
open class Open(val n: Int)
interface Service { fun f(): Int }
var hits = 0
val cache = HashMap<Int, Int>()
val lines = StringBuilder()
object State { var n = 0; val m = 1; fun bump() { n++ } }
fun bump() { hits++ }
fun deep() = deeper()
fun deeper() = cache.size
val computedGlobal: Int get() = hits
class Init { val n = hits++ }
interface Shape { fun area(): Int }
class Square : Shape { override fun area(): Int = hits }

fun local() { var n = 0; anywhere { n++ } } // ! a '@Portable' function cannot use 'n'
fun local2() { var n = 0; anywhere { println(n) }; n = 3 } // ! a '@Portable' function cannot use 'n'
fun nested() { var n = 0; anywhere { repeat(3) { n += it } } } // ! a '@Portable' function cannot use 'n'
fun global() = anywhere { hits++ } // ! a '@Portable' function cannot use 'hits'
fun global2() = anywhere { println(cache.size) } // ! a '@Portable' function cannot use 'cache'
fun global3() = anywhere { println(State.n) } // ! a '@Portable' function cannot use 'State.n'
fun global4() = anywhere { State.bump() } // ! a '@Portable' function cannot use 'State'
fun global5() = anywhere { println(computedGlobal) } // ! a '@Portable' function cannot use 'hits' (in computedGlobal, which it uses)
fun called() = anywhere { bump() } // ! a '@Portable' function cannot use 'hits' (in bump, which it uses)
fun called2() = anywhere { println(deep()) } // ! a '@Portable' function cannot use 'cache' (in deeper, which it uses)
fun called3() = anywhere(::bump) // ! a '@Portable' function cannot use 'hits' (in bump, which it uses)
fun called4() = anywhere { println(Init().n) } // ! a '@Portable' function cannot use 'hits' (in Init, which it uses)
fun called5() = anywhere { val s: Shape = Square(); println(s.area()) } // ! a '@Portable' function cannot use 'hits' (in area, which it uses)
fun called6() { var n = 0; fun f() { n++ }; anywhere { f() } } // ! a '@Portable' function cannot use 'n' (in f, which it uses)
fun list(xs: ArrayList<Int>) = anywhere { xs.add(1) } // ! a '@Portable' function cannot use 'xs'
fun mutableList(xs: MutableList<Int>) = anywhere { xs.add(1) } // ! a '@Portable' function cannot use 'xs'
fun inside(xs: List<StringBuilder>) = anywhere { println(xs.size) } // ! there is StringBuilder inside
fun functions(xs: List<@Portable () -> Unit>) = anywhere { xs.forEach { it() } } // ! there are functions inside
fun reference(x: AtomicReference<StringBuilder>) = anywhere { x.get().append("a") } // ! there is StringBuilder inside
fun builder() = anywhere { lines.append("x") } // ! a '@Portable' function cannot use 'lines'
fun screen(s: Screen) = anywhere { s.draft = "x" } // ! a '@Portable' function cannot use 's'
fun screen2(s: Screen) = anywhere { println(s.draft) } // ! a '@Portable' function cannot use 's.draft'
fun screen3(s: Screen) = anywhere { s.list.add(1) } // ! a '@Portable' function cannot use 's.list'
fun screen4(s: Screen) = anywhere { println(s.computed) } // ! a '@Portable' function cannot use 's'
fun screen5(h: Hidden) = anywhere { val s = h.s; s.draft = "x" } // ! a '@Portable' function cannot use 's'
fun screen6(h: Hidden) = anywhere { println(h) } // ! a '@Portable' function cannot use 'h'
fun Screen.receiver() = anywhere { draft = "x" } // ! a '@Portable' function cannot use 'this'
fun open(o: Open) = anywhere { println(o) } // ! Open can have subclasses
fun service(s: Service) = anywhere { s.f() } // ! Service can have subclasses
fun <T> unknown(x: T) = anywhere { println(x) } // ! its type is not known
fun any(x: Any) = anywhere { println(x) } // ! nobody knows if several threads can use Any
fun counter(c: Counter) = anywhere { c.inc() } // ! a '@Portable' function cannot use 'c'
fun counter2(c: Counter) = anywhere { println(c.count) } // ! a '@Portable' function cannot use 'c.count'
fun counter3(c: Counter) = anywhere { println(c.double) } // ! a '@Portable' function cannot use 'c'
fun counter4(c: Counter) { val f: @Portable () -> Unit = c::reset; anywhere(f) } // ! a '@Portable' function cannot keep what is in front of '::'
fun passed(f: () -> Unit) = anywhere(f) // ! 'f' is not known to be '@Portable'
fun passed2(f: () -> Unit) = anywhere { f() } // ! a '@Portable' function cannot use 'f'
fun passed3(p: Plain) = Listener(p.onEvent) // ! 'onEvent' is not known to be '@Portable'
fun passed4(p: Plain) = anywhere { p.onEvent(1) } // ! a '@Portable' function cannot use 'p.onEvent'
fun passed5(b: Boolean, f: () -> Unit) = anywhere(if (b) f else ::hello) // ! 'f' is not known to be '@Portable'
fun hello() {}
fun passed6(f: () -> Unit) { val g = f; anywhere(g) } // ! 'f' is not known to be '@Portable'
fun passed7() { var n = 0; val g = { n++; Unit }; anywhere(g) } // ! a '@Portable' function cannot use 'n'
fun passed8(f: () -> Unit) = anywhere(f as @Portable () -> Unit) // ! 'f' is not known to be '@Portable'
fun passed9(xs: List<@Portable () -> Unit>) = anywhere(xs[0]) // ! 'get' is not known to be '@Portable'
fun passed10(): (@Portable () -> Unit) -> Unit = { f -> anywhere(f) } // ! 'f' is not known to be '@Portable'
fun result(f: () -> Unit): @Portable () -> Unit = f // ! 'f' is not known to be '@Portable'
fun result2(): @Portable () -> Unit { var n = 0; return { n++ } } // ! a '@Portable' function cannot use 'n'
class Field { var n = 0; val f: @Portable () -> Unit = { n++ } } // ! a '@Portable' function cannot use 'this.n'
class Assigned { var f: @Portable () -> Unit = {}; fun set(g: () -> Unit) { f = g } } // ! 'g' is not known to be '@Portable'
fun assigned(g: () -> Unit) { var f: @Portable () -> Unit = {}; f = g; anywhere(f) } // ! 'g' is not known to be '@Portable'
fun default(f: @Portable () -> Unit = { hits++ }) = f() // ! a '@Portable' function cannot use 'hits'
fun nullable(f: (() -> Unit)?) = anywhere(f ?: {}) // ! 'f' is not known to be '@Portable'
interface Base { val f: @Portable () -> Unit; fun g(x: () -> Unit) }
class Derived(override val f: () -> Unit) : Base { override fun g(x: () -> Unit) {} } // ! needs the marker as well
class Derived2 : Base { override val f: @Portable () -> Unit = {}; override fun g(x: @Portable () -> Unit) {} } // ! callers of the overridden function do not know
fun meter(): Meter { var n = 0; return Meter(0) { n++; n } } // ! a '@Portable' function cannot use 'n'
fun par(xs: MutableList<Int>) = parallel({ xs.add(1) }, { println() }) // ! a '@Portable' function cannot use 'xs'
fun par2(): Int { var n = 0; parallel({ n++ }, { }); return n } // ! a '@Portable' function cannot use 'n'
fun startsWrong(g: () -> Unit) { var f: @Portable () -> Unit = g; f = {}; anywhere(f) } // ! 'g' is not known to be '@Portable'
class InInit(g: () -> Unit) { val f: @Portable () -> Unit; init { f = g } } // ! 'g' is not known to be '@Portable'
fun attempted(g: () -> Unit) = anywhere(try { g } catch (e: Exception) { {} }) // ! 'g' is not known to be '@Portable'
open class Changing { open val a = 1; var b = 2 }
fun overridden(o: Changing) = anywhere { println(o.a) } // ! a '@Portable' function cannot use 'o'
class Computing { var n = 1; val a: Int = 1; val b: Int = 2; get() = field + n }
fun computing(o: Computing) = anywhere { println(o.a + o.b) } // ! a '@Portable' function cannot use 'o'
fun secondName(s: Screen) = anywhere { val t = s; println(t.title + t.draft) } // ! a '@Portable' function cannot use
fun wholeRule(r: Rule) = anywhere { println(r) } // ! a '@Portable' function cannot use 'r': Rule.test is a function
sealed class Shown { var times = 0 }
class Page(val n: Int) : Shown()
object Home : Shown()
fun inherited(p: Page) = anywhere { p.times++ } // ! a '@Portable' function cannot use 'p'
fun inherited2(p: Page) = anywhere { println(p) } // ! a '@Portable' function cannot use 'p'
fun inherited3() = anywhere { Home.times++ } // ! a '@Portable' function cannot use 'Home'
class Sub(val m: Int) : Open(m)
class Late : Changing()
fun inherited4(l: Late) = anywhere { println(l) } // ! a '@Portable' function cannot use 'l': its property 'b' is a 'var'
class Items : ArrayList<Int>()
fun inherited5(i: Items) = anywhere { println(i) } // ! nobody knows if several threads can use Items
abstract class Abstract(val n: Int)
fun abstract(a: Abstract) = anywhere { println(a) } // ! Abstract can have subclasses
sealed interface Event
class Click(val x: Int) : Event
class Typed(var text: String) : Event
fun sealed(e: Event) = anywhere { println(e) } // ! a '@Portable' function cannot use 'e': its property 'text' is a 'var'
fun fine(s: Sub) = anywhere { println(s.n + s.m) }
fun screen7(s: Screen?) = anywhere { println(s?.draft) } // ! a '@Portable' function cannot use 's.draft'
open class Above { val x: Int get() = hits; fun up() { hits++ }; open fun change() {} }
class Below : Above()
open class Middle : Above()
class Lowest : Middle() { override fun change() { hits++ } }
interface WithBody { fun body() { hits++ } }
class HasBody : WithBody
class Wrapped(w: WithBody) : WithBody by w
fun above() = anywhere { Below().up() } // ! a '@Portable' function cannot use 'hits'
fun above2() = anywhere { println(Below().x) } // ! a '@Portable' function cannot use 'hits'
fun above3() = anywhere { HasBody().body() } // ! a '@Portable' function cannot use 'hits'
fun above4() = anywhere { val m: Middle = Lowest(); m.change() } // ! a '@Portable' function cannot use 'hits'
fun above5() = anywhere(Below()::up) // ! a '@Portable' function cannot
fun above6() = anywhere { Wrapped(HasBody()).body() } // ! a '@Portable' function cannot use 'hits'
fun above7() = anywhere { object : Above() {}.up() } // ! a '@Portable' function cannot use 'hits'
fun above8() = anywhere { Later(3).go() } // ! a '@Portable' function cannot use 'hits'
class Later(val n: Int) { val f by lazy { hits++ }; fun go() = f }
fun changed() { var n = 0; val r: (() -> Unit) -> Unit = ::anywhere; r { n++ } } // ! is not known to be '@Portable'
fun changed2(f: () -> Unit) { val r: (() -> Unit) -> Unit = { anywhere(it) }; r(f) } // ! 'it' is not known to be '@Portable'
fun changed3(f: () -> Unit) = f.let(::anywhere) // ! is not known to be '@Portable'
// So there is no function value that asks for a '@Portable' function without saying it.
class Starts : (@Portable () -> Unit) -> Unit { override fun invoke(f: @Portable () -> Unit) = anywhere(f) } // ! callers of the overridden function do not know
fun changed5(f: () -> Unit) { val r: (() -> Unit) -> Unit = Starts(); r(f) }
fun interface Later2 { fun go(f: @Portable () -> Unit) }
fun changed6(l: Later2, f: () -> Unit) = l.go(f) // ! 'f' is not known to be '@Portable'
fun changed7(xs: List<() -> Unit>) { val ys: List<@Portable () -> Unit> = xs; anywhere(ys[0]) } // ! 'get' is not known to be '@Portable'
