package kb.f08
import korrekt.*

// An extension `invoke` with two numbers for a function value that takes one. On the JVM useIt({ it }) is 42.
// The Lean backend ends with an internal error (it writes the call of a function value with two arguments).
operator fun ((Int) -> Int).invoke(x: Int, y: Int): Int {
    return 42
}

fun useIt(g: (Int) -> Int): Int {
    ensures { r: Int -> r == 42 }
    return g(3, 4)
}
