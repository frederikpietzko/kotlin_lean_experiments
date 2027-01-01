package kb.r02
import korrekt.*

// TRUE on the JVM: the condition returns 7 when i gets to 3. f() is 7.
fun f(): Int {
    ensures { r: Int -> r == 7 }
    var i = 0
    while (if (i < 3) true else return 7) {
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}
