package kb.i03
import korrekt.*

// TRUE on the JVM: count() is 3. Two measures in a `while` loop are refused today, with a message that says the loop has none.
fun count(): Int {
    ensures { r: Int -> r == 3 }
    var i = 0
    while (i < 3) {
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        decreases { 5 - i }
        i = i + 1
    }
    return i
}
