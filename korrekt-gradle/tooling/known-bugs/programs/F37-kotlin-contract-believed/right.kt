package kb.f37
import korrekt.*

sealed class Shape
data class Circle(val r: Int) : Shape()
data class Square(val side: Int) : Shape()
data class Holder(val c: Circle)
data class Maybe(val c: Circle?)

// TRUE on the JVM, and proved today: a test that is one. hold(Square(1)) is 1, hold(Circle(2)) is 1, maybe(null) is 1.
fun hold(s: Shape): Int {
    ensures { r: Int -> r == 1 }
    if (s is Circle && s.r > 0) { val h = Holder(s); return 1 }
    return 1
}

fun assign(s: Shape): Int {
    ensures { r: Int -> r == 1 }
    var c = Circle(1)
    if (s is Circle) c = s
    return 1
}

fun maybe(s: Shape?): Int {
    ensures { r: Int -> r == 1 }
    if (s == null || s is Circle) { val m = Maybe(s); return 1 }
    return 1
}
