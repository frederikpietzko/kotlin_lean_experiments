package rvb

import korrekt.*

fun b01(a: Int, b: Int): Int { if (a > 0) return 1; if (b > 0) return 2; return 3 }
fun b02(a: Int, b: Int): Int { if (!(a > 0)) { if (b > 0) return 2 } else return 1; return 3 }
fun b03(a: Int, b: Int): Int { return when { a > 0 -> 1; a > -2 -> 2; b > 0 -> 3; else -> 4 } }
fun b04(a: Int, b: Int): Int { var r = 0; when { a > 0 -> r = 1; b > 0 -> r = 2 }; return r }
fun b05(a: Int, b: Int): Int { return when (a) { 0, 1 -> 10; 2 -> 20; b -> 30; else -> 40 } }
fun b06(a: Int, b: Int): Int { return when (a) { in 0..1 -> 10; in b..5 -> 20; else -> 40 } }
fun b07(a: Int, b: Int): Int { return when (a) { !in 0..b -> 10; else -> 40 } }
fun b08(a: Int, b: Int): Int { return if (b != 0 && a / b > 0) 1 else 0 }
fun b09(a: Int, b: Int): Int { return if (b == 0 || a % b == 0) 1 else 0 }
fun b10(a: Int, b: Int): Int { return if (!(b == 0) && !(a / b <= 0)) 1 else 0 }
fun b11(a: Int, b: Int): Boolean { return b != 0 && (a / b > 0 || a % b < 0) }
fun b12(a: Int, b: Int): Int { val y = if (a > 0) { if (b > 0) return 7; a } else b; return y + 1 }
fun b13(a: Int, b: Int): Int { val y = a + (if (b > 0) return 5 else 3); return y }
fun b14(a: Int, b: Int): Int { var r = 0; if (a > 0) { r = 1; if (b > 0) { r = 2; return r + 10 }; r += 5 } else { r = 3 }; return r }
fun b15(a: Int, b: Int): Int { return if (a > 0) if (b > 0) 1 else 2 else if (b > 0) 3 else 4 }
fun b16(a: Int, b: Int): Int { val t = a > 0; val u = b > 0; return if (t == u) 1 else if (t != u && t) 2 else 3 }
fun b17(a: Int, b: Int): Boolean { val t = a > 0; return !t && (b > 0) == t || a == b }
fun b18(a: Int, b: Int): Int { return when (a > 0) { true -> 1; false -> 2 } }
fun b19(a: Int, b: Int): Int { val t = when { a > 0 -> b; else -> return -1 }; return t * 2 }
fun b20(a: Int, b: Int): Int { var x = a; if (b > 0) x = 10 else if (b < 0) return x; x = x + 1; return x }
fun b21(a: Int, b: Int): Int { return if ((a > 0) == (b > 0)) 1 else 0 }
fun b22(a: Int, b: Int): Long { val l = a.toLong() * b; return if (l > 2L) l - 1 else l + a }
fun b23(a: Int, b: Int): Int { return (a.toLong() + b.toLong()).toInt() }
fun b24(a: Int, b: Int): Long { return if (b != 0) a / b.toLong() else a.toLong() % 3L }
fun b25(a: Int, b: Int): Int { if (a > 0) { if (b > 0) { return 1 } } else { return 2 }; return 3 }
fun b26(a: Int, b: Int): Int { var x = 0; if (a > 0 && b > 0) x = 1 else if (a > 0 || b > 0) x = 2; return x }
fun b27(a: Int, b: Int): Int { require(a != 5); check(b != 5); return a + b }
fun b28(a: Int, b: Int): Int { val y = run { val t = a + 1; t * b }; return y }
fun b29(a: Int, b: Int): Int { return a.let { it + b } }
fun b30(a: Int, b: Int): Int { val f = { x: Int -> x + b }; return f(a) }
fun b31(a: Int, b: Int): Int { if (a == 2) throw IllegalStateException(); return a / (b - 1) }
fun b32(a: Int, b: Int): Int { val q = a / b; val r = a % b; return q * b + r - a }
fun b33(a: Int, b: Int): Int { var x = a; if (b > 0) { x = x / b; if (x > 1) return x }; x = x + b; return if (x < 0) -x else x }
fun b34(a: Int, b: Int): Boolean { if (a > b) return true; if (a == b) return false; return a + 1 == b || b % 2 == 0 }
fun b35(a: Int, b: Int): Int { val t = if (a > 0) 10 / a else 0; val u = if (b < 0) 10 / (b + 1) else 1; return t + u }
fun b36(a: Int, b: Int): Int { var x = a; var y = b; if (x > 0) { y = y + x; if (y > 3) { x = 0 } else { return y } }; if (y < 0) { x = x - y }; return x * 10 + y }
