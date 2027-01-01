package bank.core
import korrekt.*

fun addOk(a: Int, b: Int): Int { requires { 0 <= a && a <= 1000 && 0 <= b && b <= 1000 }; ensures { r: Int -> r == a + b }; return a + b }
fun addBad(a: Int, b: Int): Int { ensures { r: Int -> r == a + b }; return a + b }
fun mulLong(a: Int, b: Int): Long { ensures { r: Long -> r == a.toLong() * b.toLong() }; return a.toLong() * b.toLong() }
fun toIntOk(a: Long): Int { requires { 0L <= a && a <= 1000L }; ensures { r: Int -> r.toLong() == a }; return a.toInt() }
fun toIntBad(a: Long): Int { return a.toInt() }
fun negOk(a: Int): Int { requires { a > Int.MIN_VALUE }; ensures { r: Int -> r == -a }; return -a }
fun negBad(a: Int): Int { return -a }
fun incDec(a: Int): Int { requires { 0 <= a && a < 100 }; ensures { r: Int -> r == a + 1 }; var x = a; x++; x++; x--; return x }
fun shortOk(a: Int, b: Int): Boolean { requires { a > Int.MIN_VALUE }; ensures { r: Boolean -> r == (b != 0 && a / b > 1) }; return b != 0 && a / b > 1 }
fun shortBad(a: Int, b: Int): Boolean { requires { a > Int.MIN_VALUE }; return b != 0 || a / b > 1 }
fun orOk(a: Int, b: Int): Boolean { requires { a > Int.MIN_VALUE }; ensures { r: Boolean -> r == (b == 0 || a / b > 1) }; return b == 0 || a / b > 1 }
fun notOk(a: Boolean, b: Boolean): Boolean { ensures { r: Boolean -> r == (!a || !b) }; return !(a && b) }
fun notBad(a: Boolean, b: Boolean): Boolean { ensures { r: Boolean -> r == (!a && !b) }; return !(a && b) }
fun remOk2(a: Int, b: Int): Int { requires { b > 0 }; ensures { r: Int -> r == a % b }; return a % b }
fun longOk(a: Long, b: Long): Long { requires { 0L <= a && a <= 1000000L && 0L <= b && b <= 1000000L }; ensures { r: Long -> r == a * b + 1L }; return a * b + 1 }
fun longBad(a: Long, b: Long): Long { return a * b }
fun cmpLong(a: Int, b: Long): Boolean { ensures { r: Boolean -> r == (a.toLong() < b) }; return a < b }
fun rangeOk(x: Int, a: Int, b: Int): Boolean { ensures { r: Boolean -> r == (a <= x && x <= b) }; return x in a..b }
fun rangeOpen(x: Int, a: Int, b: Int): Boolean { ensures { r: Boolean -> r == (x in a until b) }; return x in a until b }
fun rangeNot(x: Int): Boolean { ensures { r: Boolean -> r == (x < 1 || x > 9) }; return x !in 1..9 }
fun rangeBad(x: Int): Boolean { ensures { r: Boolean -> r == (x < 1 || x > 9) }; return x !in 1 until 9 }
fun snap(a: Int): Int { requires { 0 <= a && a < 100 }; ensures { r: Int -> r == 0 }; var x = a; return x - x++ }
fun snapBad(a: Int): Int { requires { 0 <= a && a < 100 }; ensures { r: Int -> r == -1 }; var x = a; return x - x++ }
fun ordA(a: Int): Int { requires { 0 <= a && a < 100 }; ensures { r: Int -> r == (a + a) * 10 + (a + 1) }; var x = a; val y = x + x++; return y * 10 + x }
fun minMax(): Long { ensures { r: Long -> r == 4294967295L }; return Int.MAX_VALUE.toLong() - Int.MIN_VALUE.toLong() }
fun unaryPlus(a: Int): Int { ensures { r: Int -> r == a }; return +a }
fun boolEq(a: Boolean, b: Boolean): Boolean { ensures { r: Boolean -> r == (a == b) }; return a == b }
fun boolEqBad(a: Boolean, b: Boolean): Boolean { ensures { r: Boolean -> r == (a == b) }; return a != b }
