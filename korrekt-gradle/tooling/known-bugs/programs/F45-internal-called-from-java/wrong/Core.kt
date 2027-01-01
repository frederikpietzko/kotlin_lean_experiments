package kb.f45
import korrekt.*

// `internal` is a rule of the Kotlin compiler only. In the class file the setter is `public final void setN$main(int)` and the
// function is `public static final int half(int)`, and Java code of another module calls both (app/Main.java).
class Pos(n: Int) {
    var n: Int = n
        internal set
    init { require(this.n >= 0) }
}

// FALSE on the JVM for a caller in Java: app.Main.dist() is -1.
fun dist(@Borrow p: Pos): Int {
    ensures { r: Int -> r >= 0 }
    return p.n
}

// FALSE on the JVM for a caller in Java: app.Main.half() is -2. Nobody checks the `requires` of an internal function there.
internal fun half(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r >= 0 }
    return x / 2
}
