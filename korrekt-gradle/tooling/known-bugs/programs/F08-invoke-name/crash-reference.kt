package kb.f08
import korrekt.*

// A function of the program named `invoke`, reached through a reference. On the JVM viaReference(3) is 42.
// The Lean backend ends with an internal error.
fun invoke(f: (Int) -> Int, x: Int): Int = 42
fun apply2(g: ((Int) -> Int, Int) -> Int, f: (Int) -> Int, x: Int): Int = g(f, x)

fun viaReference(x: Int): Int {
    requires { x in 0..10 }
    ensures { r: Int -> r == x + 1 }
    return apply2(::invoke, { a -> if (a in 0..10) a + 1 else 0 }, x)
}
