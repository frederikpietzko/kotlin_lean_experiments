package bank.core
import korrekt.*

/** JVM: the condition counts i up to n + 1. `r == 0` is false. */
fun condAssign(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> r == 0 }
    var i = 0
    while (i++ < n) {
        invariant { i in 0..11 }
        decreases { 20 - i }
        if (i > 100) break
    }
    return i
}

/** The same with a claim that is true: after the loop i is at most 11. */
fun condAssignOk(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> r in 0..11 }
    var i = 0
    while (i++ < n) {
        invariant { i in 0..11 }
        decreases { 20 - i }
        if (i > 100) break
    }
    return i
}
