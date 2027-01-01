package kb.c12
import korrekt.*

data class Link(val v: Int, val next: Link?)

// TRUE on the JVM: the second `!!` is on a value that the first one has already checked. twice(Link(1, Link(2, null)), true) is 2.
fun twice(x: Link, c: Boolean): Int { requires { x.next != null }; val t = c && x.next!!.v > 0; return x.next!!.v }
