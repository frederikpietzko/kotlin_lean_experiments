package kb.f05
import korrekt.*
import other.Limits

// FALSE on the JVM: limit() is 100, and below(200) is false.
fun limit(): Int {
    ensures { r: Int -> r == 2147483647 }
    return Limits.MAX_VALUE
}

fun below(x: Int): Boolean {
    requires { x <= 1000 }
    ensures { r: Boolean -> r }
    return x <= Limits.MAX_VALUE
}
