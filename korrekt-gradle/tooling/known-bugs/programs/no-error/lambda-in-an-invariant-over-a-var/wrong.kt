package kb.noerror.invariant
import korrekt.*

class Account(val id: Int, var n: Int)
fun call(f: (Int) -> Int, x: Int): Int = f(x)

// FALSE on the JVM: rounds() is 3.
fun rounds(): Int {
    ensures { r: Int -> r == 0 }
    var a = Account(0, 0)
    var i = 0
    while (i < 3) {
        invariant { i in 0..3 && call({ x: Int -> a.id }, 0) == i }
        decreases { 3 - i }
        a = Account(i + 1, 0)
        i++
    }
    return a.id
}
