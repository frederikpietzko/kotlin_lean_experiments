package kb.f06
import korrekt.*

data class Box(val v: Int)

fun compareTo(a: Box, b: Box): Int { return if (a.v < b.v) -1 else if (a.v > b.v) 1 else 0 }

// TRUE on the JVM: a function `compareTo` of the program on a class of the program, compared with 0.
// before(Box(1), Box(2)) is true, before(Box(2), Box(2)) is false. It has to be proved after a fix.
fun before(a: Box, b: Box): Boolean { ensures { r: Boolean -> r == (a.v < b.v) }; return compareTo(a, b) < 0 }
