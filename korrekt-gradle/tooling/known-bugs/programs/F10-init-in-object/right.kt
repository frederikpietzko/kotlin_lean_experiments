package kb.f10
import korrekt.*

// TRUE on the JVM: an object without an init block, and a class whose init block is checked where its constructor is called.
// use() is 1, pick(Re(1)) is 3, make(5) is 5.
sealed class Sh
data class Ci(val r: Int) : Sh() { init { require(r >= 0) } }
data object Dot : Sh()
data class Re(val w: Int) : Sh()

fun use(): Int { ensures { r: Int -> r == 1 }; val s: Sh = Dot; return 1 }
fun pick(s: Sh): Int { ensures { r: Int -> r >= 1 }; return when (s) { is Ci -> 1; Dot -> 2; is Re -> 3 } }
fun make(n: Int): Int { requires { n >= 0 }; ensures { r: Int -> r == n }; val c = Ci(n); return c.r }
