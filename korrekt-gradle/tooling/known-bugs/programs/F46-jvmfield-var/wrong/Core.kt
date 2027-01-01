package kb.f46
import korrekt.*

data class Name(val s: Int)

// A property with @JvmField is a public field of its class. Java code assigns it without the setter: without Kotlin's null check,
// past the init check, and whatever the visibility of the setter is (app/Main.java).
class Box(@JvmField var name: Name, var n: Int)

// FALSE on the JVM for a caller in Java: app.Main.read() throws NullPointerException, in code that is proved to return.
fun read(@Borrow b: Box): Int {
    ensures { r: Int -> r == b.name.s }
    return b.name.s
}

class Pos(@JvmField internal var n: Int) {
    init { require(n >= 0) }
}

// FALSE on the JVM for a caller in Java: app.Main.dist() is -1.
fun dist(@Borrow p: Pos): Int {
    ensures { r: Int -> r >= 0 }
    return p.n
}
