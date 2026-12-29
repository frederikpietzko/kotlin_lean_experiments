package app

import bank.core.*
import korrekt.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

// Code around a core that keeps to the rules.

class Service(private val name: String) {
    private val counter = Guarded(counter(1))
    private val meter = Guarded(Meter(0) { calls.incrementAndGet(); it })
    private val names = ConcurrentHashMap<Int, String>()
    fun hit(): Int = counter.change { c -> c.inc().also { names[it] = name } }
    fun size(): Int = counter.look { it.count }
    fun state(): Pair<Int, Boolean> = counter.look { it.run { count to isBig() } }
    fun all(): Int = counter.look { c -> if (c.double) total(c, 1) else c.info.id }
    fun text(): String = counter.look { "$it has ${it.count}" }
    fun nested(): Int = counter.change { c -> meter.change { it.tick() } + c.inc() }
    fun set(n: Int) = counter.change { it.count = n }
    companion object { private val calls = AtomicInteger() }
}

/** One thread can do what it likes with its own objects. */
fun local(): Int {
    val c = Counter(1, 0); var d = counter(2)
    c.inc(); d.inc()
    repeat(3) { c.inc(); d = Counter(it, it) }
    listOf(1, 2).forEach { c.count += it }
    val e = if (c.isBig()) c else d
    e.apply { inc() }.also { it.inc() }.let { twice(it) }
    with(e) { inc() }
    return pick(c, null).run { count } + (if (c == d || c === e) 1 else 0)
}
fun twice(c: Counter) { c.inc(); c.inc() }
fun pick(a: Counter?, b: Counter?): Counter = a ?: checkNotNull(b)
fun make(n: Int): Counter { val c = Counter(n, 0); return c }
fun <T> withCounter(f: (Counter) -> T): T = f(Counter(1, 1))
fun uses() = withCounter { it.inc(); it.count }

/** Other threads see what never changes. */
fun contended(c: Counter?, d: Counter): Int {
    val t = thread { println(d.id + d.info.id); if (c != null) println(c.id); println(c?.info?.id) }
    d.inc(); t.join()
    return d.count
}
fun workers(g: Guarded<Counter>) = List(4) { thread { repeat(100) { g.change { it.inc() } } } }.forEach { it.join() }
fun prepared(): Guarded<Counter> = Guarded(Counter(1, 0).apply { inc() }.also { it.reset() })
fun either(b: Boolean) = Guarded(if (b) Counter(1, 0) else counter(2))
fun rule(n: Int): Int { val seen = ArrayList<Int>(); return countIf(n) { seen.add(it) } }
fun ownThread() = thread { val c = Counter(1, 1); c.inc(); val f = { x: Int -> x + 1 }; f(c.count) }
object Global { val counter = Guarded(Counter(0, 0)); val immutable = Info(3) }
sealed interface Message { data class Hit(val info: Info) : Message; data object Stop : Message }
