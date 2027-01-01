@file:Suppress("unused")
package kb.f38
import korrekt.*

// TRUE on the JVM, and proved today: warnings can be switched off, and names that are none of the compiler. one(5) is 1.
@Suppress("UNUSED_VARIABLE", "warnings", "MemberVisibilityCanBePrivate")
fun one(a: Int): Int {
    ensures { r: Int -> r == 1 }
    @Suppress("NAME_SHADOWING") val a = 1
    return a
}
