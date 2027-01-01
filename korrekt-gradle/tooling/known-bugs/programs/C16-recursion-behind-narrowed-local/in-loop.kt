package kb.c16
import korrekt.*

// TRUE on the JVM: a recursive call inside a loop. tree(0) is 1, tree(2) is 4.
fun tree(n: Int): Int {
    requires { n >= 0 && n <= 5 }
    ensures { r: Int -> r >= 0 && r <= 1000 }
    decreases { n }
    if (n == 0) return 1
    var s = 0
    for (i in 0 until 2) {
        invariant { 0 <= s && s <= 500 * i }
        val t = tree(n - 1)
        s = s + (if (t > 500) 500 else t)
    }
    return s
}
