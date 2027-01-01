package kb.c26
import korrekt.*

// A case that contains its hierarchy behind a `?`, in a hierarchy where another case has an `init` check.
sealed interface Ex
data class Lit(val v: Int) : Ex { init { require(v >= 0) } }
data class Add(val l: Ex, val r: Ex?) : Ex

// TRUE on the JVM: every Lit has v >= 0. ex(Add(Lit(1), null)) is true.
fun ex(e: Ex): Boolean { ensures { r: Boolean -> r }; return when (e) { is Lit -> e.v >= 0; is Add -> true } }
// FALSE on the JVM: exWrong(Lit(0)) is false. This claim has to stay unproved.
fun exWrong(e: Ex): Boolean { ensures { r: Boolean -> r }; return e !is Lit || e.v > 0 }
