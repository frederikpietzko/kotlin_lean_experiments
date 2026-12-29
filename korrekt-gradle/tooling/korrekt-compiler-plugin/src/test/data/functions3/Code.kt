package bank.core

import korrekt.*

// Claims about function values that are not true, or that nobody knows. Every line with "// !" has to be reported.

data class Small(val value: Int) { init { require(value in 0..10) } }

fun half(x: Int): Int { ensures { r: Int -> r == x / 2 }; return x / 2 }
/** No contract: callers know nothing about the result. */
fun secret(x: Int): Int = if (x > 3) 1 else 2

fun wrongResult(): (Int) -> Int {
    ensures { f: (Int) -> Int -> f(10) == 4 } // ! ensures of wrongResult
    return { it / 2 }
}
fun unknownFunction(f: (Int) -> Int): Int {
    ensures { r: Int -> r == 0 } // ! ensures of unknownFunction
    return f(0)
}
fun overflow(f: (Int) -> Int): Int = f(1) + 1 // ! overflow
fun division(f: (Int) -> Int): Int = 10 / f(1) // ! division
fun makesInvalid(f: (Int) -> Int): Small = Small(f(1)) // ! init check of Small
fun lambdaOverflow(): (Int) -> Int = { it + 1 } // ! overflow
fun lambdaDivision(n: Int): (Int) -> Int = { it / n } // ! division
fun lambdaInvalid(): (Int) -> Small = { Small(it) } // ! init check of Small
fun wrongEnsures(): (Int) -> Int = { x -> ensures { r: Int -> r > x }; x } // ! ensures of the lambda
fun capturedRequires(n: Int): (Int) -> Int {
    return { x -> requires { n > 0 }; x / n } // ! requires of the lambda
}
fun throughNull(f: ((Int) -> Int)?): Int = f!!(1) // ! null check
fun differentFunctions(f: (Int) -> Int, g: (Int) -> Int): Int {
    ensures { r: Int -> r == g(1) } // ! ensures of differentFunctions
    return f(1)
}
fun differentArguments(f: (Int) -> Int): Int {
    ensures { r: Int -> r == f(2) } // ! ensures of differentArguments
    return f(1)
}
fun fromSecret(): Int {
    ensures { r: Int -> r == 1 }
    val f = ::secret
    return f(5)
}
