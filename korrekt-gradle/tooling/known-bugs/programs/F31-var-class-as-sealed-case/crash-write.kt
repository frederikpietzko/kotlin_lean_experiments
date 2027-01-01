package kb.f31
import korrekt.*

sealed interface S
class Cell(var v: Int) : S
data object Nil : S

// FALSE on the JVM: s and u are the same object, written once in between. alias() is true.
// The Lean backend ends with an internal error ('S' is not a structure): no proof, and no message either.
fun alias(): Boolean {
    ensures { r: Boolean -> !r }
    val c = Cell(1)
    val s: S = c
    c.v = 2
    val u: S = c
    return s == u
}
