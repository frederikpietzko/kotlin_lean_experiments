package kb.c32
import korrekt.*

// A function inside of a function. On the JVM localFun(3) is 3.
// Refused today: "IrFunctionImpl is outside the core subset".
fun localFun(x: Int): Int {
    ensures { r: Int -> r == x }
    fun same(a: Int): Int = a
    return same(x)
}
