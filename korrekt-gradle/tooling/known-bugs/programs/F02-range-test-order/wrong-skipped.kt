package kb.f02
import korrekt.*

// FALSE on the JVM: 9 <= 5 is false, so the upper bound `x++` is never evaluated, and x stays 5. skipped() is 5. The claim says 6.
fun skipped(): Int {
    ensures { r: Int -> r == 6 }
    var x = 5
    val inside = x in 9..(x++)
    return x
}
