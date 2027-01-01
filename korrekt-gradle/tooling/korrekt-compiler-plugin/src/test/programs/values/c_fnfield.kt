package bank.core
import korrekt.*

data class Rule(val f: (Int) -> Int, val n: Int)
fun n(r: Rule): Int { return r.n }
