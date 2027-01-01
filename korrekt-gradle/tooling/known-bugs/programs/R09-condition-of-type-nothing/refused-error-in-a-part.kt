package kb.r09
import korrekt.*

// `error("no")` as one part of a condition that is a Boolean. It is never evaluated: `i >= 0` always holds.
// TRUE on the JVM: count(3) is 3. Refused today, with the message about a contract clause.
fun count(x: Int): Int {
    requires { x in 0..10 }
    ensures { r: Int -> r == x }
    var i = 0
    while (i < x && (i >= 0 || error("no"))) { invariant { i in 0..x }; decreases { x - i }; i = i + 1 }
    return i
}
