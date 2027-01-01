package kb.c13
import korrekt.*

data class Box(val v: Int)

// TRUE on the JVM: with a > 0 the value is never null. boxed(3) is 3.
fun boxed(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == a }; return (if (a > 0) Box(a) else null)!!.v }
// FALSE on the JVM: boxedWrong(0) throws NullPointerException.
fun boxedWrong(a: Int): Int { ensures { r: Int -> r == a }; return (if (a > 0) Box(a) else null)!!.v }
