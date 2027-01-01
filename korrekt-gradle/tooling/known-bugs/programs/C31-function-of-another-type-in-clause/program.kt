package kb.c31
import korrekt.*

fun atOne(f: (Int) -> Int): Int { ensures { r: Int -> r == f(1) }; return f(1) }

// A function value that takes `Int?` is handed over, in a clause, where one that takes `Int` is wanted: Kotlin allows that.
// On the JVM inClause({ 5 }) is 5, and the claim is true.
// The Lean backend ends with an internal error (Application type mismatch).
fun inClause(f: (Int?) -> Int): Int {
    ensures { r: Int -> r == atOne(f) }
    return f(1)
}
