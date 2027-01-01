package kb.f28
import korrekt.*

class Counter(var n: Int)
data class Pair2(var x: Int, var y: Int)

fun setX(@Exclusive p: Pair2, v: Int): Int {
    ensures { r: Int -> r == 0 && p.x == v && p.y == old(p.y) }
    p.x = v
    return 0
}

fun take(@Unique c: Counter, k: Int): Int {
    ensures { r: Int -> r == old(c.n) }
    return c.n
}

// TRUE on the JVM: the three functions of the wrong files with what they really return.
fun was(n: Int): Int {
    ensures { r: Int -> r == (if (n > 0) 0 else 1) }
    var c: Counter? = Counter(1)
    val same = (c == null) == (if (n > 0) { c = null; true } else false)
    return if (same) 1 else 0
}

fun equalFirst(): Int {
    ensures { r: Int -> r == 1 }
    val a = Pair2(1, 2)
    val b = Pair2(1, 2)
    val same = (a == b) == (setX(@Exclusive a, 5) == 0)
    return if (same) 1 else 0
}

fun handedOver(): Int {
    ensures { r: Int -> r == 150 }
    var c = Counter(1)
    val x = take(c, run { c = Counter(50); 1 })
    return x * 100 + c.n
}
