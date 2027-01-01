package kb.r09
import korrekt.*

// The same condition in an `if`. TRUE on the JVM: asCondition(3) is 3. Proved today.
fun asCondition(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r == x }
    if (x < 0) { if (error("no")) return 1 }
    return x
}
