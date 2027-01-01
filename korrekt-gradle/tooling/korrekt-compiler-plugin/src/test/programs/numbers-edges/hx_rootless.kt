import korrekt.*
// Without a package, `less` has the bare name of the compiler's comparison, and is a function of this file all the same. The Lean backend has no answer here: it ends with an internal error for every function without a package (it writes `def .less`).
fun less(a: Int, b: Int): Boolean { return a > b }

fun viaLess(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return less(x, y)
}
