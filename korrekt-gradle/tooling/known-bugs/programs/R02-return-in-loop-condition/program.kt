package kb.r02
import korrekt.*

// TRUE on the JVM: the loop ends with i == 2, where the condition is false. f() is 8.
fun f(): Int {
    ensures { r: Int -> r == 8 }
    var i = 0
    while (if (i < 3) i < 2 else return 7) {
        invariant { 0 <= i && i <= 2 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}
