package kb.i01
import korrekt.*

// count(0) is 3 on the JVM. The `ensures` in the loop says 77, the `requires` says a > 100: neither is ever checked.
fun count(a: Int): Int {
    var i = 0
    while (i < 3) {
        requires { a > 100 }
        ensures { r: Int -> r == 77 }
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}
