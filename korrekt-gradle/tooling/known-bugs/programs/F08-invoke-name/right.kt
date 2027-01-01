package kb.f08
import korrekt.*

// TRUE on the JVM: the real calls of a function value. direct(5) is 6, named(5) is 6, spelled(5) is 6.
fun direct(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    return { y: Int -> y + 1 }(x)
}

fun named(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    val next = { y: Int -> y + 1 }
    return next(x)
}

fun spelled(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    val next = { y: Int -> y + 1 }
    return next.invoke(x)
}
