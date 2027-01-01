package kb.f26
import korrekt.*
import kotlin as K

// FALSE on the JVM: K.require of the Java class of this program does nothing, so Pos(-1) can be created by code outside the core.
// positive(Pos(-1)) is false.
data class Pos(val v: Int) { init { K.require(v > 0) } }

fun positive(p: Pos): Boolean {
    ensures { r: Boolean -> r }
    return p.v > 0
}
