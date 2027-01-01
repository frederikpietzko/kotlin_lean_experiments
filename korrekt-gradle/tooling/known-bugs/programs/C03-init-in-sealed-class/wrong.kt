package kb.c03
import korrekt.*

fun zero(): Int { return 0 }
sealed class Sh { init { require(zero() > 0) } }
data class Ci(val r: Int) : Sh()

// FALSE on the JVM: the init block of the parent runs when a Ci is created, and its condition is false.
// make(3) throws IllegalArgumentException. This has to stay rejected whatever a fix does.
fun make(a: Int): Int { ensures { r: Int -> r == a }; return Ci(a).r }
