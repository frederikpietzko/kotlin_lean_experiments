package kb.f47
import korrekt.*

// The same for a `@Trusted` function that is a parameter of a constructor.
data class Circle(val r: Int)
class Maker(@Trusted val make: (Int) -> Circle, var n: Int)

// FALSE on the JVM for a caller in Java: app.Main.use() is 2. `y == null` can never be true by the types.
fun use(@Borrow m: Maker): Int {
    ensures { r: Int -> r == 1 }
    val y: Circle? = m.make(0)
    return if (y == null) 2 else 1
}
