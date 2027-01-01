package kb.f14
import korrekt.*

// TRUE on the JVM: `null!!` that is never reached, and `!!` on a value that is not null. behind(1) is 1, sure(4) is 4.
fun behind(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; if (a <= 0) { val x: Int? = null!!; return 2 }; return 1 }
fun sure(a: Int): Int { ensures { r: Int -> r == a }; val x: Int? = a; return x!! }
