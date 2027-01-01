package kb.f30
import korrekt.*

// The initial value reads t and then counts it up: t - (t++) is 1 - 1.
class Sub(k: Int) { val s: Int = k.let { var t = it; t - (t++) }; var z: Int = 0 }

// FALSE on the JVM: difference() is 0.
fun difference(): Int {
    ensures { r: Int -> r == 1 }
    val w = Sub(1)
    return w.s
}
