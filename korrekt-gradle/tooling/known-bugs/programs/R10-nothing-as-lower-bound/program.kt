package kb.r10
import korrekt.*

// `x!!` where x is known to be null has the type Nothing. Here it is the lower bound of a `for` loop.
// TRUE on the JVM: dead(3) is 0. The branch is never taken.
fun dead(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r == 0 }
    if (x == null) { var s = 0; for (k in x!! until 3) { s = s + 0 }; return s }
    return 0
}
