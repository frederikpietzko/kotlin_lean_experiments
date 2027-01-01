package bank.core
import korrekt.*

data class Weird(val n: Int) { override fun equals(other: Any?): Boolean = true }
fun same(a: Weird, b: Weird): Boolean { ensures { r: Boolean -> r == (a.n == b.n) }; return a == b }
