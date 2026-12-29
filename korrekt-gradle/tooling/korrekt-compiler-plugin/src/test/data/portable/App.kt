package app

import bank.core.*
import korrekt.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

typealias Callback = @Portable (Int) -> Int

fun anywhere(f: @Portable () -> Unit) { thread { f() } }
class Listener(val onEvent: @Portable (Int) -> Unit, val name: String)
data class Price(val cents: Int, val label: String)
class Node(val price: Price, val next: Node?)
sealed interface Shape { data class Square(val a: Int) : Shape; data class Two(val x: Shape, val y: List<Shape>) : Shape }
enum class Color { RED, BLUE }
@Portable class SafeLog { private val lines = StringBuilder(); @Synchronized fun add(s: String) { lines.append(s) } }
class Screen(val title: String, var draft: String) { val price = Price(1, "a"); fun send(l: Listener) = anywhere { l.onEvent(title.length + price.cents) } }
private val table = mapOf("a" to 1)
private val hits = AtomicInteger()
const val LIMIT = 3
object Config { val name = "x"; val sizes = listOf(1, 2) }
fun plus(a: Int, b: Int) = a + b + hits.incrementAndGet()
fun fill(xs: MutableList<Int>) { var n = 0; while (n < LIMIT) xs.add(n++) }

fun immutable(p: Price, n: Node, s: Shape, c: Color, xs: List<Price>, o: Int?) = anywhere { println("$p ${n.next?.price} $s $c ${xs.size} $o ${table["a"]} ${Config.name}") }
fun safe(m: ConcurrentHashMap<String, Int>, g: Guarded<Counter>, l: SafeLog) = anywhere { m["a"] = plus(1, 2); g.change { it.inc() }; l.add("x") }
fun ownState() = anywhere { var s = 0; repeat(3) { s += it }; val xs = ArrayList<Int>(); fill(xs); val f = { s++ }; f(); xs.forEach { s += it } }
fun marked(f: @Portable (Int) -> Int, l: Listener) = anywhere { l.onEvent(f(3)) }
fun parts(s: Screen) = anywhere { println(s.title + s.price.label) }
fun counterParts(c: Counter) = anywhere { println(c.id + c.info.id) }
fun nullable(c: Counter?, s: Screen?) = anywhere { if (c != null && s != null) println(c.id); println(s?.price?.label) }
fun variable(p: Price) { val f: @Portable () -> Unit = { println(p) }; val g = f; anywhere(f); anywhere(g); anywhere(if (p.cents > 1) f else { -> }) }
fun inferred() { val f = { println(1) }; anywhere(f) }
fun make(p: Price): @Portable () -> Unit { if (p.cents > 1) return { println(p) }; return ::hello }
fun hello() = println("hello")
fun bound(p: Price) = anywhere(p::show)
fun Price.show() = println(this)
fun alias(f: Callback): Callback = { f(it) + 1 }
fun meter(p: Price) = Meter(0) { it + p.cents }
fun fromCore() = anywhere { println(logger(2)(3)) }
fun copied(): @Portable () -> Int { var n = 0; n++; val m = n; return { m } }
fun optional(f: (@Portable () -> Unit)?) { anywhere(f ?: ::hello); if (f != null) anywhere(f) }
interface Source { val f: @Portable () -> Unit; fun g(): @Portable () -> Unit }
class Fixed : Source { override val f: @Portable () -> Unit = { hello() }; override fun g(): @Portable () -> Unit = f }
fun local() { fun help(x: Int): Int { return x + 1 }; anywhere { println(help(1)) } }
class Recursion(val n: Int) { fun down(k: Int): Int = if (k <= 0) n else down(k - 1) }
fun recursion(r: Recursion) = anywhere { println(r.down(3)) }
fun parallelSum(xs: List<Int>): Int = if (xs.size < 2) xs.sum() else parallel({ parallelSum(xs.take(xs.size / 2)) }, { parallelSum(xs.drop(xs.size / 2)) }) { a, b -> a + b }
