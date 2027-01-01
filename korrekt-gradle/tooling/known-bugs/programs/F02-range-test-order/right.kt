package kb.f02
import korrekt.*

// TRUE on the JVM: the same code with what it really returns. inOrder() is 0.
fun inOrder(): Int {
    ensures { r: Int -> r == 0 }
    var x = 5
    return if (x-- in 0..x) 1 else 0
}
