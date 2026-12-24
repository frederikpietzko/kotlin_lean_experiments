package bank.core
import korrekt.*

data class Range(val low: Int, val high: Int) { init { require(low <= high) } }
/** The check itself wraps around on the JVM for large values, so it must not be believed. */
data class Sum(val a: Int, val b: Int) { init { require(a + b >= 0) } }

fun flipped(r: Range): Range = Range(r.high, r.low)
fun copied(r: Range, x: Int): Range = r.copy(low = x)
fun fine(r: Range): Range = r
