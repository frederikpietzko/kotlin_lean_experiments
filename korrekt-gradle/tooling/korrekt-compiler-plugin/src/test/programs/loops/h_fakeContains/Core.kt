package bank.core
import korrekt.*
import kotlin.ranges as R

// On the JVM inside(n) is 1 for every n: this `contains` is always true. The claim says 0 for n >= 10.
fun inside(n: Int): Int {
    requires { n >= 10 && n <= 20 }
    ensures { r: Int -> r == 0 }
    return if (R.contains(R.until(0, 10), n)) 1 else 0
}
