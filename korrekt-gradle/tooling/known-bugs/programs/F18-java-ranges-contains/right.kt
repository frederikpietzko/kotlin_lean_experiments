package kb.f18
import korrekt.*

// TRUE on the JVM: the range test of Kotlin's own library. inside(12) is 0.
fun inside(n: Int): Int {
    requires { n >= 10 && n <= 20 }
    ensures { r: Int -> r == 0 }
    return if (n in 0 until 10) 1 else 0
}
