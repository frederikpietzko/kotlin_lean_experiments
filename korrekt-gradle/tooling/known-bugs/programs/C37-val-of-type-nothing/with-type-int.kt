package kb.c37
import korrekt.*

// The same with a `val` of the type Int that is never read. TRUE on the JVM: unused(3) is 3.
fun unused(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r == x }
    if (x < 0) { val n: Int = error("no") }
    return x
}

// TRUE on the JVM: used(3) is 3. Here the `val` is read, and the program is proved today.
fun used(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r == x }
    if (x < 0) { val n: Int = error("no"); return n }
    return x
}
