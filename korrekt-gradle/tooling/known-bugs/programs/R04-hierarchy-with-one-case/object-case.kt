package kb.r04
import korrekt.*

sealed interface One
data object Lone : One

// TRUE on the JVM: the only case is an object. isLone(Lone) is true, pick(Lone) is 1.
fun isLone(o: One): Boolean { ensures { r: Boolean -> r }; return o == Lone }
fun pick(o: One): Int { ensures { r: Int -> r == 1 }; return when (o) { Lone -> 1 } }
