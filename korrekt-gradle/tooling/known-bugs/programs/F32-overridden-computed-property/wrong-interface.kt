package kb.f32
import korrekt.*

sealed interface Shape { val sides: Int get() = 0 }
data class Circle(val r: Int) : Shape
data class Square(val s: Int) : Shape { override val sides: Int get() = 4 }

// FALSE on the JVM: sidesOf(Square(1)) is 4.
fun sidesOf(s: Shape): Int {
    ensures { r: Int -> r == 0 }
    return s.sides
}
