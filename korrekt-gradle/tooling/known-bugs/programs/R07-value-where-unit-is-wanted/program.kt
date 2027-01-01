package kb.r07
import korrekt.*

fun one(): Int { return 1 }

// TRUE on the JVM: the block of `run` ends with a value of the type Int where Unit is wanted. Kotlin drops the value.
// viaRun() returns Unit. The program has no `as`.
fun viaRun(): Int { ensures { r: Int -> r == 2 }; val u: Unit = run { one() }; return 2 }
