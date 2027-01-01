package kb.f09
import korrekt.*

// TRUE on the JVM: the scope functions of Kotlin's own library. viaRun(5) is 5, viaLet(5) is 6, viaAlso(5) is 5.
fun viaRun(x: Int): Int {
    ensures { r: Int -> r == x }
    return run { x }
}

fun viaLet(x: Int): Int {
    requires { x < 100 }
    ensures { r: Int -> r == x + 1 }
    return x.let { it + 1 }
}

fun viaAlso(x: Int): Int {
    ensures { r: Int -> r == x }
    var seen = 0
    return x.also { seen = it }
}
