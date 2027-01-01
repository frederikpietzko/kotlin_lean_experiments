package kb.r07
import korrekt.*

fun half(x: Int): Int { requires { x != 0 }; return 10 / x }

// FALSE on the JVM: viaRun(0) throws ArithmeticException. The call inside `run` has to be checked: `requires of half`.
fun viaRun(x: Int): Int { ensures { r: Int -> r == 2 }; val u: Unit = run { half(x) }; return 2 }
