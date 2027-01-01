package kb.c14
import korrekt.*

data class Link(val v: Int, val next: Link?)

// TRUE on the JVM, and proved today: `?:` on a property, without a safe call. orElse(Link(1, null), Link(9, null)) is 0.
fun orElse(x: Link, d: Link): Int {
    ensures { r: Int -> (x.next ?: d) == d || r == 1 }
    return if (x.next == null) 0 else 1
}
