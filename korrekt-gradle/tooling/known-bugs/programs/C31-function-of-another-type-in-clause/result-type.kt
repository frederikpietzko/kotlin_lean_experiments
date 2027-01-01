package kb.c31
import korrekt.*

fun orZero(g: (Int) -> Int?): Int { ensures { r: Int -> r == (g(1) ?: 0) }; return g(1) ?: 0 }

// The result differs: a function value that returns `Int` is handed over, in a clause, where one that returns `Int?` is wanted.
// On the JVM viaResult({ 5 }) is 5, and the claim is true.
// The Lean backend ends with an internal error (Application type mismatch).
fun viaResult(f: (Int) -> Int): Int {
    ensures { r: Int -> r == orZero(f) }
    return f(1)
}
