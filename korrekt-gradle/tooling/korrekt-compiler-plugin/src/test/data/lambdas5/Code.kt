package bank.core

import korrekt.*

// Lambdas that are written in a way that is not supported. Every line with "// !" has to be reported.

class Counter(var n: Int, val id: Int)
data class Rule(val f: (Int) -> Int)

fun middle(x: Int): Int = x.let { y -> 1 / (if (y > 0) return@let 5 else 3) } // ! this 'return' in the middle of an expression is not supported
fun condition(x: Int): Int = x.let { if (if (it > 3) return@let 1 else it > 1) 2 else 3 } // ! a 'return' out of a lambda inside of a condition is not supported
fun ways(x: Int): Int = x.let { if (x > 0) { if (it > 0) return@let 0 }; if (x > 1) { if (it > 1) return@let 1 }; if (x > 2) { if (it > 2) return@let 2 }; if (x > 3) { if (it > 3) return@let 3 }; if (x > 4) { if (it > 4) return@let 4 }; if (x > 5) { if (it > 5) return@let 5 }; if (x > 6) { if (it > 6) return@let 6 }; if (x > 7) { if (it > 7) return@let 7 }; if (x > 8) { if (it > 8) return@let 8 }; 1 } // ! too many ways through this lambda
internal inline fun checked(x: Int, f: (Int) -> Int): Int { requires { x > 0 }; return f(x) } // ! checked is verified where it is used, so it cannot have a contract
fun usesChecked(): Int = checked(1) { it }
fun readsVar(@Borrow c: Counter): (Int) -> Int = { it / 2 + c.n % 2 } // ! 'n' is a 'var'; read it into a 'val' first
fun keeps(@Borrow c: Counter): (Int) -> Int = { get(c) } // ! it can only use what never changes, its 'val's with immutable values
fun get(@Borrow c: Counter): Int = c.n
fun readsLocal(): (Int) -> Int { var n = 1; n = 2; return { it / 2 + n } } // ! it cannot use 'n', which is a 'var'; copy it into a 'val' first
fun fine(@Borrow c: Counter): (Int) -> Int { val n = c.n % 2; return { it / 2 + n + c.id % 2 } }
