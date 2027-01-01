package kb.c28
import korrekt.*

// FALSE on the JVM: known(null) throws NullPointerException; known(3) is 1. It has to be unproved at the `!!` (5:88).
fun known(x: Int?): Int { ensures { r: Int -> r == 1 }; if (x == null) { val y: Int? = x!!; return 1 }; return 1 }
