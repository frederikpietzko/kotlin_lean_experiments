package kb.f03
import korrekt.*

sealed interface Shape
enum class Dot : Shape { SMALL, BIG }
data class Circle(val r: Int) : Shape

// FALSE on the JVM: sameDots(Dot.SMALL, Dot.BIG) is false.
fun sameDots(a: Dot, b: Dot): Boolean {
    ensures { r: Boolean -> r }
    return a == b
}
