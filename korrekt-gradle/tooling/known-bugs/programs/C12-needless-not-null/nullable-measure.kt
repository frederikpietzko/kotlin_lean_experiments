package kb.c12
import korrekt.*

// TRUE on the JVM: down(3) is 0. The measure is a nullable number.
fun down(x: Int?): Int {
    requires { x != null && x >= 0 }
    ensures { r: Int -> r == 0 }
    decreases { x }
    return if (x == null || x <= 0) 0 else down(x - 1)
}
