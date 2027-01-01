package b

import korrekt.*

fun remMinF(a: Int, b: Int): Int { requires { b != 0 }; ensures { r: Int -> a >= -2147483647 || b != -1 }; return a % b }
fun remOkT(a: Int, b: Int): Int { requires { a >= 0 && b > 0 }; ensures { r: Int -> 0 <= r && r < b }; return a % b }
fun remSignT(a: Int, b: Int): Int { requires { b != 0 }; ensures { r: Int -> (a >= 0 || r <= 0) && (a <= 0 || r >= 0) }; return a % b }
fun remMinValT(b: Int): Int { requires { b == -1 }; ensures { r: Int -> r == 0 }; return Int.MIN_VALUE % b }
fun divMinF(a: Int, b: Int): Int { requires { b != 0 }; return a / b }
fun divOkT(a: Int, b: Int): Int { requires { b != 0 && (a != Int.MIN_VALUE || b != -1) }; ensures { r: Int -> r * b + a % b == a }; return a / b }
fun negMinF(a: Int): Int { return -a }
fun negOkT(a: Int): Int { requires { a != Int.MIN_VALUE }; ensures { r: Int -> r + a == 0 }; return -a }
fun absF(a: Int): Int { ensures { r: Int -> r >= 0 }; return if (a < 0) -a else a }
fun absT(a: Int): Int { requires { a > Int.MIN_VALUE }; ensures { r: Int -> r >= 0 }; return if (a < 0) -a else a }
fun longDivMinF(a: Long, b: Long): Long { requires { b != 0L }; return a / b }
fun longRemMinF(a: Long, b: Long): Long { requires { b != 0L }; ensures { r: Long -> a > Long.MIN_VALUE || b != -1L }; return a % b }
fun longNegMinF(a: Long): Long { return -a }
fun mixDivT(a: Int): Long { ensures { r: Long -> r + a == 0L }; return a / -1L }
fun mixDiv2F(a: Long): Long { return a / -1 }
fun mixRemT(a: Long, b: Int): Long { requires { b != 0 }; ensures { r: Long -> r > -2147483649L && r < 2147483648L }; return a % b }
fun toIntF(a: Long): Int { return a.toInt() }
fun toIntT(a: Long): Int { requires { a >= -2147483648L && a <= 2147483647L }; ensures { r: Int -> r.toLong() == a }; return a.toInt() }
fun prodLongT(a: Int, b: Int): Long { ensures { r: Long -> r == a.toLong() * b.toLong() }; return a.toLong() * b }
fun prodIntF(a: Int, b: Int): Int { return a * b }
fun prodEdgeT(a: Int): Int { requires { a >= -46340 && a <= 46340 }; return a * a }
fun prodEdgeF(a: Int): Int { requires { a >= -46341 && a <= 46341 }; return a * a }
fun incMaxF(a: Int): Int { var x = a; x++; return x }
fun decMinF(a: Long): Long { var x = a; x--; return x }
fun compoundF(a: Int, b: Int): Int { var x = a; x -= b; return x }
fun compoundDivF(a: Int, b: Int): Int { var x = a; x /= b; return x }
fun unaryPlusT(a: Int): Int { ensures { r: Int -> r == a }; return +a }
fun minLitT(): Int { ensures { r: Int -> r == -2147483648 }; return Int.MIN_VALUE }
fun minLit2T(): Long { ensures { r: Long -> r + 1L == -9223372036854775807L }; return Long.MIN_VALUE }
fun bigLitT(): Long { ensures { r: Long -> r == 2147483648L }; return Int.MAX_VALUE + 1L }
fun longMinDivIntF(b: Int): Long { requires { b != 0 }; return Long.MIN_VALUE / b }
fun intDivLongMinT(a: Int): Long { ensures { r: Long -> r == 0L }; return a / Long.MIN_VALUE }
fun subLongIntF(a: Long, b: Int): Long { return a - b }
fun subIntLongF(a: Int, b: Long): Long { return a - b }
fun timesMixF(a: Int, b: Long): Long { return a * b }
fun cmpMixT(a: Int, b: Long): Boolean { ensures { r: Boolean -> r == (a.toLong() < b) }; return a < b }
fun eqLongT(a: Long, b: Long): Boolean { ensures { r: Boolean -> r == (a - b == 0L) }; return a == b }
