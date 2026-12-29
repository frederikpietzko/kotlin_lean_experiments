package bank.core

import korrekt.*

class Counter(val id: Int, var count: Int) {
    val info: Info = Info(id)
    val double: Boolean get() = count > 5
    @Exclusive fun inc(): Int {
        ensures { r: Int -> count == r && r == (if (old(count) < 1000) old(count) + 1 else old(count)) }
        if (count < 1000) count++
        return count
    }
    @Borrow fun isBig(): Boolean = count > 100
}
data class Info(val id: Int)
data class Rule(val limit: Int, @Trusted val test: (Int) -> Boolean)
/** Its function says that any thread can call it, so a `Guarded` can hold a meter. */
class Meter(var ticks: Int, @Trusted val onTick: @Portable (Int) -> Int)
@Exclusive fun Meter.tick(): Int { if (ticks < 1000) ticks++; return onTick(ticks) }

fun counter(id: Int): Counter = Counter(id, 0)
fun total(@Borrow c: Counter, extra: Int): Int = if (extra in 0..10 && c.count in 0..1000) c.count + extra else 0
@Exclusive fun Counter.reset() { ensures { count == 0 }; count = 0 }
fun countIf(n: Int, @Trusted ok: (Int) -> Boolean): Int = if (ok(n)) 1 else 0
fun logger(k: Int): @Portable (Int) -> Int = { if (it == k) 1 else 0 }
internal fun chained(f: @Portable (Int) -> Int): @Portable (Int) -> Int = { f(it) }
internal fun unmarked(f: (Int) -> Int): @Portable (Int) -> Int = f // ! 'f' is not known to be '@Portable'
internal fun captured(f: (Int) -> Int): @Portable (Int) -> Int = { f(it) } // ! a '@Portable' function cannot use 'f'
internal fun inObject(r: Rule): @Portable (Int) -> Boolean = { r.test(it) } // ! a '@Portable' function cannot use 'r
internal fun toMeter(f: (Int) -> Int): Meter = Meter(0, f) // ! 'f' is not known to be '@Portable'
