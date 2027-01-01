@file:Suppress("OVERRIDING_FINAL_MEMBER", "NOTHING_TO_OVERRIDE", "VIRTUAL_MEMBER_HIDDEN")
package kb.f38
import korrekt.*

sealed class Shape { fun sides(): Int = 0 }
data class Square(val s: Int) : Shape() {
    fun sides(): Int = 4
}

// FALSE on the JVM: the class Square overrides a final method, and the JVM does not load it.
// sidesOf(Square(1)) throws IncompatibleClassChangeError.
fun sidesOf(s: Shape): Int {
    ensures { r: Int -> r == 0 }
    return s.sides()
}
