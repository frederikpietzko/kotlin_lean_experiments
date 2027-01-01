package kb.c05
import korrekt.*

class Account(val id: Int, var n: Int) {
    @Borrow fun mk(): (Int) -> Int = { x -> id }
}

// TRUE on the JVM: made() is 1.
fun made(): Int {
    ensures { r: Int -> r == 1 }
    val a = Account(1, 0)
    val g = a.mk()
    a.n = 5
    return g(0)
}

// FALSE on the JVM: madeWrong() is 1.
fun madeWrong(): Int {
    ensures { r: Int -> r == 5 }
    val a = Account(1, 0)
    val g = a.mk()
    a.n = 5
    return g(0)
}
