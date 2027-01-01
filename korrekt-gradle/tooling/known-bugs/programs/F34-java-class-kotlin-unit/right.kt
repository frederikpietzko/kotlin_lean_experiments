package kb.f34
import korrekt.*

fun nothing(x: Int) { ensures { x == x } }

// TRUE on the JVM: the same code with Kotlin's own Unit. one(1) is 1.
fun one(x: Int): Int {
    ensures { r: Int -> r == 1 }
    nothing(x)
    val u = Unit
    return 1
}
