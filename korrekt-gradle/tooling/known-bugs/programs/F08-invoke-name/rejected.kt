package kb.f08
import korrekt.*

operator fun ((Int) -> Int)?.invoke(x: Int): Int = 42

fun make(): ((Int) -> Int)? {
    ensures { f: ((Int) -> Int)? -> f != null }
    return { x -> 5 }
}

// TRUE on the JVM: called() is 42. The Lean backend takes `make()(1)` for a call of the function value and rejects this
// (with a run that returns 5).
fun called(): Int {
    ensures { r: Int -> r == 42 }
    return make()(1)
}
