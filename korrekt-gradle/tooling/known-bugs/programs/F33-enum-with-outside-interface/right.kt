package kb.f33
import korrekt.*

enum class Color { RED, GREEN }

// TRUE on the JVM: an enum class without an interface. red() is 1.
fun red(): Int {
    ensures { r: Int -> r == 1 }
    val c = Color.RED
    return if (c == Color.RED) 1 else 0
}
