package kb.c12
import korrekt.*

// One `f!!(1)` in a clause. TRUE on the JVM: single({ it + 4 }) is 5. Proved today.
fun single(f: ((Int) -> Int)?): Int { requires { f != null }; ensures { r: Int -> r == f!!(1) }; return f!!(1) }
