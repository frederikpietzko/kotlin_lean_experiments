package kb.f03
import korrekt.*

// TRUE on the JVM: the enum is a property of a case, not a case itself. differ() is false, wrapped() is true.
sealed interface Shape
enum class Dot { SMALL, BIG }
data class Dotted(val d: Dot) : Shape
data class Circle(val r: Int) : Shape

fun differ(): Boolean {
    ensures { r: Boolean -> !r }
    return Dot.SMALL == Dot.BIG
}

fun wrapped(): Boolean {
    ensures { r: Boolean -> r }
    val a: Shape = Dotted(Dot.SMALL)
    val b: Shape = Dotted(Dot.BIG)
    return a != b
}
