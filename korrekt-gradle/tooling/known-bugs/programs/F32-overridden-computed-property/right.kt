package kb.f32
import korrekt.*

sealed class Shape { val corners: Int get() = 4 }
data class Circle(val r: Int) : Shape()
data class Square(val s: Int) : Shape() { val twice: Int get() = if (s in 0..100) s + s else 0 }

// TRUE on the JVM, and proved today: computed properties that nobody can override, and a function with `when` in the place of
// an overridden property. sidesOf(Square(1)) is 4, sidesOf(Circle(1)) is 0, corners(Circle(1)) is 4, twice(Square(3)) is 6.
fun sidesOf(s: Shape): Int {
    ensures { r: Int -> r == 0 || r == 4 }
    return when (s) { is Circle -> 0; is Square -> 4 }
}

fun corners(s: Shape): Int {
    ensures { r: Int -> r == 4 }
    return s.corners
}

fun twice(q: Square): Int {
    ensures { r: Int -> r >= 0 }
    return q.twice
}
