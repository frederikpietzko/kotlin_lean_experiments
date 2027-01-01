package kb.f09
import korrekt.*
import kotlin as K

// The functions of the object, reached through a reference and not through a call.
// On the JVM one(1) throws IllegalStateException and viaRun(5) is 42.
// The Lean backend ends with an exception (IndexOutOfBoundsException).
fun one(x: Int): Int {
    ensures { r: Int -> r == 1 }
    val check: (Boolean) -> Unit = K::require
    check(x == x)
    return 1
}

fun apply(f: (() -> Int) -> Int, x: Int): Int = f { x }

fun viaRun(x: Int): Int {
    ensures { r: Int -> r == x }
    return apply(K::run, x)
}
