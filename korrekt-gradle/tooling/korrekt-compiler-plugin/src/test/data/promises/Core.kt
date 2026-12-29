package bank.core

import korrekt.*

// What a function from unverified code throws must not look like an ordinary exception: the object may be half changed.

class Meter(var ticks: Int, @Trusted val onTick: @Portable (Int) -> Int) { var last: Int = 0; internal set }
@Exclusive fun Meter.tick(): Int {
    ensures { r: Int -> r == last && last == onTick(ticks) }
    if (ticks < 1000) ticks++ // half changed: `last` is still the old one
    last = onTick(ticks)
    return last
}
fun ask(n: Int, @Trusted f: (Int) -> Int): Int = f(n)
fun askLater(@Trusted f: (Int) -> Int): (Int) -> Int = { f(it) }
internal inline fun twice(f: (Int) -> Int): Int = f(f(1))
fun inPlace(n: Int): Int { ensures { r: Int -> r == (if (n == 1) 1 else n / 2) }; return twice { if (it == 1) n else it / 2 } }
fun both(@Trusted f: @Portable () -> Int, @Trusted g: @Portable () -> Int): Int = parallel(f, g) { a, b -> if (a > b) a else b }
