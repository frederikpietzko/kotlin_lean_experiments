package kb.r09
import korrekt.*

// The same with a part that is evaluated: `i > 0` is false in the first round.
// FALSE on the JVM: countWrong(3) throws IllegalStateException. (countWrong(0) is 0: the loop is not entered.)
fun countWrong(x: Int): Int {
    requires { x in 0..10 }
    ensures { r: Int -> r == x }
    var i = 0
    while (i < x && (i > 0 || error("no"))) { invariant { i in 0..x }; decreases { x - i }; i = i + 1 }
    return i
}
