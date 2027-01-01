package g

import korrekt.*

val seven: Int get() { ensures { r: Int -> r == 7 }; return 7 }
val eightF: Int get() { ensures { r: Int -> r == 7 }; return 8 }
fun useSevenF(): Int { ensures { r: Int -> r == 8 }; return seven }
fun useSevenT(): Int { ensures { r: Int -> r == 7 && seven == 7 }; return seven }
fun c0(): Int { return 3 }
fun k0(): Int { ensures { r: Int -> r == 4 }; return 4 }
fun useC0F(): Int { ensures { r: Int -> c0() + k0() == 8 }; return 0 }
fun useC0T(): Int { ensures { r: Int -> c0() + k0() == 7 }; return 0 }
fun unitF() { ensures { 1 == 2 } }
fun unitT(a: Int) { requires { a > 0 }; ensures { a >= 1 } }
fun callUnitF(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; unitT(a); return 2 }
fun callUnitT(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 2 }; unitT(a); return 2 }
fun boolFn(): Boolean { return true }
fun useBoolF(): Int { ensures { r: Int -> !boolFn() }; return 0 }
fun useBoolT(): Int { ensures { r: Int -> boolFn() == true }; return 0 }
fun unitValT(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; val u = unitT(a); return 1 }
val Int.sq: Int get() = this * this
fun extT(a: Int): Int { requires { a < 1000 && a > -1000 }; ensures { r: Int -> r == a * a }; return a.sq }
fun Int.plus1(): Int { return this + 1 }
fun extF(a: Int): Int { requires { a < 1000 }; ensures { r: Int -> r == a }; return a.plus1() }
fun dfl(a: Int, b: Int = 7, c: Long = 9L): Long { return a + b + c }
fun dflF(a: Int): Long { requires { a == 1 }; ensures { r: Long -> r == 16L }; return dfl(a) }
fun dflT(a: Int): Long { requires { a == 1 }; ensures { r: Long -> r == 17L && dfl(a, c = 1L) == 9L && dfl(b = 2, a = 3) == 14L }; return dfl(a) }
fun boolParamF(p: Boolean, q: Boolean): Boolean { ensures { r: Boolean -> r == (p && q) }; return p || q }
fun boolParamT(p: Boolean, q: Boolean): Boolean { ensures { r: Boolean -> r == !(!p && !q) }; return p || q }
fun longParamF(l: Long): Long { requires { l < 100L && l > -100L }; ensures { r: Long -> r == l * 2L + 1L }; return l + l }
fun exprBodyT(a: Int): Boolean = a > 0 || a <= 0
fun useExprF(a: Int): Int { ensures { r: Int -> !exprBodyT(a) }; return 0 }
fun whenMissF(a: Int): Int { ensures { r: Int -> r != 0 }; var r = 0; when { a > 0 -> r = 1; a < 0 -> r = 2 }; return r }
fun whenOverF(a: Int): Int { ensures { r: Int -> a <= 5 || r == 2 }; return when { a > 0 -> 1; a > 5 -> 2; else -> 3 } }
fun whenOverT(a: Int): Int { ensures { r: Int -> a <= 0 || r == 1 }; return when { a > 0 -> 1; a > 5 -> 2; else -> 3 } }
fun midF(a: Int): Int { ensures { r: Int -> r == 2 }; if (a > 0) return 1; return 2 }
fun midT(a: Int): Int { ensures { r: Int -> (a > 0 && r == 1) || (a <= 0 && r == 2) }; if (a > 0) return 1; return 2 }
fun condEffF(a: Int): Int { requires { a < 100 }; ensures { r: Int -> r == a }; var x = a; if (x++ > 100) return 0; return x }
fun shortF(a: Int): Int { ensures { r: Int -> r == 1 }; return if (10 / a > 1 && a != 0) 1 else 1 }
fun shortT(a: Int): Int { ensures { r: Int -> r == 1 }; return if (a != 0 && 10 / a > 1) 1 else 1 }
fun deadAfterF(a: Int): Int { ensures { r: Int -> r == 2 }; return 1; }
fun requireF(a: Int): Int { require(a > 0); return a }
fun requireT(a: Int): Int { requires { a > 0 }; require(a > 0); check(a != 0); return a }
fun errorF(a: Int): Int { if (a > 0) error("no"); return a }
fun errorT(a: Int): Int { requires { a <= 0 }; if (a > 0) error("no"); return a }
fun todoF(a: Int): Int { return if (a > 0) TODO() else a }
