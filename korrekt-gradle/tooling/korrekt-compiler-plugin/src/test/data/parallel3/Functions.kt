package bank.core

import korrekt.*

// Functions that two threads would call. Every line with "// !" has to be reported.

data class Rule(val test: (Int) -> Boolean)
data class SafeRule(val test: @Portable (Int) -> Boolean)
class Meter(var ticks: Int, val onTick: (Int) -> Int)

fun plain(f: (Int) -> Int): Int = parallel({ f(1) }, { 2 }) { a, b -> if (a > b) a else b } // ! '@Portable' function
fun value(f: () -> Unit) { parallel(f) { } } // ! 'f' is not known to be '@Portable'
fun inside(r: Rule): Boolean = parallel({ r.test(1) }, { true }) { a, b -> a && b } // ! the function in Rule.test, a part of 'r', is not '@Portable'
fun meter(@Exclusive m: Meter) { parallel({ m.ticks = 1 }, { }) } // ! the function in Meter.onTick, a part of 'm', is not '@Portable'
fun safe(r: SafeRule): Boolean = parallel({ r.test(1) }, { r.test(2) }) { a, b -> a && b }
fun values(f: @Portable () -> Int, g: @Portable () -> Int): Int = parallel(f, g) { a, b -> if (a > b) a else b }
