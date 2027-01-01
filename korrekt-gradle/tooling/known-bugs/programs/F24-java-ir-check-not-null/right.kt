package kb.f24
import korrekt.*

// TRUE on the JVM: sure(4) is 4.
fun sure(a: Int): Int {
    ensures { r: Int -> r == a }
    val x: Int? = a
    return x!!
}
