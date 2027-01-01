package kb.f17
import korrekt.*

// TRUE on the JVM: the until of Kotlin's own library, in both spellings. viaUntil(5) is 5, viaOperator(5) is 5.
fun viaUntil(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0 until n) { invariant { s == i }; s = s + 1 }
    return s
}

fun viaOperator(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0..<n) { invariant { s == i }; s = s + 1 }
    return s
}
