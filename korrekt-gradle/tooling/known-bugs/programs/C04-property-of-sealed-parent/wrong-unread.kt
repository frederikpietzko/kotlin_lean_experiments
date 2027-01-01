package kb.c04
import korrekt.*

sealed class Shape(val sides: Int)
data class Tri(val a: Int) : Shape(10 / a)
data class Quad(val a: Int) : Shape(4)

// FALSE on the JVM: Tri(0) evaluates 10 / 0 for the constructor of Shape. make() throws ArithmeticException.
// Nobody reads `sides` here, so the internal error of program.kt does not appear, and this is entry F04 again.
fun make(): Int {
    ensures { r: Int -> r == 0 }
    val t = Tri(0)
    return t.a
}
