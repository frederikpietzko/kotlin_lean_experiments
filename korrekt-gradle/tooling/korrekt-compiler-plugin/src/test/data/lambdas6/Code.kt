package bank.core

import korrekt.*

// Function values whose types do not fit. Every line with "// !" has to be reported.

fun result(x: Int): Int { val f = pass { y: Int -> ensures { r: Long -> r == 1L }; y }; return f(x) } // ! ensures talks about kotlin.Long
internal fun pass(f: (Int) -> Int): (Int) -> Int = f
fun other(g: (Int) -> Int): Int? { val f: (Int) -> Int? = g; return pass2(f)(1) } // ! write a lambda that calls it
internal fun pass2(f: (Int) -> Int?): (Int) -> Int? = f
