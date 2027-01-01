package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// TRUE on the JVM, and proved today: the same with a block that is a statement. zero(true, 3) is 0.
fun zero(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 }
    if (c) { var m = Lim(1); m = Lim(2) }
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
