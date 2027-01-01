package kb.c30
import korrekt.*

fun apply(f: (Int) -> Int, x: Int): Int = f(x)

// `f::invoke::invoke` is the function value f too. On the JVM twice({ it + 1 }, 3) is 4, and the claim is true.
// The Lean backend ends with an exception (NullPointerException). With the exception gone, the program ends in the
// internal error of C34: the type of `f::invoke` names its parameter (`p1`).
fun twice(f: (Int) -> Int, x: Int): Int {
    ensures { r: Int -> r == f(x) }
    return apply(f::invoke::invoke, x)
}
