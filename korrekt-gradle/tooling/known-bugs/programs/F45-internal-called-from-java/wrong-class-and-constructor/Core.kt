package kb.f45
import korrekt.*

// Two more things that are `internal` in Kotlin and public in the class file (see ../wrong/Core.kt for a setter and a function).

// An internal class. In the class file the class is public, and so is its setter `setN(int)`: the setter itself is not internal.
internal class Pos(n: Int) {
    var n: Int = n
    init { require(this.n >= 0) }
}

// FALSE on the JVM for a caller in Java: app.Main.dist() is -1.
internal fun dist(@Borrow p: Pos): Int {
    ensures { r: Int -> r >= 0 }
    return p.n
}

class Acc(var balance: Int)

// An internal constructor that takes over two objects. In the class file it is `public Two(Acc, Acc)`, and Java hands one
// object over twice.
class Two internal constructor(internal val a: Acc, internal val b: Acc)

// FALSE on the JVM for a caller in Java: app.Main.zero() is 0.
fun zero(@Exclusive t: Two): Int {
    ensures { r: Int -> r == 1 }
    t.b.balance = 1
    t.a.balance = 0
    return t.b.balance
}
