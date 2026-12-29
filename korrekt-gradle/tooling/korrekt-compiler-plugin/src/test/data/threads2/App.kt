package app

import bank.core.*
import korrekt.*
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

// Every way to get two threads to the same object. Every line with "// !" has to be reported.

val global = Counter(0, 0) // ! a property cannot hold a Counter
object Global { var counter: Counter? = null } // ! a property cannot hold a Counter
class Service(private val counter: Counter) { fun hit() = counter.inc() } // ! a property cannot hold a Counter
class Lists { val all = ArrayList<Counter>() } // ! a property cannot hold a Counter
class Lazily { val c by lazy { Counter(1, 1) } } // ! a property cannot hold a Counter
class Atomic { val c = AtomicReference(Counter(1, 1)) } // ! a property cannot hold a Counter
class Late { lateinit var c: Counter } // ! a property cannot hold a Counter
fun list(c: Counter) = listOf(c) // ! 'listOf' works with any type
fun list2(c: Counter) { val x = mutableListOf<Any>(); x.add(c) } // ! here a Counter becomes 'Any'
fun list3(c: Counter) = listOf<Any>(c) // ! here a Counter becomes 'Any'
fun any(c: Counter): Any = c // ! here a Counter becomes 'Any'
fun any2(c: Counter) { val x: Any = if (c.count > 3) c else 5; println(x) } // ! here a Counter becomes 'Any'
fun any3(c: Counter) = keep(c) // ! here a Counter becomes 'Any'
fun keep(x: Any) { kept = x }
var kept: Any? = null
fun back(): Counter = kept as Counter // ! nobody can see where this Counter comes from
fun back2(): Int { val k = kept; return if (k is Counter) k.count else 0 } // ! nobody can see where this Counter comes from
fun <T> store(x: T) { kept = x }
fun generic(c: Counter) = store(c) // ! 'store' works with any type
fun pair(c: Counter) = c to 1 // ! 'to' works with any type
fun params(cs: List<Counter>) = cs.size // ! 'List' cannot hold a Counter
fun array(c: Counter) = arrayOf(c) // ! 'arrayOf' works with any type

fun later(c: Counter) = thread { c.inc() } // ! this code may run later or in another thread
fun later2(c: Counter) = thread { println(c.count) } // ! this code may run later or in another thread
fun later3(c: Counter): () -> Int = { c.inc() } // ! this code may run later or in another thread
fun later4(c: Counter) { val f = c::inc; thread { f() } } // ! this function may be called later
fun later5(c: Counter) { fun f() { c.inc() }; thread { f() } } // ! this code may run later or in another thread
fun later6(c: Counter) = object : Runnable { override fun run() { c.inc() } } // ! this code may run later or in another thread
fun later7(c: Counter) = Runnable { c.inc() } // ! this code may run later or in another thread
fun later8() { var c = Counter(1, 1); val t = thread { println(c.id) }; c = Counter(2, 2); t.join(); println(c.count) } // ! this code may run later or in another thread
fun later9() { var c: Counter? = null; thread { c = Counter(1, 1) }; println(c?.count) } // ! this code may run later or in another thread
fun later10(c: Counter) = thread { repeat(3) { c.inc() } } // ! this code may run later or in another thread
fun later11(c: Counter?) = thread { println(c?.count) } // ! this code may run later or in another thread
inline fun crossed(crossinline f: () -> Unit) { thread { f() } }
fun later12(c: Counter) = crossed { c.inc() } // ! this code may run later or in another thread
fun later13(c: Counter) = sequence { yield(c.inc()) } // ! this code may run later or in another thread
class Local(c: Counter) { val f = { c.inc() } } // ! this code may run later or in another thread

