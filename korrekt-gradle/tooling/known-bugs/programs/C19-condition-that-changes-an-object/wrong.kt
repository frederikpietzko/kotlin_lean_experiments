package kb.c19
import korrekt.*

class Flag(var on: Boolean)

fun step(@Exclusive f: Flag): Boolean {
    ensures { r: Boolean -> r == old(f.on) && f.on == !old(f.on) }
    val r = f.on
    f.on = !f.on
    return r
}

// FALSE on the JVM: spin(Flag(true)) calls step twice, so f.on is true again at the end. The claim says it is false.
// It has to stay unproved after a fix (17:25, ensures of spin).
fun spin(@Exclusive f: Flag): Int {
    requires { f.on }
    ensures { r: Int -> !f.on }
    var budget = 2
    while (step(@Exclusive f) && budget > 0) {
        invariant { budget in 0..2 }
        decreases { budget }
        budget = budget - 1
    }
    return budget
}
