package rvo

import korrekt.*

fun sub(x: Int, y: Int): Int { return x - y }
fun three(x: Int, y: Int, z: Int): Int { return x * 100 + y * 10 + z }
fun dflt(x: Int, y: Int = 7): Int { return x * 10 + y }

fun o01(a: Int, b: Int): Int { var x = a; return x - x++ }
fun o02(a: Int, b: Int): Int { var x = a; return x++ - x }
fun o03(a: Int, b: Int): Int { var x = a; return ++x - x++ }
fun o04(a: Int, b: Int): Int { var x = a; return x++ + x++ * 2 }
fun o05(a: Int, b: Int): Int { var x = a; x += x++; return x }
fun o06(a: Int, b: Int): Int { var x = a; x = x++ + x; return x }
fun o07(a: Int, b: Int): Int { var x = a; x = x++; return x }
fun o08(a: Int, b: Int): Int { var x = a; x = ++x + x++; return x * 10 + b }
fun o09(a: Int, b: Int): Boolean { var x = a; return x++ < x }
fun o10(a: Int, b: Int): Boolean { var x = a; return x < x++ }
fun o11(a: Int, b: Int): Boolean { var x = a; return x == x++ }
fun o12(a: Int, b: Int): Boolean { var x = a; return x++ == x }
fun o13(a: Int, b: Int): Int { var x = a; return sub(x, x++) }
fun o14(a: Int, b: Int): Int { var x = a; return sub(x++, x) }
fun o15(a: Int, b: Int): Int { var x = a; return sub(y = x++, x = x) }
fun o16(a: Int, b: Int): Int { var x = a; return three(z = x++, y = x++, x = x) }
fun o17(a: Int, b: Int): Int { var x = a; return three(x, x++, x) }
fun o18(a: Int, b: Int): Int { var x = a; return dflt(x++) + x }
fun o19(a: Int, b: Int): Int { var x = a; val y = x; x = x + 1; return y * 10 + x }
fun o20(a: Int, b: Int): Int { var x = a; val y = if (b > 0) x else 0; x++; return y * 10 + x }
fun o21(a: Int, b: Int): Int { var x = a; return if (x++ > b) x else -x }
fun o22(a: Int, b: Int): Int { var x = a; if (x++ == b && x == b + 1) return x; return -x }
fun o23(a: Int, b: Int): Int { var x = a; if (x++ > 0 && x++ > 1) x += 100; return x }
fun o24(a: Int, b: Int): Int { var x = a; if (x++ > 0 || x++ > 0) x += 100; return x }
fun o25(a: Int, b: Int): Int { var x = a; return when (x++) { b -> x; b + 1 -> x * 2; else -> x * 3 } }
fun o26(a: Int, b: Int): Int { var x = a; return when (x) { b -> { x++; x }; else -> { x--; x } } + x }
fun o27(a: Int, b: Int): Int { var x = a; return x + (if (x++ > b) x else -x) + x }
fun o28(a: Int, b: Int): Int { var x = a; var y = b; y = x++ + y; x = y-- - x; return x * 10 + y }
fun o29(a: Int, b: Int): Int { var x = a; val t = (x++ > 0) == (x++ > 1); return if (t) x else -x }
fun o30(a: Int, b: Int): Int { var x = a; val t = !(x++ > 0) || (x-- > b); return if (t) x else x + 100 }
fun o31(a: Int, b: Int): Int { var x = a; return -x++ + -x }
fun o32(a: Int, b: Int): Long { var x = a; return x.toLong() - (x++).toLong() * 2L + x }
fun o33(a: Int, b: Int): Int { var x = a; x -= x-- - --x; return x }
fun o34(a: Int, b: Int): Int { var x = a; var y = b; if (x > y) { val t = x; x = y; y = t }; return x * 10 + y }
fun o35(a: Int, b: Int): Int { var x = a; val y = x + 0; x = 9; val z = y + x; x = 1; return z * 10 + x }
fun o36(a: Int, b: Int): Int { var x = a; return (if (b > 0) x++ else x--) * 10 + x }
fun o37(a: Int, b: Int): Int { var x = a; return x + when { x++ > b -> x++; x++ > 0 -> x--; else -> x } * 10 + x * 100 }
fun o38(a: Int, b: Int): Boolean { var x = a; return (x++ > 0 && x > b) == (x > 1) }
fun o39(a: Int, b: Int): Boolean { var x = a; return if (x++ > 0) x++ > b else x-- > b }
fun o40(a: Int, b: Int): Int { var x = a; x++; if (b > 0) return x; x++; if (b < 0) return x; x++; return x }
