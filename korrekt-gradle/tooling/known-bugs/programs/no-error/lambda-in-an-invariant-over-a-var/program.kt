package kb.noerror.invariant
import korrekt.*

class Account(val id: Int, var n: Int)
fun call(f: (Int) -> Int, x: Int): Int = f(x)

// TRUE on the JVM: rounds() is 3, and the invariant holds each time it is checked. The lambda is made and run where the clause
// stands, so it reads the object that `a` names then.
fun rounds(): Int {
    ensures { r: Int -> r == 3 }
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
