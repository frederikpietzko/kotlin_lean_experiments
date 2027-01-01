package kb.r10
import korrekt.*

// The same `x!!` as the upper bound. TRUE on the JVM: dead(3) is 0. Proved today.
fun dead(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r == 0 }
    if (x == null) { var s = 0; for (k in 0 until x!!) { s = s + 0 }; return s }
    return 0
}
