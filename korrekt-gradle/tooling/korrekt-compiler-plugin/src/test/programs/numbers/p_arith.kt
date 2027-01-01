package bank.core
import korrekt.*

fun helper(p: Int, q: Int): Int { return p * 2 - q }
fun dflt(p: Int, q: Int = 7): Int { return p - q }
fun fact(n: Int): Int { requires { 0 <= n && n <= 10 }; ensures { r: Int -> 1 <= r && r <= 3628800 }; decreases { n }; return if (n == 0) 1 else if (n > 5) 720 else n * fact(n - 1) }
fun Int.twiceExt(): Int { return this * 2 }
fun Int.plusExt(o: Int): Int { return this + o * 100 }
fun noop(p: Int) { check(p == p) }

fun pDiv(a: Int, b: Int): Int { return a / b }
fun pRem(a: Int, b: Int): Int { return a % b }
fun pDivRem(a: Int, b: Int): Int { return (a / b) * b + a % b }
fun pLongDiv(a: Int, b: Int): Long { return a.toLong() / b.toLong() }
fun pLongRem(a: Int, b: Int): Long { return a.toLong() % b.toLong() }
fun pMix(a: Int, b: Int): Long { return a * 3L - b }
fun pNeg(a: Int, b: Int): Int { return -a + -(-b) }
fun pPre(a: Int, b: Int): Int { var x = a; val y = ++x; return y * 10 + x }
fun pPost(a: Int, b: Int): Int { var x = a; val y = x++; return y * 10 + x }
fun pPreDec(a: Int, b: Int): Int { var x = a; val y = --x; return y * 10 + x }
fun pPostDec(a: Int, b: Int): Int { var x = a; val y = x--; return y * 10 + x }
fun pCompound(a: Int, b: Int): Int { var x = a; x += b; x -= 1; x *= 2; return x }
fun pCompoundDiv(a: Int, b: Int): Int { var x = a; x /= b; x %= 3; return x }
fun pCmp(a: Int, b: Int): Boolean { return a < b }
fun pCmp2(a: Int, b: Int): Boolean { return a <= b && b >= 0 || a > 2 }
fun pEq(a: Int, b: Int): Boolean { return a == b }
fun pNe(a: Int, b: Int): Boolean { return a != b }
fun pNot(a: Int, b: Int): Boolean { return !(a < b) }
fun pIf(a: Int, b: Int): Int { return if (a < b) a else b }
fun pWhen(a: Int, b: Int): Int { return when { a < 0 -> -1; a == 0 -> 0; a < b -> 1; else -> 2 } }
fun pWhenSubject(a: Int, b: Int): Int { return when (a) { 0 -> 10; 1 -> 11; b -> 12; else -> 13 } }
fun pWhenIn(a: Int, b: Int): Int { return when (a) { in 0..1 -> 1; in b..5 -> 2; !in -1..2 -> 3; else -> 4 } }
fun pWhenMulti(a: Int, b: Int): Int { return when (a) { 0, 1 -> 1; 2, b -> 2; else -> 3 } }
fun pRange(a: Int, b: Int): Boolean { return a in b..2 }
fun pUntil(a: Int, b: Int): Boolean { return a in 0 until b }
fun pRangeUntilOp(a: Int, b: Int): Boolean { return a in 0..<b }
fun pNotIn(a: Int, b: Int): Boolean { return a !in b..b + 2 }
fun pLongCmp(a: Int, b: Int): Boolean { return a.toLong() * 1000000L > b.toLong() * 999999L }
fun pToInt(a: Int, b: Int): Int { return (a.toLong() * b.toLong()).toInt() }
fun pNested(a: Int, b: Int): Int { return if (if (a > 0) b > 0 else b < 0) 1 else 0 }
fun pEarly(a: Int, b: Int): Int { if (a < 0) return -1; if (b < 0) { return -2 }; return a + b }
fun pVarIf(a: Int, b: Int): Int { var x = 0; if (a > b) x = a else x = b; if (x > 1) { x = x - 1 }; return x }
fun pBlock(a: Int, b: Int): Int { val x = if (a > 0) { val y = a * 2; y + 1 } else { b }; return x }
fun pBoolVar(a: Int, b: Int): Int { var f = a > 0; f = f && b > 0; return if (f) 1 else 0 }
fun pBoolEq(a: Int, b: Int): Boolean { return (a > 0) == (b > 0) }
fun pBoolNe(a: Int, b: Int): Boolean { return (a > 0) != (b > 0) }
fun pAndEffect(a: Int, b: Int): Int { var x = a; val t = x > 0 && x++ > 1; return x * 10 + (if (t) 1 else 0) }
fun pOrEffect(a: Int, b: Int): Int { var x = a; val t = x > 0 || x++ > -2; return x * 10 + (if (t) 1 else 0) }
fun pAndOr(a: Int, b: Int): Int { var x = a; val t = (x++ > 0 || x++ > 0) && (x++ > 2 || b > 0); return x * 10 + (if (t) 1 else 0) }
fun pCall(a: Int, b: Int): Int { return helper(a, b) + helper(b, a) }
fun pCallNested(a: Int, b: Int): Int { return helper(helper(a, b), b) }
fun pRec(a: Int, b: Int): Int { return fact(if (a < 0) 0 else a) }
fun pDefault(a: Int, b: Int): Int { return dflt(a) + dflt(a, b) }
fun pNamed(a: Int, b: Int): Int { return helper(q = a, p = b) }
fun pNamedEffect(a: Int, b: Int): Int { var x = a; return helper(q = x++, p = x) }
fun pExt(a: Int, b: Int): Int { return a.twiceExt() + b.plusExt(a) }
fun pUnit(a: Int, b: Int): Int { noop(a); return b }
fun pMinMax(a: Int, b: Int): Boolean { return a > Int.MIN_VALUE && b < Int.MAX_VALUE }
fun pLongLit(a: Int, b: Int): Long { return 5000000000L + a }
fun pSwap(a: Int, b: Int): Int { var x = a; var y = b; val t = x; x = y; y = t; return x * 10 + y }
fun pWhenElseThrow(a: Int, b: Int): Int { return when { a > b -> 1; a <= b -> 2; else -> throw IllegalStateException() } }
fun pThrow(a: Int, b: Int): Int { if (a == 2 && b == 2) throw IllegalStateException(); return 1 }
fun pError(a: Int, b: Int): Int { return if (a > 100) error("no") else b }
fun pRequire(a: Int, b: Int): Int { require(a != 1); return a }
fun pCompareTo(a: Int, b: Int): Boolean { return a.compareTo(b) < 0 }
fun pMethods(a: Int, b: Int): Int { return a.plus(b).times(2).minus(a.unaryMinus()).inc().dec() }
fun pDivNeg(a: Int, b: Int): Int { return (a - 4) / (b - 9) + (a - 4) % (b - 9) }
fun pLongToInt(a: Int, b: Int): Int { val x: Long = a.toLong() + b; return x.toInt() }
fun pIfStmtValue(a: Int, b: Int): Int { var r = 0; if (a > 0) { r = 1; if (b > 0) r = 2 } else if (b > 0) { r = 3 } else r = 4; return r }
fun pValInBranch(a: Int, b: Int): Int { if (a > b) { val d = a - b; return d * d }; val d = b - a; return d + 1 }
fun pWhenStmt(a: Int, b: Int): Int { var r = 0; when { a > 0 -> r = 1; b > 0 -> r = 2 }; when (a) { 5 -> r += 10; else -> {} }; return r }
fun pUnaryPlus(a: Int, b: Int): Int { return +a - +b }
fun pIncInArg(a: Int, b: Int): Int { var x = a; var y = b; val r = helper(++x, y--); return r * 100 + x * 10 + y }
fun pTwoVars(a: Int, b: Int): Int { var x = a; var y = x; x = x + 1; y = y + x; return y * 10 + x }
fun pBoolRet(a: Int, b: Int): Boolean { val t = a > 0; if (t) return b > 0; return !t && b < 0 }
