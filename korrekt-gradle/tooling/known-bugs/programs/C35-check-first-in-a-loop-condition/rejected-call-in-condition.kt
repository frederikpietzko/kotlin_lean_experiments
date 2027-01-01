package kb.c35
import korrekt.*

fun same(x: Int): Int = x

// The condition of the loop calls a function. Its first line in Lean is a `let`, so this is not the internal error.
// TRUE on the JVM: viaCall(3) is 3. Rejected today, by both backends: what is known when the loop ends ("the condition is
// false") speaks of the call `same(j)`, and neither prover gets `j >= n` out of it. Not examined; see "Suspicious".
fun viaCall(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var j = 0
    while (same(j) < n) { decreases { n - j }; invariant { j >= 0 && j <= n }; j = j + 1 }
    return j
}
