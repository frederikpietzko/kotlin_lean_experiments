package kb.f32
import korrekt.*

sealed class Shape { protected open val k: Int get() = 1; val twice: Int get() = k * 2 }
data class Square(val s: Int) : Shape() { override val k: Int get() = 5 }

// FALSE on the JVM: `twice` is final, and the `k` that it reads is the one of the case. double(Square(1)) is 10.
fun double(s: Shape): Int {
    ensures { r: Int -> r == 2 }
    return s.twice
}
