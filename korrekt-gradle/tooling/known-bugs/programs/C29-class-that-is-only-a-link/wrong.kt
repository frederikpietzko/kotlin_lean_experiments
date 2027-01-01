package kb.c29
import korrekt.*

data class Chain(val next: Chain?)

// FALSE on the JVM: links(Chain(null)) is 1, and the claim says 0. It has to be unproved after a fix (8:25, ensures of links).
fun links(c: Chain?): Int {
    ensures { r: Int -> r == 0 }
    decreases { c }
    if (c == null) return 0
    val rest = links(c.next)
    return if (rest < 1000) rest + 1 else rest
}
