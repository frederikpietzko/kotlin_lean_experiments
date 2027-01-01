package kb.f31
import korrekt.*

enum class One { A }
sealed interface U
class Solo(var o: One) : U

// FALSE on the JVM: two objects. single() is false.
// The Lean backend ends with an internal error (a lemma that it writes for the hierarchy does not check).
fun single(): Boolean {
    ensures { r: Boolean -> r }
    val a: U = Solo(One.A)
    val b: U = Solo(One.A)
    return a == b
}