fun known(c: Counter) = Guarded(c) // ! only a new object can be put into a 'Guarded'
fun known2(): Guarded<Counter> { val c = Counter(1, 1); val g = Guarded(c); c.inc(); return g } // ! only a new object can be put into a 'Guarded'
fun known3() = Guarded(mine()) // ! only a new object can be put into a 'Guarded'
fun mine(): Counter { val c = Counter(1, 1); return c }
fun known4(): Counter { var k = Counter(0, 0); val g = Guarded(Counter(1, 1).also { k = it }); g.change { it.inc() }; return k } // ! 'k' is declared outside of this lambda
fun known5(c: Counter) = Guarded(Counter(1, 1).let { c }) // ! only a new object can be put into a 'Guarded'
fun known6(b: Boolean, c: Counter) = Guarded(if (b) Counter(1, 1) else c) // ! only a new object can be put into a 'Guarded'
fun other() = Guarded(StringBuilder()) // ! a 'Guarded' is for mutable objects of a verified core
fun other2() = Guarded(Info(1)) // ! a 'Guarded' is for mutable objects of a verified core
fun <T : Any> other3(x: T) = Guarded(x) // ! a 'Guarded' is for mutable objects of a verified core
fun unportable() = Guarded(Ticker(1) { it }) // ! several threads will call the function in Ticker.f
fun unportable2() = Guarded(Holds(1)) // ! several threads will call the function in Ticker.f

fun leak(g: Guarded<Counter>) = g.change { it } // ! 'change' cannot return the object
fun leak2(g: Guarded<Counter>): Int { var k: Counter? = null; g.change { k = it }; return k!!.inc() } // ! 'k' is declared outside of this lambda
fun leak3(g: Guarded<Counter>) = g.look { it } // ! 'look' cannot return the object
fun leak4(g: Guarded<Counter>) = g.change { c -> { c.inc() } } // ! this code may run later or in another thread
fun leak5(g: Guarded<Counter>) = g.change { c -> thread { c.inc() } } // ! this code may run later or in another thread
fun leak6(g: Guarded<Counter>): Int { var k = Counter(0, 0); g.change { c -> repeat(1) { k = c } }; return k.inc() } // ! 'k' is declared outside of this lambda
fun leak7(g: Guarded<Counter>) { var k = Counter(0, 0); val f = { c: Counter -> k = c }; g.change { f(it) }; k.inc() } // ! this code may run later or in another thread
fun leak8(g: Guarded<Counter>) = g.change { keep(it) } // ! here a Counter becomes 'Any'
fun leak9(g: Guarded<Counter>) = g.change { listOf(it) } // ! 'listOf' works with any type

fun look(g: Guarded<Counter>) = g.look { it.inc() } // ! inside of 'look' nothing can change
fun look2(g: Guarded<Counter>) { g.look { it.count = 3 } } // ! inside of 'look' nothing can change
fun look3(g: Guarded<Counter>) = g.look { val c = it; c.inc() } // ! inside of 'look' nothing can change
fun look4(g: Guarded<Counter>) = g.look { bump(it) } // ! inside of 'look' nothing can change
fun bump(c: Counter) { c.inc() }
fun look5(g: Guarded<Counter>) = g.look { it.run { inc() } } // ! inside of 'look' nothing can change
fun look6(g: Guarded<Counter>) = g.look { c -> repeat(1) { c.inc() } } // ! inside of 'look' nothing can change
fun look7(g: Guarded<Counter>) = g.look { it.also { }.inc() } // ! inside of 'look' nothing can change
fun look8(g: Guarded<Counter>) = g.look { it.let { x -> x.reset() } } // ! inside of 'look' nothing can change
fun look9(g: Guarded<Counter>) = g.look { (if (it.count > 1) it else Counter(1, 1)).inc() } // ! inside of 'look' nothing can change

