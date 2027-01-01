package kb.f35
import korrekt.*

data class Box(val v: Int)

// TRUE on the JVM: the same code without the Java class. eq(Box(1), Box(1)) is true, eq(Box(1), Box(2)) is false.
fun eq(a: Box, b: Box): Boolean {
    ensures { r: Boolean -> r == (a.v == b.v) }
    return a == b
}
