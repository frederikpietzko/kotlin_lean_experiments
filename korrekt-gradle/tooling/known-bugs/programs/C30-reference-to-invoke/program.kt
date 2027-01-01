package kb.c30
import korrekt.*

fun apply(f: (Int) -> Int, x: Int): Int = f(x)

// `f::invoke` is the function value f itself. On the JVM viaInvoke({ it + 1 }, 3) is 4, and the claim is true.
// The Lean backend ends with an exception (NullPointerException).
fun viaInvoke(f: (Int) -> Int, x: Int): Int {
    ensures { r: Int -> r == f(x) }
    return apply(f::invoke, x)
}
