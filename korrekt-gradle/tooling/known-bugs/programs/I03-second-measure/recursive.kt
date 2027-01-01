package kb.i03
import korrekt.*

// TRUE on the JVM: down(3) is 0. Two measures in a recursive function are refused today, with a message that says it has none.
fun down(n: Int): Int {
    requires { n >= 0 }
    ensures { r: Int -> r == 0 }
    decreases { n }
    decreases { n + 1 }
    return if (n == 0) 0 else down(n - 1)
}
