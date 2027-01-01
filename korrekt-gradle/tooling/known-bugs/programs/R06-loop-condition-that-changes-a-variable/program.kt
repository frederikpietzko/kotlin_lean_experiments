package kb.r06
import korrekt.*

// TRUE on the JVM: count() is 4. The condition `x++ < 3` is evaluated four times, and each time adds one to x.
fun count(): Int {
    ensures { r: Int -> r >= 0 && r <= 4 }
    var x = 0
    while (x++ < 3) { invariant { x >= 0 && x <= 4 }; decreases { 4 - x } }
    return x
}
