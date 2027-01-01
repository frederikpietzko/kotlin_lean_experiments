package kb.f44
import korrekt.*

// FALSE on the JVM: inc(1) is 3. The call is the one of the library next to the core, which runs the lambda twice.
fun inc(x: Int): Int {
    requires { x in 0..10 }
    ensures { r: Int -> r == x + 1 }
    return x.let { it + 1 }
}
