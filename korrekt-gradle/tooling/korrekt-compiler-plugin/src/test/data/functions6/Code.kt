package bank.core

import korrekt.*

// Functions cannot be compared, also not as parts of objects. Every line with "// !" has to be reported.

data class Rule(val test: (Int) -> Boolean)
data class Rules(val first: Rule, val n: Int)
class Meter(var count: Int, var onTick: (Int) -> Int)

fun same(a: Rule, b: Rule): Boolean = a == b // ! functions cannot be compared
fun nested(a: Rules, b: Rules?): Boolean = a != b // ! functions cannot be compared
fun sameFunction(a: (Int) -> Int, b: (Int) -> Int): Boolean = a == b // ! functions cannot be compared
fun inContract(a: Rule): Rule {
    ensures { r: Rule -> r == a } // ! functions cannot be compared
    return a
}
fun noFunction(f: ((Int) -> Int)?): Boolean = f == null
fun noRule(r: Rule?): Boolean = null != r
