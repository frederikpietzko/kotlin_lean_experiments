package bank.core

import korrekt.*

fun nestedLambdas(a: Int): (Int) -> (Int) -> Boolean {
    ensures { f: (Int) -> (Int) -> Boolean -> f(1)(2) == (a < 3) } // ! ensures of nestedLambdas
    return { b -> { c -> a < c && b < 2 || a < c } }
}
data class Money(val cents: Int) { init { require(cents in 0..1_000_000) } }
data class Fee(val of: (Money) -> Money) { init { require(of(Money(0)) == Money(0)) } }
fun wrongFee(m: Money): Fee = Fee { m } // ! init check of Fee
fun wrongFirst(): Holder { ensures { h: Holder -> h.first == 3 }; return Holder { it / 2 } } // ! ensures of wrongFirst
class Holder(var f: (Int) -> Int) { val first = f(8) }
class NeedsMore(var n: Int) { val x = positive(n) }
fun positive(n: Int): Int { requires { n > 0 }; return n / 2 } // ! requires of positive
fun makes(n: Int): NeedsMore = NeedsMore(n)
