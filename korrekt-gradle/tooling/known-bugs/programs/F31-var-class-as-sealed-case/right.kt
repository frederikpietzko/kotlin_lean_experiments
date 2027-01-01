package kb.f31
import korrekt.*

sealed interface S
data class Cell(val v: Int) : S
data object Nil : S
class Counter(var n: Int)

// TRUE on the JVM: a data class is compared by what is in it. same() is true, differ() is false.
fun same(): Boolean {
    ensures { r: Boolean -> r }
    val a: S = Cell(1)
    val b: S = Cell(1)
    return a == b
}

fun differ(): Boolean {
    ensures { r: Boolean -> !r }
    val a: S = Cell(1)
    val b: S = Nil
    return a == b
}

// TRUE on the JVM: a class with a `var` that is no case of a hierarchy, compared by its property. sameCount() is true.
fun sameCount(): Boolean {
    ensures { r: Boolean -> r }
    val a = Counter(1)
    val b = Counter(1)
    return a.n == b.n
}
