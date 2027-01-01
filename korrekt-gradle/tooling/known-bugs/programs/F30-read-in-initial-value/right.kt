package kb.f30
import korrekt.*

class Sub(k: Int) { val s: Int = k.let { var t = it; t - (t++) }; var z: Int = 0 }

// TRUE on the JVM: difference() is 0.
fun difference(): Int {
    ensures { r: Int -> r == 0 }
    val w = Sub(1)
    return w.s
}

// TRUE on the JVM, and proved today: the same expression in the body of a function. inBody(1) is 0.
fun inBody(k: Int): Int {
    requires { k in 0..100 }
    ensures { r: Int -> r == 0 }
    var t = k
    return t - (t++)
}
