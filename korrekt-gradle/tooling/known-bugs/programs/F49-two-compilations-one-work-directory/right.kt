package kb.f49
import korrekt.*

// TRUE on the JVM: next(1) is 3. The same package, the same name and the same contract as wrong.kt; only the body differs.
fun next(x: Int): Int {
    requires { x in 0..10 }
    ensures { r: Int -> r == x + 2 }
    return x + 2
}
