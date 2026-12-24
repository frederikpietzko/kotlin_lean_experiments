package bank.core
import korrekt.*
fun twice(x: Int): Int {
    requires { 0 <= x && x <= 1000 }
    ensures { r: Int -> r <= 2000 }
    return x + x
}
