package kb.r02
import korrekt.*

// TRUE on the JVM: 7 if x is null, else the first i that is not below x. f(null) is 7, f(3) is 3.
fun f(x: Int?): Int {
    requires { x == null || x in 0..10 }
    ensures { r: Int -> r >= 0 }
    var i = 0
    while (i < (x ?: return 7)) {
        invariant { i >= 0 && i <= 10 }
        decreases { 10 - i }
        i = i + 1
    }
    return i
}
