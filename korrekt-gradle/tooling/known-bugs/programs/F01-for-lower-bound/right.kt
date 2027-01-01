package kb.f01
import korrekt.*

// TRUE on the JVM: the same loop with what it really does. rounds() is 10.
fun rounds(): Int {
    ensures { r: Int -> r == 10 }
    var x = 0
    var s = 0
    for (i in x until (x++) + 10) {
        invariant { s == i }
        s = s + 1
    }
    return s
}
