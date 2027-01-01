package kb.c28
import korrekt.*

// `null!!` as the initial value of a property. On the JVM make(1) throws NullPointerException; other(3) is 3.
// The Lean backend ends with an internal error (Bad.mk none), also for `other`, which is true.
class Bad(k: Int) { val x: Int = null!!; var z: Int = k }

fun make(k: Int): Int {
    ensures { r: Int -> r == 0 }
    val b = Bad(k)
    return 0
}

fun other(k: Int): Int {
    ensures { r: Int -> r == k }
    return k
}
