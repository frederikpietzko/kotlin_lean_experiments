package rvd

import korrekt.*

fun d01(a: Int, b: Int): Int { return a / b }
fun d02(a: Int, b: Int): Int { return a % b }
fun d03(a: Int, b: Int): Int { return -a }
fun d04(a: Int, b: Int): Int { return a - b }
fun d05(a: Int, b: Int): Int { return a * b }
fun d06(a: Int, b: Int): Long { return a.toLong() * b }
fun d07(a: Int, b: Int): Int { return (a.toLong() + b).toInt() }
fun d08(a: Int, b: Int): Int { return a / b * b + a % b }
fun d09(a: Int, b: Int): Int { return if (b == 0) 0 else if (a == -2147483647 - 1 && b == -1) 1 else a / b }
fun d10(a: Int, b: Int): Int { return if (b == 0) 0 else a % b }
fun d11(a: Int, b: Int): Int { return if (a < 0) -a else a }
fun d12(a: Int, b: Int): Long { return a.toLong() / b }
fun d13(a: Int, b: Int): Long { return a.toLong() % b }
fun d14(a: Int, b: Int): Long { return -(a.toLong()) - b }
fun d15(a: Int, b: Int): Boolean { return a - b > 0 }
fun d16(a: Int, b: Int): Boolean { return a > b }
fun d17(a: Int, b: Int): Int { return (a.toLong() - b.toLong()).toInt() }
fun d18(a: Int, b: Int): Int { var x = a; x++; return x }
fun d19(a: Int, b: Int): Int { var x = a; x--; return x + b }
fun d20(a: Int, b: Int): Long { return a.toLong() * a.toLong() * b.toLong() }
fun d21(a: Int, b: Int): Long { return a.toLong() * a.toLong() * a.toLong() }
fun d22(a: Int, b: Int): Int { return (a / 2) + (b / 2) + (a % 2 + b % 2) / 2 }
fun d23(a: Int, b: Int): Boolean { return a in b..2147483647 }
fun d24(a: Int, b: Int): Boolean { return a in b until b }
fun d25(a: Int, b: Int): Boolean { return a !in -2147483647 - 1..b }
fun d26(a: Int, b: Int): Int { return (a % 2) * (b % 3) }
fun d27(a: Int, b: Int): Long { return (a.toLong() + 2147483648L) * (b.toLong() + 2147483648L) }
fun d28(a: Int, b: Int): Long { return (a.toLong() - 2147483648L) * (b.toLong() + 2147483648L) * 2L }
