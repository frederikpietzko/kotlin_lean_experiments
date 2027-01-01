package kb.f38
import korrekt.*

sealed class Shape
data class Circle(val r: Int) : Shape()
data class Square(val side: Int) : Shape()
data class Holder(val c: Circle)

// The annotation switches off the error "argument type mismatch" of the compiler, and the compiler writes a cast.
// FALSE on the JVM: hold(Square(1)) throws ClassCastException.
@Suppress("ARGUMENT_TYPE_MISMATCH")
fun hold(s: Shape): Int {
    ensures { r: Int -> r == 1 }
    val h = Holder(s)
    return 1
}
