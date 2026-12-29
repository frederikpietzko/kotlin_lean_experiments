package bank.core

import korrekt.*

// Types of functions that are not supported, and what cannot be done with functions. Every line with "// !" has to be reported.

class Counter(val id: Int, var count: Int)
data class Rule(val test: (Int) -> Boolean)

fun useCounter(f: (Counter) -> Int): Int = 0 // ! a function value can only get and return immutable values
fun counterMaker(f: () -> Counter): Int = 0 // ! a function value can only get and return immutable values
fun four(f: (Int, Int, Int, Int) -> Int): Int = 0 // ! function values with more than three parameters are not supported yet
fun suspending(f: suspend () -> Int): Int = 0 // ! suspend functions are outside the core subset
fun same(a: Rule, b: Rule): Boolean = a.test(1) == b.test(1)
fun sameFunction(a: (Int) -> Int, b: (Int) -> Int): Boolean = a(1) == b(1)
fun identical(a: (Int) -> Int, b: (Int) -> Int): Boolean = a === b // ! call to kotlin.internal.ir.EQEQEQ
fun noFunction(f: ((Int) -> Int)?): Boolean = f == null
fun nullable(f: (Int?) -> Int): (Int) -> Int = f // ! write a lambda that calls it
fun nullableOk(f: (Int?) -> Int): (Int) -> Int = { f(it) }
fun result(f: (Int) -> Int): (Int) -> Int? = f // ! write a lambda that calls it
fun argument(f: (Int?) -> Int): Int = argument2(f) // ! write a lambda that calls it
fun argument2(f: (Int) -> Int): Int = f(1)
fun print(f: (Int) -> Int): String = f.toString() // ! call to kotlin.Function1.toString
fun text(f: Rule): String = "$f" // ! strings are outside the core subset
fun hash(f: Rule): Int = f.hashCode() // ! call to bank.core.Rule.hashCode
