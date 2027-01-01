package bank.core
import korrekt.*

fun forOrderCmp(a: Int, b: Int): Int {
    var x = a
    var s = 0
    for (i in x until (x++) + b) {
        s = s + 1
    }
    return s
}
