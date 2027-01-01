package rvm

import korrekt.*

inline fun firstOr(a: Int, b: Int, d: Int, f: (Int) -> Boolean): Int { if (f(a)) return a; val t = b + 1; if (f(t)) return t; return d }
inline fun fold3(a: Int, b: Int, c: Int, f: (Int, Int) -> Int): Int { var acc = a; acc = f(acc, b); acc = f(acc, c); return acc }
inline fun guard(c: Boolean, f: () -> Int): Int { if (!c) return -1; val r = f(); return if (r > 3) 3 else r }
inline fun both(f: () -> Int, g: () -> Int): Int { val x = f(); val y = g(); return x * 10 + y }
inline fun <T> id(x: T): T { return x }
inline fun pickLate(a: Int, f: (Int) -> Int): Int { val r = when { a > 1 -> return f(a); a == 1 -> f(5); else -> 0 }; return r + 100 }

fun m01(a: Int, b: Int): Int { return firstOr(a, b, 9) { it > 1 } }
fun m02(a: Int, b: Int): Int { var n = 0; val r = firstOr(a, b, 9) { n++; it > 1 }; return r * 10 + n }
fun m03(a: Int, b: Int): Int { return fold3(a, b, 2) { x, y -> x * 2 - y } }
fun m04(a: Int, b: Int): Int { return fold3(a, b, 2) { x, y -> if (y == 2) return 77; x + y } }
fun m05(a: Int, b: Int): Int { return guard(a > 0) { b } + guard(b > 0) { a } }
fun m06(a: Int, b: Int): Int { var x = a; val r = both({ x++; x }, { x *= 2; x }); return r * 100 + x }
fun m07(a: Int, b: Int): Int { val r = both({ if (a > 1) return 5; a }, { if (b > 1) return 6; b }); return r }
fun m08(a: Int, b: Int): Int { return id(a) + id(b > 0).let { if (it) 1 else 0 } }
fun m09(a: Int, b: Int): Int { return pickLate(a) { it * b } }
fun m10(a: Int, b: Int): Int { val x = run { val y = run { if (a > 0) return@run b; a }; if (y > 1) return@run y * 2; y - 1 }; return x }
fun m11(a: Int, b: Int): Int { var s = 0; a.let { p -> b.let { q -> if (p > q) { s = p; return s + 50 }; s = q } }; return s }
fun m12(a: Int, b: Int): Int { val t = a.let { if (it > 1) { if (b > 1) return 1; 2 } else 3 }; return t * 10 }
fun m13(a: Int, b: Int): Int { val f = { p: Int -> if (p > 1) p * 2 else p }; return f(a) + f(b) + f(f(a)) }
fun m14(a: Int, b: Int): Int { var k = 0; val bump = { k += 1 }; if (a > 0) bump(); if (b > 0) { bump(); bump() }; return k }
fun m15(a: Int, b: Int): Int { val r = guard(a > 0) { guard(b > 0) { a + b } }; return r }
fun m16(a: Int, b: Int): Int { return a.run { if (this > 2) return@run 0; this + b }.also { if (it == 4) return 44 } }
fun m17(a: Int, b: Int): Boolean { return firstOr(a, b, 0) { it == 2 } == 2 || guard(a < b) { 7 } == 3 }
fun m18(a: Int, b: Int): Int { var x = a; val y = firstOr(x++, x++, x) { it > b }; return y * 100 + x }
