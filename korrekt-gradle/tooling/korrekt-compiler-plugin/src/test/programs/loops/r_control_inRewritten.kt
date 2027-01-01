package bank.core
import korrekt.*

/** control_inOrder.kt with the value in front of "in" put into a val first: the order is the order of the statements. JVM: 0. */
fun inRewritten(): Int {
    ensures { r: Int -> r == 0 }
    var x = 5
    val t = x--
    return if (t in 0..x) 1 else 0
}

/** The same for the loop of control_forOrder.kt: the bounds are put into vals in the order in which Kotlin evaluates them. JVM: 10. */
fun forRewritten(): Int {
    ensures { r: Int -> r == 10 }
    var x = 0
    var s = 0
    val from = x
    val to = (x++) + 10
    for (i in from until to) {
        invariant { s == i }
        s = s + 1
    }
    return s
}
