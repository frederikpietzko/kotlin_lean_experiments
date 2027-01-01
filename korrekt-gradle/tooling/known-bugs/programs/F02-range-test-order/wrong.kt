package kb.f02
import korrekt.*

// FALSE on the JVM: the value in front of `in` is evaluated first (5, x becomes 4), then the range is 0..4. 5 is not in it: inOrder() is 0.
fun inOrder(): Int {
    ensures { r: Int -> r == 1 }
    var x = 5
    return if (x-- in 0..x) 1 else 0
}
