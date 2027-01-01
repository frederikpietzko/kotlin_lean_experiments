package kb.r12
import korrekt.*

// TRUE on the JVM, and proved today: a class that does not contain itself, and a function that changes nothing in an object of it.
class Cell(val id: Int, var n: Int)

fun rest(@Exclusive cell: Cell, times: Int) {
    decreases { times }
    if (times > 0) rest(@Exclusive cell, times - 1)
}

class Owner {
    private val cell: Cell = Cell(1, 2)
    private var calls: Int = 0

    @Exclusive fun use(): Int {
        ensures { r: Int -> r == old(calls) }
        val before = calls
        rest(@Exclusive cell, 3)
        if (calls < 1000) calls++
        return before
    }
}
