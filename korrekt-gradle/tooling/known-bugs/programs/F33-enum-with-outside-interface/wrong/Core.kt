package kb.f33
import korrekt.*
import other.Named

enum class Color : Named { RED, GREEN }

// FALSE on the JVM: the first use of Color runs the code of the companion of Named, which throws.
// red() throws ExceptionInInitializerError.
fun red(): Int {
    ensures { r: Int -> r == 1 }
    val c = Color.RED
    return if (c == Color.RED) 1 else 0
}
