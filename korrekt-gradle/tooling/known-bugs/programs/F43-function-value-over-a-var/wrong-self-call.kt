package kb.f43
import korrekt.*

class H(val f: (Int) -> Int, var n: Int)

// FALSE on the JVM: self() throws StackOverflowError. `g` reads `h` when it is called, and by then `h.f` is `g` itself:
// a function value that calls itself, in a program without any recursion.
fun self(): Int {
    ensures { r: Int -> r == 1 }
    var h = H({ x: Int -> x }, 0)
    val g = { x: Int -> h.f(x) }
    h = H(g, 0)
    return g(1)
}
