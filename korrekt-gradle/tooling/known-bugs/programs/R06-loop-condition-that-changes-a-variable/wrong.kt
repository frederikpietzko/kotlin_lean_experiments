package kb.r06
import korrekt.*

// FALSE on the JVM: count() is 4, and the claim says 3. (It would be 3 if the last evaluation of the condition did not count.)
fun count(): Int {
    ensures { r: Int -> r == 3 }
    var x = 0
    while (x++ < 3) { invariant { x >= 0 && x <= 4 }; decreases { 4 - x } }
    return x
}
