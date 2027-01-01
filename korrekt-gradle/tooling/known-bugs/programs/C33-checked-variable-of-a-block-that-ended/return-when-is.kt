package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }
sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val s: Int) : Shape

// The block with the `var` is the branch of one case of a `when` with `is` that is the value of `return`.
// TRUE on the JVM: byCase(Circle(1), 3) is 2, byCase(Square(1), 3) is 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun byCase(s: Shape, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 || r == 2 }
    return when (s) {
        is Circle -> { var m = Lim(1); m = Lim(2); m.v }
        is Square -> { var k = 0; for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }; k }
    }
}
