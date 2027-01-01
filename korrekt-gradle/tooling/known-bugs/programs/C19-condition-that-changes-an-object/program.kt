package kb.c19
import korrekt.*

class Flag(var on: Boolean)

/** Returns what the flag was, and turns it over. */
fun step(@Exclusive f: Flag): Boolean {
    ensures { r: Boolean -> r == old(f.on) && f.on == !old(f.on) }
    val r = f.on
    f.on = !f.on
    return r
}

// TRUE on the JVM: spin(Flag(true)) is 1. Round 1: step gives true, budget becomes 1. Then step gives false, and the loop ends.
fun spin(@Exclusive f: Flag): Int {
    requires { f.on }
    ensures { r: Int -> 0 <= r && r <= 2 }
    var budget = 2
    while (step(@Exclusive f) && budget > 0) {
        invariant { budget in 0..2 }
        decreases { budget }
        budget = budget - 1
    }
    return budget
}
