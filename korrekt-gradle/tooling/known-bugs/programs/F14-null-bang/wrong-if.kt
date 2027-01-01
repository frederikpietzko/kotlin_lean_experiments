package kb.f14
import korrekt.*

data class Box(val v: Int)

// FALSE on the JVM: both values of the `if` are null, so `!!` throws NullPointerException. viaIf(0) and viaIf(1) throw.
fun viaIf(a: Int): Int { ensures { r: Int -> r == 1 }; val b: Box? = (if (a > 0) null else null)!!; return 1 }
