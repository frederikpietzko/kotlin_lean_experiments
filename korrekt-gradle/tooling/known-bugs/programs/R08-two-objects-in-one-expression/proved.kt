package kb.r08
import korrekt.*

class W(c: Int) { val x: Int = if (c > 0) c else 0 - c; var z: Int = 0 }

// TRUE on the JVM, and proved today: one object in the expression, and the two objects in a function with a body.
// one(-3) is 3, two(-3, 4) is 7.
fun one(k: Int): Int { requires { k in -100..100 }; return W(k).x }

fun two(k: Int, j: Int): Int {
    requires { k in -100..100 && j in -100..100 }
    ensures { r: Int -> r >= 0 }
    val a = W(k)
    val b = W(j)
    return a.x + b.x
}
