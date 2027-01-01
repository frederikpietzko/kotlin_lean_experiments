package kb.f46
import korrekt.*

data class Name(val s: Int)

// @JvmField on a `val` is a final field: Java code can read it and cannot assign it.
class Box(@JvmField val name: Name, var n: Int)

// TRUE on the JVM: app.Main.read() is 1.
fun read(@Borrow b: Box): Int {
    ensures { r: Int -> r == b.name.s }
    return b.name.s
}

class Pos(@JvmField val n: Int, private var uses: Int) {
    init { require(n >= 0) }
}

// TRUE on the JVM: app.Main.dist() is 5.
fun dist(@Borrow p: Pos): Int {
    ensures { r: Int -> r >= 0 }
    return p.n
}
