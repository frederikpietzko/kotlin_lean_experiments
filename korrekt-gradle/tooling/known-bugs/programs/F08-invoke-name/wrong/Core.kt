package kb.f08
import korrekt.*
import other.invoke

// FALSE on the JVM: other.invoke never calls its argument and returns 42. viaInvoke(5) is 42.
fun viaInvoke(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    return invoke({ it + 1 }, x)
}
