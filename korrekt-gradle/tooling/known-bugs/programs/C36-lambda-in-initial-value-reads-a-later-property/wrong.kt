package kb.c36
import korrekt.*

// The initial value of `f` is a lambda that calls `f`.
class K(var m: Int) {
    val f: (Int) -> Int = { x -> f(x) }
}

// FALSE on the JVM: selfWrong() throws StackOverflowError.
fun selfWrong(): Int {
    ensures { r: Int -> r == 1 }
    val k = K(0)
    return k.f(1)
}
