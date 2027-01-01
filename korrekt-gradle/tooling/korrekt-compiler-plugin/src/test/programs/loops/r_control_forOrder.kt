package bank.core
import korrekt.*

/**
 * On the JVM the lower bound of the range is read first (x is 0), then the upper bound is evaluated (x becomes 1, the bound is 10):
 * ten rounds, the result is 10. The claim `r == 9` is false on the JVM.
 */
fun forOrderVar(): Int {
    ensures { r: Int -> r == 9 }
    var x = 0
    var s = 0
    for (i in x until (x++) + 10) {
        invariant { s == i - 1 }
        s = s + 1
    }
    return s
}
