package bank.core
import korrekt.*

// FALSE: there is no such bound.
fun twice(x: Int): Int {
    requires { 0 <= x && x <= 1000 }
    ensures { r: Int -> r <= 1000 }
    return x + x
}