fun known7(c: Counter?) = Guarded(c!!) // ! only a new object can be put into a 'Guarded'
fun local(c: Counter) { class L { init { c.inc() } }; thread { L() } } // ! this code may run later or in another thread
inline fun kept(noinline f: () -> Unit) { thread { f() } }
fun later14(c: Counter) = kept { c.inc() } // ! this code may run later or in another thread
fun later15(t: Ticker) = thread { println(t.f(1)) } // ! this code may run later or in another thread
fun attempt() { val x: Any = try { Counter(1, 1) } catch (e: Exception) { 1 }; kept = x } // ! here a Counter becomes 'Any'
fun block(b: Boolean) { val x: Any = if (b) { println(); Counter(1, 1) } else 1; kept = x } // ! here a Counter becomes 'Any'
fun default(x: Any = Counter(1, 1)) { kept = x } // ! here a Counter becomes 'Any'
fun variable() { val l: List<Counter>? = null; println(l) } // ! 'List' cannot hold a Counter
val hidden: Any = Counter(1, 1) // ! here a Counter becomes 'Any'
class InInit { val x: Any; init { x = Counter(1, 1) } } // ! here a Counter becomes 'Any'
fun assigned() { var x: Any = 1; x = Counter(1, 1); kept = x } // ! here a Counter becomes 'Any'
fun many(vararg xs: Any) { kept = xs[0] }
fun passed() = many(Counter(1, 1)) // ! an array cannot hold a Counter
fun nested() { println(ArrayList<List<Counter>>().size) } // ! 'List' cannot hold a Counter
fun unportable3() = Guarded(Steps(1, Stop)) // ! several threads will call the function in Call.f
fun inherited(g: Guarded<Counter>) = g.look { Up(1).change(it) } // ! inside of 'look' nothing can change
fun inherited2(g: Guarded<Counter>) = g.look { Down.change(it) } // ! inside of 'look' nothing can change
fun inherited3(g: Guarded<Counter>) = g.look { Up(1).see(it) } || g.change { Up(1).change(it); Down.see(it) }

