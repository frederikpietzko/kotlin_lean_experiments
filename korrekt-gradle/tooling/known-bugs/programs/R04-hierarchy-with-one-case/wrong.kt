package kb.r04
import korrekt.*

sealed interface S
data class Only(val n: Int) : S

// FALSE on the JVM: valueWrong(Only(4)) is 4, and the claim says 0. notOnlyWrong(Only(4)) is true, and the claim says false.
fun valueWrong(s: S): Int { ensures { r: Int -> r == 0 }; return when (s) { is Only -> s.n } }
fun notOnlyWrong(s: S): Boolean { ensures { r: Boolean -> !r }; return s is Only }
