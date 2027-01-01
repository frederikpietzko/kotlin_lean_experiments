package kb.c36
import korrekt.*

// The lambda in the initial value of `f` uses the property `g`, which gets its value after `f`.
class K(val a: Int, var m: Int) {
    val f: (Int) -> Int = { x -> g(x) }
    val g: (Int) -> Int = { x -> a }
}

// TRUE on the JVM: late() is 10. The lambda runs after the object is made, and `g` has its value by then.
fun late(): Int {
    ensures { r: Int -> r == 10 }
    val k = K(10, 0)
    return k.f(1)
}
