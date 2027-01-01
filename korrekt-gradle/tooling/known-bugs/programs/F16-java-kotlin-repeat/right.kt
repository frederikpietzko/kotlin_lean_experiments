package kb.f16
import korrekt.*

// TRUE on the JVM: the repeat of Kotlin's own library. count(5) is 5.
fun count(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    repeat(n) { invariant { s == it }; s = s + 1 }
    return s
}
