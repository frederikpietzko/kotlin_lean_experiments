package bank.core
import korrekt.*

fun e18(x: Int): Int = x + 1
fun e19(x: Int): Int { ensures { r: Int -> if (x > 0) r > 0 else throw IllegalStateException() }; return x }
fun e19b(x: Int): Int { requires { x > 0 }; ensures { r: Int -> if (x > 0) r > 0 else throw IllegalStateException() }; return x }
fun e35(x: Int): Int { requires { x > 0 } ; ensures { r: Int -> r > 0 }; decreases { x }; return x }
fun e36(x: Int): Int { val u = Unit; return x }
fun e37(x: Int): Unit { return Unit }
fun e38(x: Int): Int { ensures { r: Int -> e36(r) == e36(x) }; return x }
fun u2(x: Int) { val u = e37(x); return u }
fun u3(x: Int): Int { ensures { r: Int -> e37(x) == Unit && r == x }; return x }
fun n1(x: Int): Int { if (x > 0) { return 1 } else { return 2 } }
fun t1(x: Int): Int { TODO() }
fun t2(x: Int): Int { return TODO() }
fun t3(x: Int): Int { error("x") }
fun t4(x: Int): Int { requires { x > 0 }; ensures { r: Int -> r == x }; val y: Int = if (x > 0) x else error("neg"); return y }
fun t4Bad(x: Int): Int { ensures { r: Int -> r == x }; val y: Int = if (x > 0) x else error("neg"); return y }
fun t5(x: Int): Int { requires { x > 0 }; ensures { r: Int -> r == x + 1 }; return 1 + (if (x > 0) x else throw IllegalStateException()) }
fun t6(x: Int, y: Int): Int { requires { x in 0..10 && y in 0..10 }; ensures { r: Int -> r == x + y }; var s = x; run1(); s += y; return s }
fun run1() { }
fun w1(x: Int): Int { ensures { r: Int -> r == (when { x < 0 -> -1; x == 0 -> 0; else -> 1 }) }; return when { x < 0 -> -1; x == 0 -> 0; else -> 1 } }
fun w2(x: Int): Int { ensures { r: Int -> when (r) { 1 -> x > 0; else -> x <= 0 } }; return if (x > 0) 1 else 0 }
fun w3(x: Int): Boolean { ensures { r: Boolean -> r == (x in 1..5) }; return when (x) { 1, 2, 3, 4, 5 -> true; else -> false } }
fun l1(x: Long, y: Long): Long { requires { x in 0L..1000L && y in 1L..1000L }; ensures { r: Long -> r == x / y + x % y }; return x / y + x % y }
fun l2(x: Long): Long { ensures { r: Long -> r == x }; return x + 0 }
fun l3(x: Int): Long { ensures { r: Long -> r == x.toLong() * 2 }; return x * 2L }
fun l4(x: Int): Long { ensures { r: Long -> r == x * 2L + 1 }; return x.toLong() + x + 1 }
fun b1(a: Boolean, b: Boolean, c: Boolean): Boolean { ensures { r: Boolean -> r == (if (a) b else c) }; return a && b || !a && c }
fun b2(a: Boolean): Boolean { ensures { r: Boolean -> r != a }; return !a }
fun b3(a: Boolean, b: Boolean): Boolean { ensures { r: Boolean -> r == (a != b) }; return (a || b) && !(a && b) }
fun b3Bad(a: Boolean, b: Boolean): Boolean { ensures { r: Boolean -> r == (a != b) }; return (a || b) && (a && b) }
