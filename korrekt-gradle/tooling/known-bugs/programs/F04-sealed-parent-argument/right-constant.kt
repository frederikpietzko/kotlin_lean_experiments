package kb.f04
import korrekt.*

// TRUE on the JVM: the arguments for the parent are constants, nothing can fail. make() is 0.
// A fix that refuses every constructor parameter of a sealed class rejects this program; one that checks the arguments keeps it.
sealed class Shape(sides: Int)
data class Tri(val a: Int) : Shape(3)
data class Quad(val a: Int) : Shape(4)

fun make(): Int {
    ensures { r: Int -> r == 0 }
    val t = Tri(0)
    return t.a
}
