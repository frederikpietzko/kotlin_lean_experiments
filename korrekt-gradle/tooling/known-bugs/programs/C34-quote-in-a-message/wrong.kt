package kb.c34
import korrekt.*

// FALSE on the JVM: applyNamed({ it + 1 }, 3) is 4, and the claim says f(y) + 1.
// The Lean backend ends with an internal error today; after a fix this claim has to be unproved.
fun applyNamed(f: (x: Int) -> Int, y: Int): Int {
    requires { f(y) < 100 }
    ensures { r: Int -> r == f(y) + 1 }
    return f(y)
}
