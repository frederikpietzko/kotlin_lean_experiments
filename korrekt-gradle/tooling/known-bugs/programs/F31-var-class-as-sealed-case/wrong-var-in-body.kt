package kb.f31
import korrekt.*

sealed interface S
class Cell(k: Int) : S { var v: Int = k }
data object Nil : S

// FALSE on the JVM: the `var` is declared in the body of the class, and `==` still asks whether a and b are the same object.
// same() is false.
fun same(): Boolean {
    ensures { r: Boolean -> r }
    val a: S = Cell(1)
    val b: S = Cell(1)
    return a == b
}
