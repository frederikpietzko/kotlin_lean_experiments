package kb.f23
import korrekt.*

// TRUE on the JVM: five() is 5, wide(7) is 7.
fun five(): Long {
    ensures { r: Long -> r == 5L }
    return 5.toLong()
}
fun wide(n: Int): Long {
    ensures { r: Long -> r == n.toLong() }
    return n.toLong()
}
