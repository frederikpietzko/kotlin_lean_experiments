package bank.core
import korrekt.*

data class Rule(val f: (Int) -> Int, val n: Int)
fun same(a: Rule, b: Rule): Boolean { return a == b }
