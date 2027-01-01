package kb.c14
import korrekt.*

data class Link(val v: Int, val next: Link?)

// TRUE on the JVM: a safe call with `?:` behind it, in a clause. orElse(null, Link(9, null)) is 0, orElse(Link(1, Link(2, null)), Link(9, null)) is 1.
fun orElse(x: Link?, d: Link): Int {
    ensures { r: Int -> (x?.next ?: d) == d || r == 1 }
    return if (x == null || x.next == null) 0 else 1
}
// FALSE on the JVM: for x = Link(1, Link(2, null)) the value is Link(2, null), not d. This claim has to stay unproved.
fun orElseWrong(x: Link?, d: Link): Int {
    ensures { r: Int -> (x?.next ?: d) == d }
    return 0
}
