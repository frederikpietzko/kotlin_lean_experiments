package kb.i03
import korrekt.*

// Both functions do on the JVM what they claim: inFor() is 3, inFunction(4) is 4. Each has two measures, and neither measure is used.
fun inFor(): Int {
    ensures { r: Int -> r == 3 }
    var s = 0
    for (i in 0 until 3) {
        invariant { s == i }
        decreases { 7 }
        decreases { 5 }
        s = s + 1
    }
    return s
}

fun inFunction(a: Int): Int {
    ensures { r: Int -> r == a }
    decreases { a }
    decreases { 5 }
    return a
}
