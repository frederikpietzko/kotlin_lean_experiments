package bank.core
import korrekt.*

fun bang(a: Int): Int { ensures { r: Int -> r == 5 }; if (a > 0) { val x: Int? = null; return x!! }; return 5 }
