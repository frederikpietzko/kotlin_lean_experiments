package kb.c34
import korrekt.*

// The function type names its parameter: `(x: Int) -> Int`. There is no clause at all.
// TRUE on the JVM: plain({ it + 1 }) is 2.
// The Lean backend ends with an internal error (Type mismatch; unexpected identifier).
fun plain(f: (x: Int) -> Int): Int = f(1)
