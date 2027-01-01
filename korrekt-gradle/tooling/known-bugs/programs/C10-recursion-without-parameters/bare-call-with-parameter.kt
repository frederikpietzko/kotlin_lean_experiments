package kb.c10
import korrekt.*

data class U(val v: Int, val next: U?)

// On the JVM f(U(1, null)) never returns (StackOverflowError). It has to be rejected: its measure does not get smaller.
// The function has a parameter, and its body is the bare call of itself: the second half of this entry.
fun f(u: U): Int { decreases { u }; return f(u) }
