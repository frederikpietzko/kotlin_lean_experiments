package g

import korrekt.*

val seven: Int get() { ensures { r: Int -> r == 7 }; return 7 }
fun useSevenT(): Int { ensures { r: Int -> r == 7 && seven == 7 }; return seven }
fun c0(): Int { return 3 }
fun k0(): Int { ensures { r: Int -> r == 4 }; return 4 }
fun useC0T(): Int { ensures { r: Int -> c0() + k0() == 7 }; return 0 }
fun unitT(a: Int) { requires { a > 0 }; ensures { a >= 1 } }
fun callUnitT(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 2 }; unitT(a); return 2 }
fun boolFn(): Boolean { return true }
fun useBoolT(): Int { ensures { r: Int -> boolFn() == true }; return 0 }
fun unitValT(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; val u = unitT(a); return 1 }
fun extT(a: Int): Int { requires { a < 1000 && a > -1000 }; ensures { r: Int -> r == a * a }; return a.sq }
fun dflT(a: Int): Long { requires { a == 1 }; ensures { r: Long -> r == 17L && dfl(a, c = 1L) == 9L && dfl(b = 2, a = 3) == 14L }; return dfl(a) }
fun boolParamT(p: Boolean, q: Boolean): Boolean { ensures { r: Boolean -> r == !(!p && !q) }; return p || q }
fun exprBodyT(a: Int): Boolean = a > 0 || a <= 0
fun whenOverT(a: Int): Int { ensures { r: Int -> a <= 0 || r == 1 }; return when { a > 0 -> 1; a > 5 -> 2; else -> 3 } }
fun midT(a: Int): Int { ensures { r: Int -> (a > 0 && r == 1) || (a <= 0 && r == 2) }; if (a > 0) return 1; return 2 }
fun shortT(a: Int): Int { ensures { r: Int -> r == 1 }; return if (a != 0 && 10 / a > 1) 1 else 1 }
fun requireT(a: Int): Int { requires { a > 0 }; require(a > 0); check(a != 0); return a }
fun errorT(a: Int): Int { requires { a <= 0 }; if (a > 0) error("no"); return a }
val Int.sq: Int get() { requires { this < 1000 && this > -1000 }; return this * this }
fun dfl(a: Int, b: Int = 7, c: Long = 9L): Long { requires { a < 1000 && a > -1000 && b < 1000 && b > -1000 && c < 1000L && c > -1000L }; return a + b + c }
