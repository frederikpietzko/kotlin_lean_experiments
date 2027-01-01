package kb.c17
import korrekt.*

// TRUE on the JVM: count(5L) is 5. A loop over Long values is outside the subset; the answer has to be a refusal with a message.
fun count(n: Long): Long {
    requires { n >= 0L && n <= 10L }
    var s = 0L
    for (i in 0 until n) { s = s + 1L }
    return s
}
