package bank.core
import korrekt.*

fun h3(p: Int, q: Int, r: Int): Int { return p * 100 + q * 10 + r }
fun bump(p: Int): Int { return p + 1 }
fun noop2() { }
fun lng(p: Long, q: Int): Long { return p * 2 - q }

fun qWhenBool(a: Int, b: Int): Int { val t = a > b; return when (t) { true -> 1; false -> 2 } }
fun qNestedCalls(a: Int, b: Int): Int { return h3(h3(a, b, a), h3(b, a, b), 1) }
fun qCallInCond(a: Int, b: Int): Int { return if (h3(a, b, 0) > h3(b, a, 0)) 1 else 0 }
fun qCallAndOr(a: Int, b: Int): Int { var x = a; return if (x > 0 && bump(x++) > 2 || bump(x) < 0) x else -x }
fun qLongMix(a: Int, b: Int): Long { val x = a.toLong(); var y = x * 4000000000L; y -= b; return y / 3 }
fun qCmpChain(a: Int, b: Int): Boolean { return a < b == (b > a) }
fun qIfElseIf(a: Int, b: Int): Int { if (a > b) return 1 else if (a == b) return 0 else return -1 }
fun qUnitIf(a: Int, b: Int): Int { var x = 0; if (a > 0) x = 1 else noop2(); return x }
fun qDeepVal(a: Int, b: Int): Int { val p = a + 1; val q = p + b; val r = q * p; return r - q }
fun qRemNeg(a: Int, b: Int): Int { return (a * 7 - 3) % 5 + (b * 3) % 4 }
fun qDivNeg(a: Int, b: Int): Int { return (a * 7 - 3) / 5 + (-b) / 2 }
fun qMinInt(a: Int, b: Int): Long { return Int.MIN_VALUE.toLong() - a + Long.MAX_VALUE / 2 + b }
fun qWhenNoElseStmt(a: Int, b: Int): Int { var r = 7; when (a) { 1 -> r = 1; 2 -> r = 2 }; return r }
fun qShadow(a: Int, b: Int): Int { val x = a; if (b > 0) { val x = b; return x * 2 }; return x }
fun qAliasVar(a: Int, b: Int): Int { var x = a; val y = x; x = x + b; return y * 10 + x }
fun qAliasVal(a: Int, b: Int): Int { val x = a; val y = x; return y + b }
fun qParamAlias(a: Int, b: Int): Int { val y = a; var z = y; z = z + 1; return y * 10 + z }
fun qPostInCond(a: Int, b: Int): Int { var x = a; if (x++ > 0) x += 10; return x }
fun qPreInCall(a: Int, b: Int): Int { var x = a; val r = h3(++x, x++, x); return r * 10 + x }
fun qEqBool(a: Int, b: Int): Boolean { val p = a > 0; val q = b > 0; return p == q || p != q && a == b }
fun qNotNot(a: Int, b: Int): Boolean { return !!(a > b) }
fun qTernaryChain(a: Int, b: Int): Int { return if (a > 0) if (b > 0) 1 else 2 else if (b > 0) 3 else 4 }
fun qUnaryMinusLong(a: Int, b: Int): Long { return -(a.toLong()) * -(b.toLong()) }
fun qIncLong(a: Int, b: Int): Long { var x = a.toLong(); x++; ++x; x--; return x }
fun qReturnInBlockValue(a: Int, b: Int): Int { val x = if (a > 0) a else { if (b > 0) return 99; b }; return x }
fun qThrowValue(a: Int, b: Int): Int { val x = if (a == b) throw IllegalStateException() else a - b; return x }
fun qRequireMid(a: Int, b: Int): Int { val x = a + b; require(x != 4); return x }
fun qCheckVal(a: Int, b: Int): Int { check(a < 100); return b }
fun qLongCall(a: Int, b: Int): Long { return lng(a.toLong(), b) + lng(5000000000L, a) }
fun qBoolArgs(a: Int, b: Int): Int { return pick(a > b, a, b) + pick(a == 0 || b == 0, 100, 200) }
fun pick(c: Boolean, p: Int, q: Int): Int { return if (c) p else q }
fun qVarBool(a: Int, b: Int): Boolean { var t = false; if (a > 0) t = !t; if (b > 0) t = !t; return t }
fun qWhenRange(a: Int, b: Int): Int { return when { a in 0..2 && b !in 0..2 -> 1; a in -3 until 0 -> 2; else -> 3 } }
fun qSubjectVal(a: Int, b: Int): Int { return when (val s = a + b) { 0 -> 100; 1, 2 -> 200 + s; else -> s } }
fun qSubjectEffect(a: Int, b: Int): Int { var x = a; val r = when (x++) { 0 -> x; 1 -> x * 10; else -> -x }; return r * 100 + x }
fun qIfNoElse(a: Int, b: Int): Int { var x = a; if (b > 1) { x = x * 2; if (x > 4) x = 4 }; return x }
fun qLongCmpInt(a: Int, b: Int): Boolean { return a.toLong() > b }
fun qMulOrder(a: Int, b: Int): Int { var x = a; return (x++ * 2) - (x * 3) + (++x * 5) }
fun qAssignFromIf(a: Int, b: Int): Int { var x = 0; x = if (a > b) { x + a } else { x - b }; x = x + (if (x > 0) 1 else -1); return x }
