package kb.f13
import korrekt.*

// TRUE on the JVM: `by` with a property of the constructor behind it. Kotlin keeps no extra field for it and runs no extra code.
// wrap() is 3.
sealed interface Sh
data class Ci(val r: Int) : Sh
data class Wrap(val inner: Ci) : Sh by inner

fun wrap(): Int { ensures { r: Int -> r == 3 }; val x = Wrap(Ci(3)); return x.inner.r }
