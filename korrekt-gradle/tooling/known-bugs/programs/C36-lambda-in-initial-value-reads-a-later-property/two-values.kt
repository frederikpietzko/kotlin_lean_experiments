package kb.c36
import korrekt.*

// The lambda reads `later` when it runs. It runs once while the object is made, before `later` has its value (the JVM reads 0
// there), and once afterwards (3): a `val` with two values.
class K(val base: Int, var n: Int) {
    val f: (Int) -> Int = { x -> later }
    val first: Int = f(0)
    val later: Int = if (base in 0..10) base + 1 else 0
}

// TRUE on the JVM: first() is 0.
fun first(): Int {
    ensures { r: Int -> r == 0 }
    val k = K(2, 0)
    return k.first
}

// FALSE on the JVM: firstWrong() is 0.
fun firstWrong(): Int {
    ensures { r: Int -> r == 3 }
    val k = K(2, 0)
    return k.first
}

// TRUE on the JVM: afterwards() is 3.
fun afterwards(): Int {
    ensures { r: Int -> r == 3 }
    val k = K(2, 0)
    k.n = 4
    return k.f(0)
}
