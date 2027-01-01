package kb.f04
import korrekt.*

// TRUE on the JVM: the parent has no constructor parameter, so creating a case runs no code besides its own. make() is 0.
sealed class Shape
data class Tri(val a: Int) : Shape()
data class Quad(val a: Int) : Shape()

fun make(): Int {
    ensures { r: Int -> r == 0 }
    val t = Tri(0)
    return t.a
}
