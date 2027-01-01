package kb.c12
import korrekt.*

// One `f!!(1)` and one plain `f(1)` in a clause: the `!!` is needed, and the compiler writes a cast around the second `f`.
// TRUE on the JVM: onceTwice({ it }) is 0, and the clause holds (its second part is true).
// The Lean backend rejects it today, with no internal error: `cannot prove in onceTwice: ensures of onceTwice`. Not examined;
// see "Suspicious, not shown to be wrong".
fun onceTwice(f: ((Int) -> Int)?): Int { requires { f != null }; ensures { r: Int -> r == 1 || f!!(1) == f(1) }; return 0 }
