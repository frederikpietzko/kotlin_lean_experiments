package kb.f06
import korrekt.*

fun compareTo(a: Int, b: Int): Int { return 0 }

// TRUE on the JVM: never(1, 2) is false for every pair, because this compareTo is always 0.
fun never(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> !r }
    return compareTo(x, y) < 0
}

// TRUE on the JVM: the compareTo of Kotlin's own Int and Long.
fun less(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return x.compareTo(y) < 0
}

fun lessLong(x: Long, y: Long): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return x.compareTo(y) < 0
}
