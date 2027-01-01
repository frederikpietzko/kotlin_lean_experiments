package kb.r10
import korrekt.*

// FALSE on the JVM: taken(null) throws NullPointerException.
fun taken(x: Int?): Int {
    ensures { r: Int -> r == 0 }
    if (x == null) { var s = 0; for (k in x!! until 3) { s = s + 0 }; return s }
    return 0
}
