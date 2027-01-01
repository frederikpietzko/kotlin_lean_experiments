package kb.c18
import korrekt.*

// FALSE on the JVM: upTo(5) is 5, not 6.
fun upTo(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == n + 1 }
    var i = 0
    while (true) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == n) return i
        i = i + 1
    }
}
