package kb.f31
import korrekt.*

sealed interface S
class Cell(var v: Int) : S
data object Nil : S
data class Wrapper(val s: S)
sealed class T
class Tick(var n: Int) : T()
data class Tock(val n: Int) : T()

// FALSE on the JVM, all four: each compares two objects of a class without `equals`. Each returns false.
fun wrapped(): Boolean {
    ensures { r: Boolean -> r }
    return Wrapper(Cell(1)) == Wrapper(Cell(1))
}

fun nullable(): Boolean {
    ensures { r: Boolean -> r }
    val a: S? = Cell(1)
    val b: S? = Cell(1)
    return a == b
}

fun underSealedClass(): Boolean {
    ensures { r: Boolean -> r }
    val a: T = Tick(1)
    val b: T = Tick(1)
    return a == b
}

fun equal(a: S, b: S): Boolean = a == b

fun viaCall(): Boolean {
    ensures { r: Boolean -> r }
    return equal(Cell(1), Cell(1))
}
