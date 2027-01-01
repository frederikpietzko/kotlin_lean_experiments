package kb.f16
import korrekt.*
import kotlin as K

// FALSE on the JVM: K is the Java class `kotlin` of this program, and its repeat does nothing. count(5) is 0.
fun count(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    K.repeat<(Int) -> Unit>(n) { invariant { s == it }; s = s + 1 }
    return s
}
