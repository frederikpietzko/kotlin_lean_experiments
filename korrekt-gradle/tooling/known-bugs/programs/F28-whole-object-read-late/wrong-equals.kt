package kb.f28
import korrekt.*

data class Pair2(var x: Int, var y: Int)

fun setX(@Exclusive p: Pair2, v: Int): Int {
    ensures { r: Int -> r == 0 && p.x == v && p.y == old(p.y) }
    p.x = v
    return 0
}

// FALSE on the JVM: `a == b` is evaluated first, while both are (1, 2); then the second operand changes a.
// equalFirst() is 1.
fun equalFirst(): Int {
    ensures { r: Int -> r == 0 }
    val a = Pair2(1, 2)
    val b = Pair2(1, 2)
    val same = (a == b) == (setX(@Exclusive a, 5) == 0)
    return if (same) 1 else 0
}
