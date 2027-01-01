package kb.r01
import korrekt.*

// TRUE on the JVM, and proved today: the same function with the branches the other way round. same(4) is 4, twice(4) is 8.
fun same(x: Int): Int { requires { x >= 0 }; return if (x >= 0) x else error("no") }
fun twice(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> r == 2 * x }; return same(x) + same(x) }
