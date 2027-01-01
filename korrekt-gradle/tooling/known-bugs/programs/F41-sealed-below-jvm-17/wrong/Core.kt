package kb.f41
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int) : Shape

// FALSE on the JVM when the program is compiled for a JVM target below 17: the class file of Shape then does not say which
// classes may implement it, and the Java class other.Evil is one more case. other.Evil.run(), which is sides(new Evil()),
// throws NoWhenBranchMatchedException.
fun sides(s: Shape): Int {
    ensures { r: Int -> r == 0 || r == 4 }
    return when (s) { is Circle -> 0; is Square -> 4 }
}
