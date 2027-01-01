package kb.r03
import korrekt.*

// TRUE on the JVM: the only case holds its hierarchy behind a `?`, so N(null) is a value to start from. one(N(null)) is 1.
sealed class S
data class N(val next: S?) : S()

fun one(s: S): Int { ensures { r: Int -> r == 1 }; return 1 }
