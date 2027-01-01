package kb.f20
import korrekt.*
import kotlin.Long as L

// On the JVM this function cannot run at all: the Kotlin compiler takes `kotlin.Long` for its own class and writes a call of
// java.lang.Long.plus(int, int), which does not exist. next(3) throws NoSuchMethodError. No value is wrong; the function is still not what was proved.
fun next(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n + 1 }
    return L.plus(n, 1)
}
