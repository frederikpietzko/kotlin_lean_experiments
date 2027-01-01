package kb.f42
import korrekt.*

data class Box(val v: Int)

// Java can hand over null where the type says Box. The compiled function starts with a check that throws then, unless the
// compiler option -Xno-param-assertions leaves the check out.
// FALSE on the JVM with that option: other.Caller.isNull(), which is CoreKt.isNull(null) in Java, is true.
fun isNull(b: Box): Boolean {
    ensures { r: Boolean -> !r }
    val x: Box? = b
    return x == null
}
