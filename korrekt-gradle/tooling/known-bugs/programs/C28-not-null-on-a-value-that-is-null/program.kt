package kb.c28
import korrekt.*

// TRUE on the JVM: the `null!!` is never reached. toVal(1) is 1, toResult(1) is 1.
// The value of `null!!` goes to a place that wants a value without null.
fun toVal(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; if (a <= 0) { val x: Int = null!!; return x }; return 1 }
fun toResult(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; if (a <= 0) return null!!; return 1 }
