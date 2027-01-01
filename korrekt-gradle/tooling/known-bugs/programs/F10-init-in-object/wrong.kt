package kb.f10
import korrekt.*

sealed class Sh
data class Ci(val r: Int) : Sh()
data object Bad : Sh() { init { require(1 > 2) } }
data class Re(val w: Int) : Sh()

// FALSE on the JVM: the init block of Bad runs when Bad is used for the first time, and its condition is false.
// use(), same(Ci(1)) and pick(Re(1)) throw ExceptionInInitializerError; pick(Ci(1)) is 1, because it never gets to Bad.
fun use(): Int { ensures { r: Int -> r == 1 }; val s: Sh = Bad; return 1 }
fun same(s: Sh): Boolean { ensures { r: Boolean -> !r || s == Bad }; return s == Bad }
fun pick(s: Sh): Int { ensures { r: Int -> r >= 1 }; return when (s) { is Ci -> 1; Bad -> 2; is Re -> 3 } }
