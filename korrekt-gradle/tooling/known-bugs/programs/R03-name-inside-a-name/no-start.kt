package kb.r03
import korrekt.*

// No value of S can be built: every case needs another one. This has to stay refused ("S has no case to start from").
sealed class S
data class N(val next: S) : S()
data class M(val a: S, val n: Int) : S()

fun one(s: S): Int { ensures { r: Int -> r == 1 }; return 1 }
