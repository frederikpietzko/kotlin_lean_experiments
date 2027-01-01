package bank.core
import korrekt.*

data class Rule(val f: (Int) -> Int, val n: Int)
fun again(a: Rule): Rule { ensures { r: Rule -> r.n == 3 }; return a.copy(n = 3) }
