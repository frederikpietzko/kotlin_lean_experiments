package kb.c32
import korrekt.*

// A class that is declared inside of a function. On the JVM localClass(3) is 3.
// The Lean backend ends with an exception (Parent of element … is not initialized).
fun localClass(x: Int): Int {
    ensures { r: Int -> r == x }
    class P(val a: Int)
    return P(x).a
}
