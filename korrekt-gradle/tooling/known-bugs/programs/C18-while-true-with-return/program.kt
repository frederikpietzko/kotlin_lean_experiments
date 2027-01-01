package kb.c18
import korrekt.*

// TRUE on the JVM: the loop is only left by `return`, and nothing stands behind it. upTo(5) is 5.
fun upTo(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == n }
    var i = 0
    while (true) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == n) return i
        i = i + 1
    }
}
