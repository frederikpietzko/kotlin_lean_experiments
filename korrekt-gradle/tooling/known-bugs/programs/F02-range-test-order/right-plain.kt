package kb.f02
import korrekt.*

// TRUE on the JVM, and no operand of a range test changes anything: these have to stay proved after every fix.
fun rewritten(): Int {
    ensures { r: Int -> r == 0 }
    var x = 5
    val t = x--
    return if (t in 0..x) 1 else 0
}

fun inside(x: Int, lo: Int, hi: Int): Boolean {
    ensures { r: Boolean -> r == (lo <= x && x <= hi) }
    return x in lo..hi
}

fun below(x: Long, hi: Long): Boolean {
    ensures { r: Boolean -> r == (0L <= x && x < hi) }
    return x in 0L until hi
}
