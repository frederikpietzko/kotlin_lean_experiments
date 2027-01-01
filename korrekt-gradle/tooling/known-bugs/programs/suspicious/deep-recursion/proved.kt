package kb.suspicious
import korrekt.*

class Cell(var n: Int)

fun value(@Borrow c: Cell): Int = c.n

// TRUE on the JVM, and proved today: the claim about the result instead of the object. up(Cell(3)) is 4.
fun up(@Exclusive c: Cell): Int { requires { c.n in 0..1000 }; ensures { r: Int -> r == old(value(c)) + 1 }; c.n = c.n + 1; return c.n }
