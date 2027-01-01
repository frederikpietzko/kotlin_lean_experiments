package kb.f31
import korrekt.*

sealed interface S
class Cell(var v: Int) : S
data object Nil : S

// FALSE on the JVM: Cell has no `equals` of its own, so `==` asks whether a and b are the same object. same() is false.
fun same(): Boolean {
    ensures { r: Boolean -> r }
    val a: S = Cell(1)
    val b: S = Cell(1)
    return a == b
}
