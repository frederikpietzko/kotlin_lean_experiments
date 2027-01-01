package kb.f05
import korrekt.*

// TRUE on the JVM: the four constants of Kotlin's own Int and Long.
fun maxInt(): Int { ensures { r: Int -> r == 2147483647 }; return Int.MAX_VALUE }
fun minInt(): Int { ensures { r: Int -> r == -2147483647 - 1 }; return Int.MIN_VALUE }
fun maxLong(): Long { ensures { r: Long -> r == 9223372036854775807L }; return Long.MAX_VALUE }
fun minLong(): Long { ensures { r: Long -> r == -9223372036854775807L - 1L }; return Long.MIN_VALUE }
fun below(x: Int): Boolean { ensures { r: Boolean -> r }; return x <= Int.MAX_VALUE }
