package kb.f45
import korrekt.*

// An internal class whose setter is private: Java code reaches the class and cannot assign the property.
internal class Pos(n: Int) {
    var n: Int = n
        private set
    init { require(this.n >= 0) }
}

// TRUE on the JVM: app.Main.dist() is 5.
internal fun dist(@Borrow p: Pos): Int {
    ensures { r: Int -> r >= 0 }
    return p.n
}
