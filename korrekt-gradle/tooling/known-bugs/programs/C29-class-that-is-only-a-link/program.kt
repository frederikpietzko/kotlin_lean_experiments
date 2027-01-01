package kb.c29
import korrekt.*

data class Chain(val next: Chain?)

// TRUE on the JVM: a class whose only property is the next object of its own class. links(Chain(Chain(null))) is 2,
// links(null) is 0.
fun links(c: Chain?): Int {
    ensures { r: Int -> r >= 0 && r <= 1000 }
    decreases { c }
    if (c == null) return 0
    val rest = links(c.next)
    return if (rest < 1000) rest + 1 else rest
}
