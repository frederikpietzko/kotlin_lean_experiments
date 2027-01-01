package h.objinit
import korrekt.*

// An `init` block in a case object runs on the JVM when the object is used for the first time, and no check of a proof stands
// for that. Both backends proved every function below, and every one of them throws on the JVM.
sealed class Sh
data class Ci(val r: Int) : Sh()
data object Bad : Sh() { init { require(1 > 2) } }
data class Re(val w: Int) : Sh()

// W: useBadF()
fun useBadF(): Int { ensures { r: Int -> r == 1 }; val s: Sh = Bad; return 1 }
// W: cmpBadF(Ci(1))
fun cmpBadF(s: Sh): Boolean { ensures { r: Boolean -> !r }; return s == Bad }
// W: whenF(Re(1)) >= 1
fun whenF(s: Sh): Int { ensures { r: Int -> r >= 1 }; return when (s) { is Ci -> 1; Bad -> 2; is Re -> 3 } }
// W: Bad == Bad
fun clauseBadF(a: Int): Int { ensures { r: Int -> Bad == Bad }; return 1 }
