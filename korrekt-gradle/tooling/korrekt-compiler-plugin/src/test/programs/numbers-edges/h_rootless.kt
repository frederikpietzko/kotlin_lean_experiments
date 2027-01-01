import korrekt.*
// Without a package, `less` and `greaterOrEqual` have the bare names of the compiler's comparisons, and are functions of this file all the same. The Lean backend has no answer here: it ends with an internal error for every function without a package (it writes `def .less`).
fun less(a: Int, b: Int): Boolean { return a > b }
fun greaterOrEqual(a: Int, b: Int): Boolean { return a + b == 3 }

fun viaLess(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return less(x, y)
}

fun viaLessTrue(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x > y) }
    return less(x, y)
}

fun viaGe(x: Int, y: Int): Int {
    ensures { r: Int -> r == (if (x >= y) 1 else 0) }
    return if (greaterOrEqual(x, y)) 1 else 0
}
