package bank.core

import korrekt.*

// What is not supported in lambdas that run in place.

fun loopReturn(n: Int): Int = run {
    var i = 0
    while (i < 3) { decreases { 3 - i }; i++; if (i == n) return@run 7 } // ! leaves a loop inside of a lambda
    i
}
fun conditionReturn(n: Int?): Int = run { if ((n ?: return@run 1) > 3) 2 else 3 } // ! inside of a condition
fun argumentReturn(n: Int?): Int = run { maxOf2(n ?: return@run 1, 3) } // ! in the middle of an expression
internal fun maxOf2(a: Int, b: Int): Int = if (a > b) a else b
fun contract(n: Int): Int = n.let { requires { n > 0 }; it } // ! needs no contract of its own
fun invariantWithoutLoop(n: Int): Int = n.let { invariant { n > 0 }; it } // ! an invariant belongs to a loop
internal inline fun withContract(n: Int, f: (Int) -> Int): Int { ensures { r: Int -> r > 0 }; return f(n) } // ! only its loops have one
fun callsIt(n: Int): Int = withContract(n) { 3 }
class Acc(var n: Int)
internal inline fun modes(a: Acc, f: () -> Unit) { f() } // ! say what modes does with 'a'
