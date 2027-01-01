package kb.noerror
import korrekt.*

// `decreases` at the start of a lambda that does not run in a loop. On the JVM one(3) is 3.
// Both backends refuse it, with a message that speaks of an invariant.
fun one(x: Int): Int {
    ensures { r: Int -> r == x }
    return run { decreases { x }; x }
}
