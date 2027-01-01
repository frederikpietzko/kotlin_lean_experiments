package kb.f45
import korrekt.*

// The same core with nothing that is `internal` and that Java code could call: the setter is private, and the internal function
// has `@JvmSynthetic`, which hides it from the Java compiler.
class Pos(n: Int) {
    var n: Int = n
        private set
    init { require(this.n >= 0) }
}

// TRUE on the JVM: app.Main.dist() is 5.
fun dist(@Borrow p: Pos): Int {
    ensures { r: Int -> r >= 0 }
    return p.n
}

@JvmSynthetic
internal fun half(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r >= 0 }
    return x / 2
}

// TRUE on the JVM: app.Main.quarter() is 2. The core itself calls the internal function, and proves its `requires` there.
fun quarter(x: Int): Int {
    ensures { r: Int -> r >= 0 }
    return if (x >= 0) half(half(x)) else 0
}
