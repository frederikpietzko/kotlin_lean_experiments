package kb.f31
import korrekt.*

sealed interface S
class Cell(var v: Int) : S
data object Nil : S

// TRUE on the JVM, and proved today: the classes of wrong.kt with functions that compare nothing.
// isCell(Cell(1)) is true, isCell(Nil) is false, kind(Cell(1)) is 1, kind(Nil) is 0.
// A fix that refuses the class refuses this file too.
fun isCell(s: S): Boolean {
    ensures { r: Boolean -> r == (s is Cell) }
    return s is Cell
}

fun kind(s: S): Int {
    ensures { r: Int -> r == 0 || r == 1 }
    return when (s) { is Cell -> 1; Nil -> 0 }
}
