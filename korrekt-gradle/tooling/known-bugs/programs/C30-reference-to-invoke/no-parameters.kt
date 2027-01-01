package kb.c30
import korrekt.*

fun call0(g: () -> Int): Int = g()

// The same for a function value without parameters. On the JVM viaInvoke0({ 7 }) is 7, and the claim is true.
// The Lean backend ends with an internal error (the generated Lean does not check).
fun viaInvoke0(f: () -> Int): Int {
    ensures { r: Int -> r == f() }
    return call0(f::invoke)
}
