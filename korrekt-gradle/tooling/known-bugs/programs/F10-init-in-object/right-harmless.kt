package kb.f10
import korrekt.*

// TRUE on the JVM: the init block of the object holds. use() is 1.
// A fix that refuses every init block in an object rejects this program; one that proves the condition keeps it.
sealed class Sh
data class Ci(val r: Int) : Sh()
data object Good : Sh() { init { require(1 < 2) } }

fun use(): Int { ensures { r: Int -> r == 1 }; val s: Sh = Good; return 1 }
