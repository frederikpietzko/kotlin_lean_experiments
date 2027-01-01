package kb.f02
import korrekt.*

// TRUE on the JVM: with x < 9 the comparison 9 <= x fails, and the upper bound `10 / y` is never evaluated.
// skippedDivision(5, 0) is false, without an exception. Both backends evaluate both bounds, and ask for y != 0.
fun skippedDivision(x: Int, y: Int): Boolean {
    requires { x < 9 }
    ensures { r: Boolean -> !r }
    return x in 9..(10 / y)
}
