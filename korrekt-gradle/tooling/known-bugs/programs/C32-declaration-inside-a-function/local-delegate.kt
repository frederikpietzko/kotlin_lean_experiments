package kb.c32
import korrekt.*

// A local property with `by`. On the JVM localLazy(3) is 3.
// The Lean backend ends with an exception.
fun localLazy(x: Int): Int {
    ensures { r: Int -> r == x }
    val a by lazy { x }
    return a
}
