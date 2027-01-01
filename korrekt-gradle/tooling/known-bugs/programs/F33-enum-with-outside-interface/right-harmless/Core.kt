package kb.f33
import korrekt.*
import other.Named

enum class Color : Named { RED, GREEN }

// TRUE on the JVM, and proved today: the interface has no code. red() is 1.
// A fix that refuses every enum class with an interface from outside of the core refuses this program too.
fun red(): Int {
    ensures { r: Int -> r == 1 }
    val c = Color.RED
    return if (c == Color.RED) 1 else 0
}
