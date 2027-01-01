package eb

import korrekt.*

fun b04(p: Boolean, q: Boolean): Boolean { ensures { r: Boolean -> r == !p }; return p.not() }
fun b05(p: Boolean, q: Boolean): Boolean { ensures { r: Boolean -> r == (p != q) }; return p != q }
fun b06F(p: Boolean, q: Boolean): Boolean { ensures { r: Boolean -> r == (p == q) }; return p != q }
fun b07(p: Boolean, q: Boolean): Int { return if (p) 1 else if (q) 2 else 3 }
fun b08(a: Int, b: Int): Boolean { return a.compareTo(b) > 0 }
fun b09(a: Int, l: Long): Boolean { ensures { r: Boolean -> r == (a.toLong() < l) }; return a < l }
fun b10(a: Int, l: Long): Boolean { ensures { r: Boolean -> r == (l <= a) }; return a.compareTo(l) >= 0 }
fun b12(a: Int): Long { ensures { r: Long -> r == a + 1L }; return a + 1L }
fun b13(a: Int, l: Long): Long { requires { l in -1000L..1000L }; ensures { r: Long -> r == a * l }; return a * l }
fun b14F(a: Int, l: Long): Long { ensures { r: Long -> r == a * l }; return a * l }
fun b15(l: Long): Int { requires { l in -5L..5L }; ensures { r: Int -> r.toLong() == l }; return l.toInt() }
fun b16F(l: Long): Int { ensures { r: Int -> r.toLong() == l }; return l.toInt() }
fun b17(a: Int): Int { ensures { r: Int -> r == a }; return +a }
fun b18(a: Int, l: Long): Long { requires { a != 0 }; ensures { r: Long -> r * a <= l || l < 0L }; return l / a }
fun b19F(a: Int, l: Long): Long { requires { a != 0 }; return l / a }
fun b20(a: Int, l: Long): Long { requires { l != 0L }; return a % l }
