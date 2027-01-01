package kb.i02
import korrekt.*

// `invariant` at the start of a lambda. On the JVM `invariant { }` does nothing: keep()(-5) is -5.
// The Lean backend accepts the clause and checks it nowhere.
fun keep(): (Int) -> Int = { x -> invariant { x > 0 }; x }
