package kb.c04
import korrekt.*

sealed class Shape(val sides: Int)
data class Tri(val a: Int) : Shape(3)
data class Quad(val a: Int) : Shape(4)

// TRUE on the JVM: sides(Tri(1)) is 3, sides(Quad(1)) is 4.
fun sides(s: Shape): Int {
    ensures { r: Int -> r == 3 || r == 4 }
    return s.sides
}
