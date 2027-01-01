package kb.r03
import korrekt.*

// TRUE on the JVM: no case of S contains an S; both have a Shape, and the name of S is the beginning of the name of Shape. width(A(Shape(3))) is 3.
data class Shape(val n: Int)
sealed class S
data class A(val p: Shape) : S()
data class B(val q: Shape) : S()

fun width(s: S): Int { ensures { r: Int -> r == r }; return when (s) { is A -> s.p.n; is B -> s.q.n } }
