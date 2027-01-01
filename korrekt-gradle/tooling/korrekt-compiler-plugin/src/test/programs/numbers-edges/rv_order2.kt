package rvp

import korrekt.*

fun quo(x: Int, y: Int): Int { return x / y }
fun pick(c: Boolean, x: Int, y: Int): Int { return if (c) x else y }

fun q01(a: Int, b: Int): Int { var x = a; return b / x++ + x }
fun q02(a: Int, b: Int): Int { var x = a; return b / ++x + x }
fun q03(a: Int, b: Int): Int { var x = a; return x++ / x }
fun q04(a: Int, b: Int): Int { var x = a; return x / x++ }
fun q05(a: Int, b: Int): Int { var x = a; return x % ++x + b % x }
fun q06(a: Int, b: Int): Int { var x = a; x /= x-- - 1; return x }
fun q07(a: Int, b: Int): Int { var x = a; x %= ++x; return x + b }
fun q08(a: Int, b: Int): Int { var x = a; x *= x++ + b; return x }
fun q09(a: Int, b: Int): Int { var x = a; return quo(x++, x) }
fun q10(a: Int, b: Int): Int { var x = a; return quo(b, x--) + quo(b, x) }
fun q11(a: Int, b: Int): Int { var x = a; return pick(x++ > 0, x++, x) }
fun q12(a: Int, b: Int): Int { var x = a; return pick(b / x++ > 0, x, -x) }
fun q13(a: Int, b: Int): Int { var x = a; if (b / x++ > 0 && b / x > 0) return x; return -x }
fun q14(a: Int, b: Int): Int { var x = a; if (x++ != 0 || b / (x - 1) > 0) return x; return -x }
fun q15(a: Int, b: Int): Int { var x = a; require(x++ > 0); return x }
fun q16(a: Int, b: Int): Int { var x = a; check(x-- != 0 && b / (x + 1) < 5); return x }
fun q17(a: Int, b: Int): Boolean { var x = a; return x++ <= x-- && x >= --x }
fun q18(a: Int, b: Int): Boolean { var x = a; return (x++ != x) == (b / x != 0) }
fun q19(a: Int, b: Int): Int { var x = a; val y = b / x; x = 0; return y + x }
fun q20(a: Int, b: Int): Int { var x = a; val t = if (x++ > 0) b / x else b % x; return t * 10 + x }
fun q21(a: Int, b: Int): Int { var x = a; var y = b; x = y++ / x; y = x-- % y; return x * 10 + y }
fun q22(a: Int, b: Int): Long { var x = a; return (x++).toLong() / x.toLong() + (b.toLong() % ++x) }
fun q23(a: Int, b: Int): Int { var x = a; return (-x++) / (-x) }
fun q24(a: Int, b: Int): Int { var x = a; return when { b / x++ > 1 -> x; b / x++ > 0 -> x * 2; else -> x * 3 } }
fun q25(a: Int, b: Int): Int { var x = a; if (x == 0) return -1; val q = b / x; x = 0; return q }
fun q26(a: Int, b: Int): Int { var x = a; var n = 0; if (x > 0 && b / x > 0) n++; if (x++ < 0 || b / x == 0) n += 10; return n * 10 + x }
