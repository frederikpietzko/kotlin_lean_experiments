package kb.r02
import korrekt.*

// FALSE on the JVM: f() is 7, not 8.
fun f(): Int {
    ensures { r: Int -> r == 8 }
    var i = 0
    while (if (i < 3) true else return 7) {
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}
