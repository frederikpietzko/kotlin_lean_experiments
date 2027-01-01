package bank.core
import korrekt.*

fun lzA(a: Int, b: Int): Int { var x = a; require(b > -100) { "no" + x++ }; return x }
fun lzB(a: Int, b: Int): Int { var x = a; check(x++ > -100) { "no" }; return x }
fun lzC(a: Int, b: Int): Int { var x = a; repeat(x++ + 3) { x = x + 1 }; return x }
fun lzD(a: Int, b: Int): Int { var x = a; var s = 0; repeat(3) { if (x++ > b) return@repeat; s = s + 1 }; return s * 100 + x }
