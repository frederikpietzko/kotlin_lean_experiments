package kb.c37
import korrekt.*

// TRUE on the JVM: declared(3) is 3. The branch with the `val` of the type Nothing never runs.
fun declared(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r == x }
    if (x < 0) { val n: Nothing = error("no") }
    return x
}
