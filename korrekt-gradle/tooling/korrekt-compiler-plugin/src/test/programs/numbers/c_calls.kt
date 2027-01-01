package bank.core
import korrekt.*

fun clamp(x: Int, lo: Int = 0, hi: Int = 10): Int { requires { lo <= hi }; ensures { r: Int -> lo <= r && r <= hi }; return if (x < lo) lo else if (x > hi) hi else x }
fun useClamp(x: Int): Int { ensures { r: Int -> 0 <= r && r <= 10 }; return clamp(x) }
fun useClampBad(x: Int): Int { ensures { r: Int -> 0 <= r && r <= 10 }; return clamp(x, 5, 3) }
fun sumTo(n: Int): Int { requires { 0 <= n && n <= 1000 }; ensures { r: Int -> 0 <= r && r <= n * 1000 }; decreases { n }; return if (n == 0) 0 else sumTo(n - 1) + n }
fun sumBadMeasure(n: Int): Int { requires { 0 <= n && n <= 1000 }; ensures { r: Int -> 0 <= r }; decreases { n }; return if (n == 0) 0 else sumBadMeasure(n + 0) }
fun sumUp(n: Int, top: Int): Int { requires { 0 <= n && n <= top && top <= 1000 }; ensures { r: Int -> 0 <= r && r <= top - n }; decreases { top - n }; return if (n == top) 0 else sumUp(n + 1, top) + 1 }
fun evens(n: Int): Boolean { requires { n >= 0 }; decreases { n }; return if (n == 0) true else if (n == 1) false else evens(n - 2) }
fun add2(p: Int, q: Int): Int { requires { 0 <= p && p <= 1000 && 0 <= q && q <= 1000 }; ensures { r: Int -> r == p + q }; return p + q }
fun argsOrder(a: Int): Int { requires { 0 <= a && a < 100 }; ensures { r: Int -> r == a + (a + 1) }; var x = a; return add2(x++, x) }
fun argsOrderBad(a: Int): Int { requires { 0 <= a && a < 100 }; ensures { r: Int -> r == a + a }; var x = a; return add2(x++, x) }
fun Int.double(): Int { requires { 0 <= this && this <= 1000 }; ensures { r: Int -> r == this * 2 }; return this + this }
fun useDouble(x: Int): Int { requires { 0 <= x && x <= 10 }; ensures { r: Int -> r == 4 * x }; return x.double().double() }
fun negMeasure(n: Int): Int { ensures { r: Int -> r == 0 }; decreases { n }; return if (n <= 0) 0 else negMeasure(n - 1) }
fun negMeasureBad(n: Int): Int { ensures { r: Int -> r == 0 }; decreases { n }; return if (n == 0) 0 else negMeasureBad(n - 1) }
