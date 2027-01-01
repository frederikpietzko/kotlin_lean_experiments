package kb.f41
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int) : Shape

// TRUE on the JVM for the JVM target 17 and above: the JVM itself refuses every class that implements Shape and is not
// listed in its class file. sides(Square(1)) is 4, sides(Circle(1)) is 0.
fun sides(s: Shape): Int {
    ensures { r: Int -> r == 0 || r == 4 }
    return when (s) { is Circle -> 0; is Square -> 4 }
}
