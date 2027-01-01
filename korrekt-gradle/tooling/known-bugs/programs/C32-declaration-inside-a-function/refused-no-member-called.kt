package kb.c32
import korrekt.*

// A class inside of a function whose constructor is called, and no member of it. On the JVM localOnly(3) is 3.
// Refused today, with a message that names a class of the compiler: "IrClassImpl is outside the core subset".
fun localOnly(x: Int): Int {
    ensures { r: Int -> r == x }
    class P(val a: Int)
    P(x)
    return x
}
