package kb.c32
import korrekt.*

// The class is declared inside of a lambda inside of the function. On the JVM inLambda(3) is 3.
// The Lean backend ends with an exception (Parent of element … is not initialized).
fun inLambda(x: Int): Int {
    ensures { r: Int -> r == x }
    return run { class P(val a: Int); P(x).a }
}
