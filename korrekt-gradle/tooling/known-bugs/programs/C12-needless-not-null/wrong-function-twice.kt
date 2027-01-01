package kb.c12
import korrekt.*

// The same without `requires { f != null }`. NOT TRUE on the JVM: clauseNull(null) is 0, `r == 1` is false, and `f!!` throws.
// The Lean backend ends with an internal error today; after a fix this claim has to be unproved.
fun clauseNull(f: ((Int) -> Int)?): Int { ensures { r: Int -> r == 1 || f!!(1) == f!!(1) }; return 0 }
