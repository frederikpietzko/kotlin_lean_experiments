package kb.r03
import korrekt.*

// TRUE on the JVM, and proved today: the same types with another name for the class of the property.
data class Form(val n: Int)
sealed class S
data class A(val p: Form) : S()
data class B(val q: Form) : S()

fun width(s: S): Int { ensures { r: Int -> r == r }; return when (s) { is A -> s.p.n; is B -> s.q.n } }
