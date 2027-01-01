package kb.suspicious
import korrekt.*

class Cell(var n: Int)

fun value(@Borrow c: Cell): Int = c.n

// FALSE on the JVM: up(Cell(3)) makes 4 of 3, and the claim says 5.
fun up(@Exclusive c: Cell) { requires { c.n in 0..1000 }; ensures { value(c) == old(value(c)) + 2 }; c.n = c.n + 1 }
