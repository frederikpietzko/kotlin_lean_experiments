package kb.c09
import korrekt.*

// The measure 7 never gets smaller, so the function must stay unproved (it does end on the JVM: down(3) is 0).
fun down(n: Int): Int {
    decreases { 7 }
    return if (n <= 0) 0 else down(n - 1)
}
