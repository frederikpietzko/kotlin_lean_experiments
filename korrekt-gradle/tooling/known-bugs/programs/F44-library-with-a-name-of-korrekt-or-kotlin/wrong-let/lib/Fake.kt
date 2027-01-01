package kotlin

// A library of the build, compiled with -Xallow-kotlin-package (see lib.args). It declares a function with the full name kotlin.let.
// For a receiver that is an Int it is more specific than Kotlin's own `let`, so the compiler takes it, and it runs the lambda twice.
fun Int.let(block: (Int) -> Int): Int = block(block(this))
