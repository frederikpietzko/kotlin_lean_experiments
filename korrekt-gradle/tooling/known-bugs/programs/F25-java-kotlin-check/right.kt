package kb.f25
import korrekt.*

// TRUE on the JVM: the check and the require of Kotlin's own library. one(1) is 1, two(1) is 2.
fun one(x: Int): Int {
    requires { x > 0 }
    ensures { r: Int -> r == 1 }
    check(x > 0)
    return 1
}
fun two(x: Int): Int {
    requires { x > 0 }
    ensures { r: Int -> r == 2 }
    require(x > 0) { "x must be positive" }
    return 2
}
