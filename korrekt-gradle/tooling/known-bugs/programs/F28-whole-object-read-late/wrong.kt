package kb.f28
import korrekt.*

class Counter(var n: Int)

// FALSE on the JVM: `c == null` is evaluated first, while c still holds an object; then the second operand sets c to null.
// was(1) is 0, was(0) is 1.
fun was(n: Int): Int {
    ensures { r: Int -> r == 1 }
    var c: Counter? = Counter(1)
    val same = (c == null) == (if (n > 0) { c = null; true } else false)
    return if (same) 1 else 0
}
