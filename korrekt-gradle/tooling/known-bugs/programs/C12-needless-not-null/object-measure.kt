package kb.c12
import korrekt.*

data class Link(val v: Int, val next: Link?)

// TRUE on the JVM: length(Link(1, Link(2, null))) is 2, length(null) is 0. The measure is a nullable object, which gets
// smaller with every call. This has to stay proved: a fix for a nullable number must not refuse a nullable object.
fun length(l: Link?): Int {
    ensures { r: Int -> r >= 0 && r <= 1000 }
    decreases { l }
    if (l == null) return 0
    val rest = length(l.next)
    return if (rest < 1000) rest + 1 else rest
}
