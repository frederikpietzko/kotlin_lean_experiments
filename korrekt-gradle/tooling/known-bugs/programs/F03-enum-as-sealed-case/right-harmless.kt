package kb.f03
import korrekt.*

// TRUE on the JVM: an enum class as a case of a sealed interface, and nothing that tells its constants apart.
// kind(Dot.SMALL) is 2, kind(Dot.BIG) is 2, kind(Circle(1)) is 1. Proved today; refused by the small fix.
sealed interface Shape
enum class Dot : Shape { SMALL, BIG }
data class Circle(val r: Int) : Shape

fun kind(s: Shape): Int { ensures { r: Int -> r == 1 || r == 2 }; return when (s) { is Circle -> 1; is Dot -> 2 } }
