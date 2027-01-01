import korrekt.*

// A function `f$h` without a package, next to a function h of the package f (B.kt): a name for a prover that is made of the package,
// a `$` and the name of the function would be one name for both. On the JVM `f$h`(x) is 1 and f.h(x) is 2. The Lean backend has no
// answer here: it ends with an internal error for every function without a package (it writes `def .f_h`).
fun `f$h`(x: Int): Int { return 1 }
fun useRootT(x: Int): Int { ensures { r: Int -> r == 1 }; return `f$h`(x) }
