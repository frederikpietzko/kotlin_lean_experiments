package kb.c34
import korrekt.*

// The name of the function has a quote in it (the Kotlin compiler warns, for Windows, and accepts it).
// TRUE on the JVM: `say "hi"`(3) is 3.
// The Lean backend ends with an internal error (Type mismatch).
fun `say "hi"`(x: Int): Int {
    ensures { r: Int -> r == x }
    return x
}
