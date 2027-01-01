package kb.c12
import korrekt.*

// `f!!` twice in one clause, for a function value that may be null and is known not to be.
// TRUE on the JVM: twoTimes({ it }) is 0, and the clause holds (its second part is true).
// The Lean backend ends with an internal error (Type of v is not known; Application type mismatch).
fun twoTimes(f: ((Int) -> Int)?): Int { requires { f != null }; ensures { r: Int -> r == 1 || f!!(1) == f!!(1) }; return 0 }
