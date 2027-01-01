package bank.core
import korrekt.*

fun isInt(x: Int?): Boolean { ensures { r: Boolean -> r == (x != null) }; return x is Int }
