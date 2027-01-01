package kb.r04
import korrekt.*

sealed interface S
data class Only(val n: Int) : S

// TRUE on the JVM: value(Only(4)) is 4, isOnly(Only(4)) is true.
fun value(s: S): Int { ensures { r: Int -> s !is Only || r == s.n }; return when (s) { is Only -> s.n } }
fun isOnly(s: S): Boolean { ensures { r: Boolean -> r }; return s is Only }
