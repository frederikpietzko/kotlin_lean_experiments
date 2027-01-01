package kb.f30
import korrekt.*

// TRUE on the JVM, and proved today: an initial value with a local variable that is changed in a statement of its own.
// These have to stay proved. twice() is 12.
class Twice(k: Int) { val s: Int = k.let { var t = it; t = t + 1; t * 2 }; var z: Int = 0 }

fun twice(): Int {
    ensures { r: Int -> r == 12 }
    val w = Twice(5)
    return w.s
}
