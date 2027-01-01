package kb.c10
import korrekt.*

// TRUE on the JVM: the call of the function itself is never reached. never() is 1.
fun never(): Int { ensures { r: Int -> r == 1 }; decreases { 0 }; return if (1 > 2) never() else 1 }
