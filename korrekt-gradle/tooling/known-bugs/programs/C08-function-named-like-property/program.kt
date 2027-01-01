package kb.c08
import korrekt.*

data class Box(val v: Int) { fun v(): Int { return 7 } }

// TRUE on the JVM: both(Box(1)) is 8: the property is 1, the function is 7.
fun both(b: Box): Int { requires { b.v == 1 }; ensures { r: Int -> r == 8 }; return b.v + b.v() }
