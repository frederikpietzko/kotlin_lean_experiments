package kb.c30
import korrekt.*

class Button(var on: (Int) -> Int, var n: Int)

// TRUE on the JVM: kept() is 1. `b.on::invoke` is the function that b.on is where the reference stands.
fun kept(): Int {
    ensures { r: Int -> r == 1 }
    val b = Button({ x: Int -> 1 }, 0)
    val g = b.on::invoke
    b.on = { x: Int -> 2 }
    return g(0)
}

// FALSE on the JVM: keptWrong() is 1.
fun keptWrong(): Int {
    ensures { r: Int -> r == 2 }
    val b = Button({ x: Int -> 1 }, 0)
    val g = b.on::invoke
    b.on = { x: Int -> 2 }
    return g(0)
}
