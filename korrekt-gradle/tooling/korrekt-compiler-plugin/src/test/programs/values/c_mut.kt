package bank.core
import korrekt.*

class Counter(var n: Int) { init { require(n >= 0) } }
fun make(): Int { Counter(1); return 0 }
fun makeBad(): Int { Counter(-1); return 0 }
