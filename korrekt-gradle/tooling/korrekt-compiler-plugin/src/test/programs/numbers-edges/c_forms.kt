package cf

import korrekt.*

fun half(x: Int): Int { requires { x % 2 == 0 }; ensures { r: Int -> r + r == x }; return x / 2 }

fun rangeF(a: Int): Int { ensures { r: Int -> a in 1..10 }; return 0 }
fun rangeEmptyT(a: Int): Int { ensures { r: Int -> a !in 1..0 }; return 0 }
fun rangeEmptyF(a: Int): Int { ensures { r: Int -> a in 1..0 || a > 5 }; return 0 }
fun rangePartF(a: Int): Int { ensures { r: Int -> a !in 20..(10 / a) }; return 0 }
fun rangePartT(a: Int): Int { requires { a != 0 }; ensures { r: Int -> a !in 20..(10 / a) }; return 0 }
fun rangeUntilF(a: Int): Int { requires { a >= 0 }; ensures { r: Int -> a in 0 until a }; return 0 }
fun rangeUntilT(a: Int): Int { requires { a >= 0 }; ensures { r: Int -> a in 0..a && a !in 0 until a && a !in 0..<a }; return 0 }
fun rangeLongF(a: Int, l: Long): Int { requires { l == 4294967297L }; ensures { r: Int -> l in 1..10 }; return 0 }
fun rangeMixT(a: Int, l: Long): Int { requires { l == 5L }; ensures { r: Int -> l in 1..10 && a.toLong() + l == l + a }; return 0 }
fun whenClauseF(a: Int): Int { ensures { r: Int -> when { a > 0 -> r == 1; a < 0 -> r == 2; else -> r == 3 } }; return if (a > 0) 1 else if (a < 0) 2 else 4 }
fun whenClauseT(a: Int): Int { ensures { r: Int -> when { a > 0 -> r == 1; a < 0 -> r == 2; else -> r == 3 } }; return if (a > 0) 1 else if (a < 0) 2 else 3 }
fun whenSubjF(a: Int): Int { ensures { r: Int -> when (a) { 1 -> true; 2 -> false; else -> true } }; return 0 }
fun whenSubjT(a: Int): Int { requires { a != 2 }; ensures { r: Int -> when (a) { 1 -> true; 2 -> false; else -> true } }; return 0 }
fun ifNumF(a: Int): Int { requires { a >= 0 }; ensures { r: Int -> (if (a > 0) 1 else 10 / a) > 0 }; return 0 }
fun ifNumT(a: Int): Int { requires { a > 0 }; ensures { r: Int -> (if (a > 0) 1 else 10 / a) > 0 }; return 0 }
fun toIntF(l: Long): Int { requires { l == 4294967301L }; ensures { r: Int -> l.toInt().toLong() == l }; return 0 }
fun toIntNegF(l: Long): Int { requires { l == 4294967301L }; ensures { r: Int -> !(l.toInt() == 5) }; return 0 }
fun toIntT(l: Long): Int { requires { l == 77L }; ensures { r: Int -> l.toInt() == 77 }; return 0 }
fun unlimitedT(a: Int): Int { ensures { r: Int -> a + 1 > a && a.toLong() * a.toLong() >= 0L }; return 0 }
fun nestedIfF(a: Int, b: Int): Int { ensures { r: Int -> if (a > 0) (if (b > 0) r == 1 else r == 2) else r == 3 }; return if (a > 0) (if (b >= 0) 1 else 2) else 3 }
fun eqBoolF(a: Int, b: Int): Boolean { ensures { r: Boolean -> r == (a > b) }; return a >= b }
fun eqBoolT(a: Int, b: Int): Boolean { ensures { r: Boolean -> r == !(a < b) && (r != (a < b)) }; return a >= b }
fun implF(a: Int): Int { ensures { r: Int -> !(a > 0) || 10 / (a - 1) >= 0 }; return 0 }
fun implT(a: Int): Int { ensures { r: Int -> !(a > 1) || 10 / (a - 1) >= 0 }; return 0 }
fun andOrderF(a: Int): Int { ensures { r: Int -> (10 / a >= 0 || a < 0) && a != 0 }; return 0 }
fun xorF(p: Boolean, q: Boolean): Boolean { ensures { r: Boolean -> r == (p != q) }; return p == q }
fun letClauseF(a: Int): Int { ensures { r: Int -> a.let { it > 0 } }; return 0 }
fun letClauseT(a: Int): Int { requires { a > 0 }; ensures { r: Int -> a.let { it > 0 } && run { a >= 1 } }; return 0 }
fun resultUnusedF(a: Int): Int { ensures { r: Int -> half(r) == 0 }; return a }
fun callArgPartF(a: Int): Int { ensures { r: Int -> half(2 * (10 / a)) == 10 / a }; return 0 }
fun callArgPartT(a: Int): Int { requires { a != 0 }; ensures { r: Int -> half(2 * (10 / a)) == 10 / a }; return 0 }
