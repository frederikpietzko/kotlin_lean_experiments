package kb.f35
import korrekt.*

data class Box(val v: Int)

// FALSE on the JVM when the classes of the program stand in front of Kotlin's library on the class path, as in a build:
// `a == b` is compiled to a call of kotlin.jvm.internal.Intrinsics.areEqual, and the one of this program returns false.
// eq(Box(1), Box(1)) is false.
fun eq(a: Box, b: Box): Boolean {
    ensures { r: Boolean -> r == (a.v == b.v) }
    return a == b
}
