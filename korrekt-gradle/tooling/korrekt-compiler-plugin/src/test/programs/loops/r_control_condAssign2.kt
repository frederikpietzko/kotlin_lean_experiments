package bank.core
import korrekt.*

/** The condition of the loop assigns i (only when i < n). JVM: the result is n. `r == 0` is false (n = 1 gives 1). */
fun condAssignFalse(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> r == 0 }
    var i = 0
    while (i < n && i++ >= 0) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i > 100) break
    }
    return i
}

/** The same loop with a claim that is true. */
fun condAssignTrue(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> 0 <= r && r <= n }
    var i = 0
    while (i < n && i++ >= 0) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i > 100) break
    }
    return i
}
