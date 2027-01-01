package kb.c31
import korrekt.*

fun atOne(f: (Int) -> Int): Int { ensures { r: Int -> r == f(1) }; return f(1) }

// The same argument in code, not in a clause. On the JVM inCode({ 5 }) is 5.
// Refused today, with a message: "this function has the type …, but … is needed here; write a lambda that calls it".
fun inCode(f: (Int?) -> Int): Int {
    return atOne(f)
}
