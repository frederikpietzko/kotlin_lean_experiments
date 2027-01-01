@file:Suppress("CONFLICTING_JVM_DECLARATIONS")
package kb.f38
import korrekt.*

// FALSE on the JVM: the class of this file has two methods one(I)I, and the JVM does not load it.
// one(0) and two(0) throw ClassFormatError.
fun one(x: Int): Int {
    ensures { r: Int -> r == 1 }
    return 1
}

@JvmName("one")
fun two(x: Int): Int {
    ensures { r: Int -> r == 2 }
    return 2
}
