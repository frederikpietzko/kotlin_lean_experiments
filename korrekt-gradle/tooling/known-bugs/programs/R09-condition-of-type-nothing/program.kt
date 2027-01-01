package kb.r09
import korrekt.*

// The condition of this loop never has a value: `error("no")` has the type Nothing.
// TRUE on the JVM: whileNever(3) is 3. The branch with the loop never runs.
// The measure is no literal on purpose: `decreases { 0 }` is the internal error of C09.
fun whileNever(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r == x }
    if (x < 0) { var i = 0; while (error("no")) { decreases { 10 - i }; i = i + 1 } }
    return x
}
