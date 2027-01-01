package kb.f28
import korrekt.*

class Counter(var n: Int)

fun take(@Unique c: Counter, k: Int): Int {
    ensures { r: Int -> r == old(c.n) }
    return c.n
}

// FALSE on the JVM: the first argument is the object that c holds then, Counter(1); the second argument puts another object into c.
// handedOver() is 1 * 100 + 50 = 150.
fun handedOver(): Int {
    ensures { r: Int -> r == 5050 }
    var c = Counter(1)
    val x = take(c, run { c = Counter(50); 1 })
    return x * 100 + c.n
}
