package kb.f07
import korrekt.*

// TRUE on the JVM: the contains of Kotlin's own ranges.
fun inside(x: Long): Boolean {
    ensures { r: Boolean -> r == (x >= 1L && x <= 10L) }
    return x in 1L..10L
}

fun insideInt(x: Int): Boolean {
    ensures { r: Boolean -> r == (x >= 1 && x < 10) }
    return x in 1 until 10
}

fun outside(x: Int): Boolean {
    ensures { r: Boolean -> r == (x < 1 || x > 10) }
    return x !in 1..10
}
