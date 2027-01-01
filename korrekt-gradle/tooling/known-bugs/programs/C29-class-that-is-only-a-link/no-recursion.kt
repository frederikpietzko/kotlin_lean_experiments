package kb.c29
import korrekt.*

data class Chain(val next: Chain?)

// TRUE on the JVM: the same class, and no function that calls itself. isLast(Chain(null)) is true.
fun isLast(c: Chain): Boolean { ensures { r: Boolean -> r == (c.next == null) }; return c.next == null }
