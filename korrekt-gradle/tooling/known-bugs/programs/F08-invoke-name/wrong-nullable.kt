package kb.f08
import korrekt.*

// An extension `invoke` for a function value that may be null: Kotlin calls it where the value has the nullable type.
operator fun ((Int) -> Int)?.invoke(x: Int): Int = 42

fun make(): ((Int) -> Int)? {
    ensures { f: ((Int) -> Int)? -> f != null && f(1) == 5 }
    return { x -> 5 }
}

// FALSE on the JVM: `make()(1)` calls the extension, not the function value. called() is 42.
fun called(): Int {
    ensures { r: Int -> r == 5 }
    return make()(1)
}
