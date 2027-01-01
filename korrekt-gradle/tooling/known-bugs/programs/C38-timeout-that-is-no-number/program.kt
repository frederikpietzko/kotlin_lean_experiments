package kb.c38
import korrekt.*

// TRUE on the JVM: inc(1) is 2. The program is only here to have something to compile: the error is in a setting of korrekt.
fun inc(x: Int): Int {
    requires { x < 100 }
    ensures { r: Int -> r == x + 1 }
    return x + 1
}
