package kb.f32
import korrekt.*

sealed class Shape { open val sides: Int get() = 0 }
data class Circle(val r: Int) : Shape()
data class Square(val s: Int) : Shape() { override val sides: Int get() = 4 }

// FALSE on the JVM: the getter of the case runs. sidesOf(Square(1)) is 4.
fun sidesOf(s: Shape): Int {
    ensures { r: Int -> r == 0 }
    return s.sides
}

// FALSE on the JVM: four() is 4.
fun four(): Int {
    ensures { r: Int -> r == 0 }
    val q: Shape = Square(1)
    return q.sides
}
