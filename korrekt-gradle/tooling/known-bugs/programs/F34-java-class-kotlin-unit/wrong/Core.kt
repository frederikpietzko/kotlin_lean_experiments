package kb.f34
import korrekt.*

fun nothing(x: Int) { ensures { x == x } }

// FALSE on the JVM: `kotlin.Unit` is the Java class of this program here, and reading its INSTANCE runs its static code.
// one(1) throws ExceptionInInitializerError.
fun one(x: Int): Int {
    ensures { r: Int -> r == 1 }
    nothing(x)
    val u = Unit
    return 1
}
