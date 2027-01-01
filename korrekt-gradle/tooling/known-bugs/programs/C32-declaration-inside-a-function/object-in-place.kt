package kb.c32
import korrekt.*

// An object that is made in place. On the JVM inPlace(3) is 3.
// The Lean backend ends with an exception.
fun inPlace(x: Int): Int {
    ensures { r: Int -> r == x }
    val o = object { val a = x }
    return o.a
}
