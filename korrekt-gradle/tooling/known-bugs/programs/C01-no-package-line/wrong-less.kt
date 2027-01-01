import korrekt.*

// No package line, and a function of the program that is named like the comparison that the Kotlin compiler writes for `<`.
// FALSE on the JVM: less(1, 2) is false, so viaLess(1, 2) is false, and 1 < 2 is true.
// Today the internal error about the missing package hides this; a fix of that error alone would let the false claim through.
fun less(a: Int, b: Int): Boolean { return a > b }

fun viaLess(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return less(x, y)
}
