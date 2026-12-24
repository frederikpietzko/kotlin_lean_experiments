package bank.core
import korrekt.*

fun wrong(): Int {
    ensures { r: Int -> r == 51 }
    return 100 / 2
}
