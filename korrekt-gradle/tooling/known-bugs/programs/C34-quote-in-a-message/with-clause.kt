package kb.c34
import korrekt.*

// The same with a clause. TRUE on the JVM: applyNamed({ it + 1 }, 3) is 4.
// The Lean backend ends with an internal error (Type mismatch; unexpected identifier).
fun applyNamed(f: (x: Int) -> Int, y: Int): Int {
    ensures { r: Int -> r == f(y) }
    return f(y)
}
