package bank.core

import korrekt.*

// Classes with functions. Every line with "// !" has to be reported.

data class Self(val next: (Self) -> Int) // ! is a function about
data class Handler(val next: suspend (Int) -> Int) // ! suspend functions are outside the core subset
class Counter(var n: Int)
data class Reads(val read: (Counter) -> Int) // ! a function value can only get and return immutable values
data class Produces(val next: () -> Produces?) // ! is a function about
class Mutable(var n: Int, val change: (Mutable) -> Int) // ! a function value can only get and return immutable values
sealed interface Shape
data class Square(val scale: (Int) -> Shape) : Shape // ! is a function about
data class Fine(val f: (Int) -> Int, val g: ((Fine2) -> Fine2)?)
data class Fine2(val n: Int)