// Functions, and other types, that do not say that a Counter is involved.
val bag = mutableListOf<Any>()
fun toBag(x: Any) { bag.add(x) }
fun interface Task { fun go(c: Counter) }
fun task(t: Task) { t.go(counter(1)) }
fun a01() = task(bag::add) // ! the type of this function does not say that it gets or returns a Counter
fun a02(c: Counter) { c.let(::toBag) } // ! the type of this function does not say that it gets or returns a Counter
fun a03(c: Counter) { c.also(bag::add) } // ! the type of this function does not say that it gets or returns a Counter
fun a04(c: Counter) { val f: (Any) -> Unit = { bag.add(it) }; val g: (Counter) -> Unit = f; g(c) } // ! the type of this function does not say that it gets or returns a Counter
fun a05(g: Guarded<Counter>) { g.change(::toBag) } // ! the type of this function does not say that it gets or returns a Counter
fun a06(g: Guarded<Counter>, f: (Any) -> Unit) { g.change(f) } // ! the type of this function does not say that it gets or returns a Counter
fun a07(f: () -> Counter): () -> Any = f // ! the type of this function does not say that it gets or returns a Counter
fun use(c: Counter, f: (Counter) -> Unit) = f(c)
fun a08(c: Counter, f: (Any) -> Unit) = use(c, f) // ! the type of this function does not say that it gets or returns a Counter
fun a09(c: Counter) = use(c, ::toBag) // ! the type of this function does not say that it gets or returns a Counter
fun a10(g: Guarded<Counter>) = g.look(Counter::inc) // ! inside of 'look' nothing can change, so
fun change(c: Counter): Int = c.inc()
fun a11(g: Guarded<Counter>) = g.look(::change) // ! inside of 'look' nothing can change, so
fun a12(g: Guarded<Counter>) { val f = { c: Counter -> c.inc() }; g.look(f) } // ! inside of 'look' nothing can change, but nobody can see
fun a13(g: Guarded<Counter>, f: (Counter) -> Int) { g.look(f) } // ! inside of 'look' nothing can change, but nobody can see
fun a14(xs: List<(Any) -> Unit>, c: Counter) { val ys: List<(Counter) -> Unit> = xs; ys[0](c) } // ! the type of this function does not say that it gets or returns a Counter
fun a15(xs: ArrayList<(Any) -> Unit>, c: Counter) { val ys: Collection<(Counter) -> Unit> = xs; ys.first()(c) } // ! the type of this function does not say that it gets or returns a Counter
fun a16(f: Any, c: Counter) { (f as (Counter) -> Unit)(c) } // ! the type of this function does not say that it gets or returns a Counter
fun a17(f: (Any) -> Unit): (Counter) -> Unit = f // ! the type of this function does not say that it gets or returns a Counter
class H18(val f: (Counter) -> Unit); fun a18(f: (Any) -> Unit) = H18(f) // ! the type of this function does not say that it gets or returns a Counter
fun a19(f: (Any) -> Unit) { var g: (Counter) -> Unit = {}; g = f; g(counter(1)) } // ! the type of this function does not say that it gets or returns a Counter
fun a20(f: (Any) -> Unit) { val t = Task(f); t.go(counter(1)) } // ! the type of this function does not say that it gets or returns a Counter
fun a21(f: ((Counter) -> Unit) -> Unit): ((Any) -> Unit) -> Unit = f // ! the type of this function does not say that it gets or returns a Counter
fun a22(b: Boolean, f: (Any) -> Unit, c: Counter) { val g: (Counter) -> Unit = if (b) f else { _ -> }; g(c) } // ! the type of this function does not say that it gets or returns a Counter
fun a23(vararg f: (Counter) -> Unit) = f[0](counter(1)); fun a23b(f: (Any) -> Unit) = a23(f) // ! the type of this function does not say that it gets or returns a Counter
fun a24(f: (Any) -> Unit) = counter(1).apply(f) // ! the type of this function does not say that it gets or returns a Counter
fun fine1(c: Counter) { c.let(Counter::inc); c.let(::change) }
fun fine2(g: Guarded<Counter>, f: (Counter) -> Unit) { g.change(f); g.change(::change); g.change(Counter::inc); g.look(Counter::isBig) }
fun fine3(xs: List<(Counter) -> Unit>, c: Counter) { for (x in xs) x(c); xs.forEach { it(c) } }
fun b01(c: Counter) = c::count // ! cannot keep the Counter
class Many : ArrayList<Counter>() // ! 'ArrayList' cannot hold a Counter
interface Make<T> { fun make(): T }
class Made : Make<Counter> { override fun make() = counter(1) } // ! 'Make' cannot hold a Counter
open class Maker { open fun make(): Any = 1 }
class Made2 : Maker() { override fun make(): Counter = counter(1) } // ! here a Counter becomes 'Any'
interface Handles { val f: (Counter) -> Unit }
class Handles2(override val f: (Any) -> Unit) : Handles // ! the type of this function does not say
class Stores : (Any) -> Unit { override fun invoke(x: Any) { bag.add(x) } }
fun b02(c: Counter) = use(c, Stores()) // ! the type of this function does not say
fun b03(): Any = { counter(1) } // ! the type of this function does not say
fun b04(xs: Map<String, (Any) -> Unit>): Map<String, (Counter) -> Unit> = xs // ! the type of this function does not say
fun b05(f: suspend (Any) -> Unit): suspend (Counter) -> Unit = f // ! the type of this function does not say
fun b06(g: Guarded<Counter>) = g.look { it.let(Counter::inc) } // ! inside of 'look' nothing can change
fun b07(g: Guarded<Counter>, f: (Counter) -> Unit) = g.look { it.let(f) } // ! nobody can see what this function does
fun b08(g: Guarded<Counter>, f: Counter.() -> Unit) = g.look { it.f() } // ! inside of 'look' nothing can change
fun b09(g: Guarded<Counter>) = g.look { task { c -> c.inc() }; val f = Counter::inc; f(it) } // ! inside of 'look' nothing can change
fun b10(f: (Any) -> Unit) = listOf<(Counter) -> Unit>(f) // ! the type of this function does not say
fun b11(xs: Array<(Any) -> Unit>) = a23(*(xs as Array<out (Counter) -> Unit>)) // ! the type of this function does not say
fun b12(xs: List<*>, c: Counter) { @Suppress("UNCHECKED_CAST") (xs as List<(Counter) -> Unit>)[0](c) } // ! the type of this function does not say
object Kept { val f: (Counter) -> Unit = bag::add } // ! the type of this function does not say
fun b13(f: (Any) -> Unit = {}, g: (Counter) -> Unit = f) = g(counter(1)) // ! the type of this function does not say
fun fine4(actions: LinkedHashMap<String, (Counter) -> Unit>) { actions["a"] = { it.inc() }; actions.put("b") { it.reset() }; actions["a"]?.invoke(counter(1)) }
fun fine5(g: Guarded<Counter>) = g.look(Counter::count) + g.look { it.let(Counter::count) } + g.look { it.run { count } }
fun fine6(make: () -> Counter) { val c = make(); c.inc(); val again: () -> Counter = make; again().inc(); val t = Task { it.inc() }; t.go(c) }
fun fine7(xs: List<(Counter) -> Unit>): Collection<(Counter) -> Unit> = xs.filter { x -> x != xs[0] }.map { x -> x }
class Derives : ArrayList<Int>(), Handles { override val f: (Counter) -> Unit = { it.inc() } }

