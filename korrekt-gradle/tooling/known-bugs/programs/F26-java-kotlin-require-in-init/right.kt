package kb.f26
import korrekt.*

// TRUE on the JVM: the require of Kotlin's own library. positive(Pos(1)) is true, and Pos(-1) throws IllegalArgumentException.
data class Pos(val v: Int) { init { require(v > 0) } }

fun positive(p: Pos): Boolean {
    ensures { r: Boolean -> r }
    return p.v > 0
}
