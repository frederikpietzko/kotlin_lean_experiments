package kb.c25
import korrekt.*

fun f(v: Int): Int { requires { v < 100 }; return v + 1 }

data class P(val v: Int) { init { require(v < 100 && f(v) > 0 && v.inc() > 0) } }

// TRUE on the JVM: make() is 5.
fun make(): Int { ensures { r: Int -> r == 5 }; return P(5).v }
