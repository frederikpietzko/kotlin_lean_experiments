package kb.f20
import korrekt.*
import kotlin as K

// FALSE on the JVM: K is the Java class `kotlin` of this program, and K.Int.plus returns 0. next(3) is 0, the claim says 4.
fun next(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n + 1 }
    return K.Int.plus(n, 1)
}
