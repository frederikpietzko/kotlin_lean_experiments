package kb.f38
import korrekt.*

data class Box(val v: Int?)

// FALSE on the JVM: twice(3) throws NullPointerException, because the `val` gets a second value.
// The Lean backend ends with an internal error (Variable b cannot be mutated): no proof, and no message either.
fun twice(a: Int): Int {
    ensures { r: Int -> r == r }
    val b = Box(a)
    val first = b.v!!
    @Suppress("VAL_REASSIGNMENT")
    b = Box(null)
    return b.v!!
}
