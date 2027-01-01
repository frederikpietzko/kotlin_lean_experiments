package kb.i02
import korrekt.*

// same(0) is 0 on the JVM. The `invariant` at the start of the function says a > 100, and is never checked.
fun same(a: Int): Int {
    invariant { a > 100 }
    return a
}
