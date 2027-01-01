package kb.f33
import korrekt.*

// An enum class that is a function. On the JVM viaEnum() throws ArithmeticException (10 / 0).
// The Lean backend ends with an internal error (an enum constant where a function is wanted): no proof, and no message either.
enum class E : (Int) -> Int { A, B; final override fun invoke(p1: Int): Int { requires { p1 > 0 }; return 10 / p1 } }

fun ap(f: (Int) -> Int, x: Int): Int { ensures { r: Int -> r == f(x) }; return f(x) }

fun viaEnum(): Int {
    ensures { r: Int -> r == 77 }
    return ap(E.A, 0)
}
