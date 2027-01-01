package kb.f39
import korrekt.*

sealed interface L
data object Nil : L
data class Cons(val head: Int, val tail: L) : L

// TRUE on the JVM, and proved today: an object of the core and Unit as statements. one() is 1, inWhen(0) is 1.
fun one(): Int { ensures { r: Int -> r == 1 }; Nil; return 1 }
fun inWhen(x: Int): Int { ensures { r: Int -> r == 1 }; when (x) { 0 -> Nil; else -> Unit }; return 1 }
