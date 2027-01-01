package bank.core
import korrekt.*

fun e1(x: Int, y: Int = x + 1): Int { return y }
fun e2(x: Int): Int { var y: Int; y = x; return y }
fun e3(x: Int): Int { val y = x; requires { x > 0 }; return y }
fun e4(x: Double): Double { return x }
fun e5(x: Int): Int { return x.toString().length }
fun e6(x: Int): Int { ensures { r: Long -> r > 0L }; return x }
fun e7(x: Int): Int { decreases { x > 0 }; return x }
fun e8(x: Int): Int { return if (x > 0) e8(x - 1) else 0 }
fun e9(x: Int): Int { decreases { e9(x) }; return if (x > 0) e9(x - 1) else 0 }
fun e11(x: Int): Int { do { } while (x > 0); return x }
fun e13(c: Char): Char { return c }
fun e14(x: Int): Int { return x shl 2 }
fun e15(x: Int): Int { return x and 3 }
fun <T> e16(x: T): T { return x }
suspend fun e17(x: Int): Int { return x }
fun e18(x: Int): Int = x + 1
fun e19(x: Int): Int { ensures { r: Int -> if (x > 0) r > 0 else throw IllegalStateException() }; return x }
fun e20(x: Int): Int { requires { x > 0 }; requires { x < 10 }; decreases { x }; decreases { x + 1 }; return if (x > 1) e20(x - 1) else 0 }
fun e24(x: Any): Int { return x as Int }
fun e27(x: Int): Int { return x.coerceAtLeast(0) }
fun e28(x: Int): Int { return kotlin.math.abs(x) }
fun e29(x: Long): Int { return x.toInt().toShort().toInt() }
fun e31(x: Int): Int { ensures { r: Int -> x.toString() == "a" }; return x }
fun e32(x: Int): Int { val y = 2.5; return x }
fun e33(x: Int): Int { return when (x) { 1 -> 2 else -> x.hashCode() } }
fun e34(x: Int): Boolean { return x.equals(3) }
fun e35(x: Int): Int { requires { x > 0 } ; ensures { r: Int -> r > 0 }; decreases { x }; return x }
fun e36(x: Int): Int { val u = Unit; return x }
fun e37(x: Int): Unit { return Unit }
fun e38(x: Int): Int { ensures { r: Int -> e36(r) == e36(x) }; return x }
