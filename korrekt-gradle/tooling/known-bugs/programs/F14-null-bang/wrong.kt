package kb.f14
import korrekt.*

// FALSE on the JVM: `null!!` throws NullPointerException. claim(), used(3) and plain(1, 2) throw for every argument.
fun claim(): Int { ensures { r: Int -> r == 1 }; val x: Int? = null!!; return 1 }
fun used(a: Int): Int { ensures { r: Int -> r == 0 }; val x: Int? = null!!; return if (x == null) 0 else x }
fun plain(a: Int, b: Int): Int { val x: Int? = null!!; return 1 }
