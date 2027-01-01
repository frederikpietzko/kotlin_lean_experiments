package kb.c09
import korrekt.*

// TRUE on the JVM: down(3) is 0, and the measure is right: it is n while n > 0, and no call is made otherwise.
fun down(n: Int): Int {
    ensures { r: Int -> r == 0 }
    decreases { if (n > 0) n else 0 }
    return if (n <= 0) 0 else down(n - 1)
}
