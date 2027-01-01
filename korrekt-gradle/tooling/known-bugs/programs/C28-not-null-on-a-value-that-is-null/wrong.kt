package kb.c28
import korrekt.*

// FALSE on the JVM: toVal(), toResult() and toArgument(1) throw NullPointerException. Each has to be unproved at its `null!!`.
fun toVal(): Int { ensures { r: Int -> r == 1 }; val x: Int = null!!; return 1 }
fun toResult(): Int { ensures { r: Int -> r == 1 }; return null!! }
fun toArgument(a: Int): Int { ensures { r: Int -> r == a }; return same(null!!) }
fun same(a: Int): Int { return a }
