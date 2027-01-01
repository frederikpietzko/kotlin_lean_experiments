package bank.core
import korrekt.*

data class Box(val n: Int)
fun isBox(x: Box?): Boolean { ensures { r: Boolean -> r == (x != null) }; return x is Box }
