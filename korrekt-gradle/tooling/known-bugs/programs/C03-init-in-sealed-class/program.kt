package kb.c03
import korrekt.*

sealed class Sh { init { require(1 < 2) } }
data class Ci(val r: Int) : Sh()
data object Dot : Sh()

// TRUE on the JVM: the init block of the parent holds. make(3) is 3.
fun make(a: Int): Int { ensures { r: Int -> r == a }; return Ci(a).r }
