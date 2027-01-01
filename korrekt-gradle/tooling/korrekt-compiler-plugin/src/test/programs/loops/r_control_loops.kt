package bank.core
import korrekt.*

// Loop functions that need no object and no null, for point checks against the JVM.

fun forOrderCmp(a: Int, b: Int): Int {
    var x = a
    var s = 0
    for (i in x until (x++) + b) {
        s = s + 1
    }
    return s
}
fun lzC(a: Int, b: Int): Int { var x = a; repeat(x++ + 3) { x = x + 1 }; return x }
fun lzD(a: Int, b: Int): Int { var x = a; var s = 0; repeat(3) { if (x++ > b) return@repeat; s = s + 1 }; return s * 100 + x }
fun argD(a: Int, b: Int): Int { var x = a; var s = 0; for (i in x ..< (x++) + b) { s = s + 1 }; return s }
fun ordP(a: Int, b: Int): Int {
    var x = a; var s = 0
    while (x++ < b) { decreases { b - x }
        if (s > 100000) break
        s = s + x }
    return s * 100 + x
}
fun ordQ(a: Int, b: Int): Int {
    var x = a; var s = 0
    for (i in x++ until x + b) { s = s + i }
    return s * 100 + x
}
fun ordR(a: Int, b: Int): Int {
    var x = a; var s = 0
    for (i in x until x + b) { s = s + i; x = x + 1 }
    return s * 100 + x
}
fun loopA(a: Int, b: Int): Int { var s = 0; for (i in a until b) { if (i == 3) continue; if (i == 9) break; s = s + i }; return s }
fun loopB(a: Int, b: Int): Int { var s = 0; for (i in a until b) { for (j in i until b) { if (j == 4) continue; if (j == 6) break; s = s + 1 }; if (s > 50) break }; return s }
fun loopC(a: Int, b: Int): Int {
    var s = 0; var i = a
    while (i < b) { decreases { b - i }
        i = i + 1; if (i == 3) continue; if (i == 9) return s * 2; s = s + i }
    return s
}
fun loopD(a: Int, b: Int): Int { var s = 0; for (i in a until b) { for (j in 0 until 3) { if (i + j == 5) return s + 1000; s = s + 1 } }; return s }
fun loopE(a: Int, b: Int): Int { var s = 0; var n = b; for (i in a until n) { n = n + 1; s = s + 1; if (s > 30) break }; return s * 100 + n }
fun safeE(a: Int, b: Int): Int {
    var x = a
    while (true) { decreases { 20 - x }
        if (x >= 20) break
        x = x + (if (x > b) return x else 3) }
    return -x
}
fun safeH(a: Int, b: Int): Int { var x = a; var s = 0; for (i in 0 until 5) { s = s + (if (x++ > b) continue else i) }; return s * 100 + x }
fun safeI(a: Int, b: Int): Int { var x = a; var s = 0; for (i in 0 until 5) { s = s + x + (if (x++ > b) break else i) }; return s * 100 + x }
