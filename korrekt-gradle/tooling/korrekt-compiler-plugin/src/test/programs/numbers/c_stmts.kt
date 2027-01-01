package bank.core
import korrekt.*

fun absOk(x: Int): Int { requires { x > Int.MIN_VALUE }; ensures { r: Int -> r >= 0 && (r == x || r == -x) }; if (x < 0) return -x; return x }
fun absBad(x: Int): Int { ensures { r: Int -> r >= 0 }; if (x < 0) return -x; return x }
fun maxOk(a: Int, b: Int): Int { ensures { r: Int -> r >= a && r >= b && (r == a || r == b) }; return if (a > b) a else b }
fun maxBad(a: Int, b: Int): Int { ensures { r: Int -> r >= a && r >= b }; return if (a > b) b else a }
fun signOk(x: Int): Int { ensures { r: Int -> (x > 0) == (r == 1) }; return when { x > 0 -> 1; x == 0 -> 0; else -> -1 } }
fun varOk(x: Int): Int { requires { 0 <= x && x <= 100 }; ensures { r: Int -> r == 2 * x + 1 }; var y = x; y = y + x; y += 1; return y }
fun varBad(x: Int): Int { requires { 0 <= x && x <= 100 }; ensures { r: Int -> r == 2 * x + 1 }; var y = x; y = y + x; y += 2; return y }
fun reqOk(x: Int): Int { requires { x > 0 }; ensures { r: Int -> r > 0 }; require(x > 0); check(x >= 1); return x }
fun reqBad(x: Int): Int { ensures { r: Int -> r > 0 }; require(x > 0); return x }
fun throwOk(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r == x }; if (x < 0) throw IllegalStateException(); return x }
fun throwBad(x: Int): Int { ensures { r: Int -> r == x }; if (x < 0) throw IllegalStateException(); return x }
fun errorBad(x: Int): Int { ensures { r: Int -> r == x }; if (x < 0) error("neg"); return x }
fun todoBad(x: Int): Int { if (x < 0) TODO(); return x }
fun whenVal(x: Int): Int { ensures { r: Int -> r == (if (x == 1) 10 else if (x == 2) 20 else 0) }; val y = when (x) { 1 -> 10; 2 -> 20; else -> 0 }; return y }
fun whenValBad(x: Int): Int { ensures { r: Int -> r == (if (x == 1) 10 else if (x == 2) 20 else 0) }; val y = when (x) { 1 -> 10; 2 -> 21; else -> 0 }; return y }
fun unitOk(x: Int) { requires { x > 0 }; check(x > 0) }
fun unitBad(x: Int) { check(x > 0) }
fun callsUnit(x: Int): Int { requires { x > 5 }; ensures { r: Int -> r == x }; unitOk(x); return x }
fun callsUnitBad(x: Int): Int { ensures { r: Int -> r == x }; unitOk(x); return x }
fun nested(x: Int, y: Int): Int {
    ensures { r: Int -> (r == 1) == (x > 0 && y > 0) }
    if (x > 0) { if (y > 0) { return 1 } }
    return 0
}
fun early(x: Int): Int {
    requires { x < 1000 }
    ensures { r: Int -> r > x }
    val y = if (x < 0) return 0 else x + 1
    return y
}
