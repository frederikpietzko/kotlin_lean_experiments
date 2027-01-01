package kb.f39
import korrekt.*
import other.Side
import other.Named

// FALSE on the JVM, all five: the statement `Side` reads the object, which runs its code.
// Each throws ExceptionInInitializerError (caused by IllegalStateException: boom).
fun one(): Int { ensures { r: Int -> r == 1 }; Side; return 1 }
fun inRun(): Int { ensures { r: Int -> r == 1 }; return run { Side; 1 } }
fun inRepeat(): Int { ensures { r: Int -> r == 1 }; repeat(3) { Side }; return 1 }
fun companion(): Int { ensures { r: Int -> r == 1 }; Named; return 1 }
fun inWhen(x: Int): Int { ensures { r: Int -> r == 1 }; when (x) { 0 -> Side; else -> Unit }; return 1 }