// Other parts of Kotlin.
var anything: Any? = null
fun c01(g: Guarded<Counter>) { val h: Guarded<*> = g; anything = h.look { it } } // ! the type of this 'Guarded' does not say what is in it
fun c02(x: Any) { if (x is Guarded<*>) anything = x.look { it } } // ! the type of this 'Guarded' does not say what is in it
fun c03(g: Guarded<Counter>) { @Suppress("UNCHECKED_CAST") anything = (g as Guarded<Any>).change { it } } // ! the type of this 'Guarded' does not say what is in it
inline fun Guarded<Counter>.each(crossinline f: (Counter) -> Unit) { change { f(it) } }
fun c04(g: Guarded<Counter>) { var saved: Counter? = null; g.each { saved = it }; saved?.inc() } // ! this code may run later or in another thread, so it cannot u
inline fun with2(c: Counter, f: (Counter) -> Unit) = f(c)
fun c05(g: Guarded<Counter>) { var saved: Counter? = null; g.change { c -> with2(c) { saved = it } }; saved?.inc() } // ! 'saved' is declared outside of this lambda. It could keep th
fun c06(g: Guarded<Counter>) { val h: ((Counter) -> Int) -> Int = g::look; h { it.inc() } } // ! inside of 'look' nothing can change, but nobody can see what
fun c07(g: Guarded<Counter>) { val h: ((Counter) -> Counter) -> Counter = g::change; h { it }.inc() } // ! 'change' cannot return the object: then it could be used wit
fun c08(g: Guarded<Counter>) = g.look(fun(c: Counter): Int { return c.inc() }) // ! inside of 'look' nothing can change, so the object can only
fun c09(g: Guarded<Counter>, b: Boolean) = g.look(if (b) { c -> c.inc() } else { c -> 1 }) // ! inside of 'look' nothing can change, but nobody can see what
fun c10(g: Guarded<Counter>) = g.look { c -> run { c }.inc() } // ! inside of 'look' nothing can change, so the object can only
fun c11(g: Guarded<Counter>) = g.look { c -> (c as Counter?)?.inc() } // ! inside of 'look' nothing can change, so the object can only
fun c12(g: Guarded<Counter>) = g.look { c -> val d by lazy { c.inc() }; d } // ! this code may run later or in another thread, so it cannot u
fun c13(g: Guarded<Counter>) = g.look { c -> var n = 0; for (i in 0..3) n += c.inc(); n } // ! inside of 'look' nothing can change, so the object can only
fun c14(g: Guarded<Counter>) = g.look { c -> (try { c } finally { }).inc() } // ! inside of 'look' nothing can change, so the object can only
fun c15(g: Guarded<Counter>) = g.look { c -> (if (c.isBig()) c else c).inc() } // ! inside of 'look' nothing can change, so the object can only
fun c16(g: Guarded<Counter>) = g.look { c -> c.count += 1; 1 } // ! inside of 'look' nothing can change, so the object can only
fun c17(g: Guarded<Counter>) = g.look { c -> c.also { it.inc() }; 1 } // ! inside of 'look' nothing can change, so the object can only
fun c18(g: Guarded<Counter>) = g.look { c -> with(c) { this.inc() } } // ! inside of 'look' nothing can change, so the object can only
fun c19(g: Guarded<Counter>) = g.look { c -> c.takeIf { it.isBig() }?.inc() } // ! inside of 'look' nothing can change, so the object can only
fun c20(g: Guarded<Counter>) = g.look { c -> fun h(x: Counter = c): Int { return x.inc() }; h() } // ! this code may run later or in another thread, so it cannot u
fun c21(g: Guarded<Counter>): Int { return g.look { c -> object { fun z() = c.inc() }.z() } } // ! this code may run later or in another thread, so it cannot u
context(c: Counter) fun ctx() = c.inc()
fun c22(g: Guarded<Counter>) = g.look { c -> context(c) { ctx() } } // ! 'context' works with any type, so nobody knows what it does
fun c23(g: Guarded<Counter>) { context(counter(1)) { thread { ctx() } } } // ! 'context' works with any type, so nobody knows what it does
fun c24() { val c = counter(1); val t = thread(start = false, block = { println(c.count) }); t.start(); c.inc() } // ! this code may run later or in another thread, so it cannot u
fun c25() { val (a, b) = counter(1) to counter(2); a.inc() } // ! 'Pair' cannot hold a Counter: other threads could reach it t
class C26(c: Counter) { val go: () -> Int; init { go = { c.inc() } } } // ! this code may run later or in another thread, so it cannot u
class C27(c: Counter) { fun f() = 1; init { thread { c.inc() } } } // ! this code may run later or in another thread, so it cannot u
class C28 { companion object { val c = counter(1) } } // ! a property cannot hold a Counter: other threads could reach
val c29: Counter by lazy { counter(1) } // ! a property cannot hold a Counter: other threads could reach
val Int.c30: Counter get() = counter(this)
@JvmInline value class C31(val c: Counter) // ! a property cannot hold a Counter: other threads could reach
data class C32(val n: Int, val c: Counter?) // ! a property cannot hold a Counter: other threads could reach
fun c33(c: Counter): () -> Unit { fun h() { c.inc() }; return ::h } // ! this code may run later or in another thread, so it cannot u
fun c34(c: Counter) { val r = Runnable { c.inc() }; Thread(r).start() } // ! this code may run later or in another thread, so it cannot u
tailrec fun c35(c: Counter, n: Int): Counter = if (n == 0) c else c35(c, n - 1)
suspend fun c36(c: Counter) { c.inc() }
fun c37(c: Counter): suspend () -> Unit = { c.inc() } // ! this code may run later or in another thread, so it cannot u
fun c38(c: Counter?) { c ?: return; thread { c.inc() } } // ! this code may run later or in another thread, so it cannot u
fun c39(g: Guarded<Counter>) = runCatching { g.change { it } } // ! 'runCatching' works with any type, so nobody knows what it d
fun c40(g: Guarded<Counter>) { lateinit var x: Counter; g.change { x = it }; x.inc() } // ! 'x' is declared outside of this lambda. It could keep the ob
fun c41(g: Guarded<Counter>) { val xs = arrayOfNulls<Counter>(1); g.change { xs[0] = it } } // ! 'Array' cannot hold a Counter: other threads could reach it
fun c42(g: Guarded<Counter>): Int { g.change { c -> anything = object { val n = c } }; return 1 } // ! a property cannot hold a Counter: other threads could reach
class Bomb(val c: Any) : Exception(); fun c43(g: Guarded<Counter>) { g.change { throw Bomb(it) } } // ! here a Counter becomes 'Any', and then nobody can see that o
fun c44(g: Guarded<Counter>) = g.look { listOf(1).fold(it) { a, _ -> a.inc(); a }; 1 } // ! 'fold' works with any type, so nobody knows what it does wit
fun c45(g: Guarded<Counter>) = g.look { c -> c.apply { reset() }; 1 } // ! inside of 'look' nothing can change, so the object can only
fun c46(g: Guarded<Counter>) = g.look { c -> c.run { ::inc }(); 1 } // ! this function may be called later or in another thread, so i
fun c47(g: Guarded<Counter>) = g.look { c -> val h: Counter.() -> Int = { inc() }; c.h() } // ! inside of 'look' nothing can change, so the object can only
fun <T : Counter> c48(t: T) { anything = t }
fun c49(c: Counter) = c48(c) // ! 'c48' works with any type, so nobody knows what it does with
fun <T : Counter> c50(t: T) = thread { t.inc() }
fun fine8(g: Guarded<Counter>) = g.look { c -> c.takeIf { it.isBig() }?.count ?: c.takeUnless { it.isBig() }!!.count }
fun fine9() = Guarded(counter(1).takeIf { it.count == 0 }!!)
@Suppress("UNCHECKED_CAST") fun <T> b14(f: () -> Counter): T = f as T // ! the type of this function does not say
fun b15(xs: Array<(Any) -> Unit>) = a23(*xs) // ! the type of this function does not say
