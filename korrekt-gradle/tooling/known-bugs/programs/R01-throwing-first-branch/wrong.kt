package kb.r01
import korrekt.*

// FALSE on the JVM: without a `requires` the branch that throws can be taken. same(-1) throws IllegalStateException.
// `same` has to be unproved (at `error`, 6:43), and a clause that reads it must not be proved either.
fun same(x: Int): Int { return if (x < 0) error("negative") else x }

// FALSE on the JVM: twice(3) is 6, and the claim says 7.
fun twice(x: Int): Int { requires { x in 0..100 }; ensures { r: Int -> r == same(x) + x + 1 }; return x + x }
