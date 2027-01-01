package kb.f15
import korrekt.*

// TRUE on the JVM: the same expression outside of a loop header is translated right today. sum(3) is 6.
fun sum(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n }
    var x = n
    val t = x + (x++)
    return t
}
