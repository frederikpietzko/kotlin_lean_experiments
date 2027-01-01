package kb.c28
import korrekt.*

// TRUE on the JVM: with x != null the branch is never taken, so the `!!` on a value that is known to be null never runs.
// known(3) is 0. The value of `x!!` is not used afterwards.
fun known(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r == 0 }
    if (x == null) { val y: Int? = x!!; return 1 }
    return 0
}
