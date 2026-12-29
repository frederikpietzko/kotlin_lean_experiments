package bank.core

import korrekt.*

// Public parts of a core that get a function without saying that it is trusted. Every line with "// !" has to be reported.

data class Rule(val limit: Int, val test: (Int) -> Boolean) // ! public constructor of Rule gets a function that is not verified
class Meter(@Trusted val onTick: () -> Int) {
    var after: () -> Int = { 1 } // ! add 'internal set'
    fun ask(f: () -> Int): Int = f() // ! public core function ask gets a function that is not verified
}
@ConsistentCopyVisibility data class Safe internal constructor(val f: () -> Int)
@ExposedCopyVisibility data class Copied internal constructor(val f: () -> Int) // ! public copy() of Copied gets a function that is not verified
fun count(n: Int, ok: (Int) -> Boolean): Int = if (ok(n)) 1 else 0 // ! it has to return, and always with the same result for the same argument
fun nullable(f: (() -> Int)?): Int = f?.invoke() ?: 1 // ! public core function nullable gets a function that is not verified
fun portable(f: @Portable () -> Int): Int = f() // ! Mark the parameter with '@Trusted' to accept that
fun (() -> Int).receiver(): Int = this() // ! public core function receiver gets a function that is not verified
inline fun inlined(f: () -> Int): Int = f() // ! public inline function inlined would be copied into code that is not verified; make it internal
fun higher(): ((Int) -> Int) -> Int = { f -> f(1) } // ! hands out a function that itself gets a function
fun curried(): (Int) -> ((Int) -> Int) -> Int = { n -> { f -> f(n) } } // ! hands out a function that itself gets a function
fun gives(@Trusted f: (((Int) -> Int) -> Int) -> Int): Int = f { g -> g(1) } // ! hands out a function that itself gets a function
data class Holds(@Trusted val f: ((Int) -> Int) -> Int) // ! hands out a function that itself gets a function
