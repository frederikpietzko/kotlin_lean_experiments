package bank.core
import korrekt.*

fun limit(): Int = 100

fun half(): Int {
    ensures { r: Int -> r == 50 }
    return 100 / 2
}

/** Calls a function without parameters and relies on its contract. */
fun quarter(): Int {
    ensures { r: Int -> r == 25 }
    return half() / 2
}
