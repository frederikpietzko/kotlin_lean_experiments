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

// TRUE on the JVM, and proved today: whole objects that are read in a statement which changes something else, or changes them
// in a statement of its own. These have to stay proved.
fun stillThere(n: Int): Int {
    ensures { r: Int -> r == 1 }
    var c: Counter? = Counter(1)
    var k = 0
    val same = (c == null) == (if (n > 0) { k = 1; false } else false)
    return if (same) 1 else 0
}

fun equalThenChanged(): Int {
    ensures { r: Int -> r == 1 }
    val a = Pair2(1, 2)
    val b = Pair2(1, 2)
    val before = a == b
    val zero = setX(@Exclusive a, 5)
    return if (before && zero == 0 && a.x == 5) 1 else 0
}

fun handedOverPlain(): Int {
    ensures { r: Int -> r == 150 }
    var c = Counter(1)
    val x = take(c, 1)
    c = Counter(50)
    return x * 100 + c.n
}
