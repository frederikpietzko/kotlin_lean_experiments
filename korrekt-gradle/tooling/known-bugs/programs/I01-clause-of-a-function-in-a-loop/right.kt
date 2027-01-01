package kb.i01
import korrekt.*

// TRUE on the JVM, and proved today: the loop with the two kinds of clause that a loop has. count(0) is 3.
fun count(a: Int): Int {
    ensures { r: Int -> r == 3 }
    var i = 0
    while (i < 3) {
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}
