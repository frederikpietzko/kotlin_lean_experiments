package bank.core
import korrekt.*

fun small(n: Int): Boolean { return 0 <= n && n < 100 }
fun bounded(n: Int): Boolean { ensures { r: Boolean -> r == (0 <= n && n < 100) }; return 0 <= n && n < 100 }
data class Small(val n: Int) { init { require(small(n)) } }
data class Bounded(val n: Int) { init { require(bounded(n)) } }
data class Sum(val a: Int, val b: Int) { init { require(a + b < 10) } }
data class Holder(val s: Small, val t: Bounded?)

fun useSmall(s: Small): Int { ensures { r: Int -> 0 <= r && r < 100 }; return s.n }
fun useSmallBad(s: Small): Int { ensures { r: Int -> r < 99 }; return s.n }
fun mkSmall(n: Int): Small { requires { 0 <= n && n < 50 }; return Small(n) }
fun mkSmallBad(n: Int): Small { return Small(n) }
fun useBounded(s: Bounded): Int { ensures { r: Int -> 0 <= r && r < 100 }; return s.n }
fun mkBounded(n: Int): Bounded { requires { 0 <= n && n < 50 }; return Bounded(n) }
fun mkBoundedBad(n: Int): Bounded { return Bounded(n) }
fun holder(h: Holder): Int { ensures { r: Int -> 0 <= r && r < 100 }; val t = h.t; return if (t == null) h.s.n else t.n }
fun holderBad(h: Holder): Int { ensures { r: Int -> 0 < r }; val t = h.t; return if (t == null) h.s.n else t.n }
fun mkSum(a: Int, b: Int): Sum { requires { 0 <= a && a < 5 && 0 <= b && b < 5 }; return Sum(a, b) }
fun mkSumBad(a: Int, b: Int): Sum { requires { a < 5 && b < 5 }; return Sum(a, b) }
fun useSum(s: Sum): Long { ensures { r: Long -> r < 10L }; return s.a.toLong() + s.b.toLong() }
