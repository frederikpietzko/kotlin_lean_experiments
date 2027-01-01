package kb.noerror.twice
import korrekt.*

// The `ensures` cannot be said in a clause (`inc()`), and the function returns from inside a loop.
// On the JVM find(5) is 3 and find(2) is 0.
fun find(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r.inc() > 0 }
    var i = 0
    while (i < n) {
        invariant { i >= 0 && i <= n }
        decreases { n - i }
        if (i == 3) return i
        i = i + 1
    }
    return 0
}
