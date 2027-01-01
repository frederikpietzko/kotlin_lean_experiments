package rvl

import korrekt.*

inline fun twice(x: Int, f: (Int) -> Int): Int { return f(f(x)) }
inline fun pick(c: Boolean, f: () -> Int, g: () -> Int): Int { return if (c) f() else g() }
inline fun firstPos(a: Int, b: Int, f: (Int) -> Boolean): Int { if (f(a)) return a; if (f(b)) return b; return 0 }
inline fun apply2(x: Int, y: Int, f: (Int, Int) -> Int): Int { val r = f(x, y); return r + 1 }

fun l01(a: Int, b: Int): Int { return twice(a) { it + b } }
fun l02(a: Int, b: Int): Int { var x = a; val r = twice(b) { x++; it + x }; return r * 10 + x }
fun l03(a: Int, b: Int): Int { return pick(a > b, { a - b }, { b - a }) }
fun l04(a: Int, b: Int): Int { var x = 0; val r = pick(a > 0, { x = 1; a }, { x = 2; b }); return r * 10 + x }
fun l05(a: Int, b: Int): Int { return firstPos(a, b) { it > 0 } }
fun l06(a: Int, b: Int): Int { val r = a.let { if (it > 0) return 100; it + 1 }; return r + b }
fun l07(a: Int, b: Int): Int { val r = run { if (a > b) return@run a; b }; return r * 2 }
fun l08(a: Int, b: Int): Int { var x = a; run { x = x + b }; x.let { x = it * 2 }; return x }
fun l09(a: Int, b: Int): Int { return apply2(a, b) { p, q -> p * q } }
fun l10(a: Int, b: Int): Int { var x = a; return apply2(x++, x) { p, q -> p * 10 + q } + x }
fun l11(a: Int, b: Int): Int { val f = { p: Int -> p * 2 }; val g = { p: Int -> f(p) + 1 }; return g(a) + f(b) }
fun l12(a: Int, b: Int): Int { var s = 0; val add = { n: Int -> s += n }; add(a); add(b); add(s); return s }
fun l13(a: Int, b: Int): Int { return a.also { if (it > 1) return -1 } + b }
fun l14(a: Int, b: Int): Int { return with(a) { this + b } }
fun l15(a: Int, b: Int): Int { val t = a.let { x -> b.let { y -> x - y } }; return t }
fun l16(a: Int, b: Int): Int { return twice(a) { x -> twice(x) { y -> y + b } } }
fun l17(a: Int, b: Int): Int { var x = a; val r = firstPos(x++, x++) { it > b }; return r * 10 + x }
fun l18(a: Int, b: Int): Int { val r = pick(a > 0, { if (b > 0) return 7; a }, { b }); return r + 1 }
fun l19(a: Int, b: Int): Boolean { return a.let { it > 0 } && b.run { this > 0 } }
fun l20(a: Int, b: Int): Int { var x = a; val y = x.let { x = 99; it }; return y * 100 + x }
fun l21(a: Int, b: Int): Int { var x = a; val f = { x += 1; x }; val p = f() + x; val q = x + f(); return p * 100 + q }
fun l22(a: Int, b: Int): Int { val t = a.takeIf { it > 0 } ?: b; return t }
fun l23(a: Int, b: Int): Int { var n = 0; repeat(3) { n += a }; return n + b }
