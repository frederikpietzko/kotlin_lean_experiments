package kb.c09
import korrekt.*

// TRUE on the JVM: count() is 3. The measure 7 never gets smaller, so the loop must stay unproved with this clause.
fun count(): Int {
    ensures { r: Int -> r == 3 }
    var s = 0
    for (i in 0 until 3) {
        invariant { s == i }
        decreases { 7 }
        s = s + 1
    }
    return s
}
