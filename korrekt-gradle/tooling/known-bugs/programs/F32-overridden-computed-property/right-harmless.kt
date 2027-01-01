package kb.f32
import korrekt.*

sealed interface Shape { val sides: Int get() = 0 }
data class Circle(val r: Int) : Shape
data class Square(val s: Int) : Shape

// TRUE on the JVM, and proved today: the property has a body in the interface, and no case overrides it.
// sidesOf(Square(1)) is 0. A fix that refuses every computed property that is not final refuses this file too
// (a member of an interface is never final).
fun sidesOf(s: Shape): Int {
    ensures { r: Int -> r == 0 }
    return s.sides
}
