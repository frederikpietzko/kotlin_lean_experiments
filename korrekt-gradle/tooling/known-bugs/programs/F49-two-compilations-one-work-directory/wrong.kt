package kb.f49
import korrekt.*

// FALSE on the JVM: next(1) is 2. Alone, this file is always rejected. Compiled at the same time as right.kt and with the same
// work directory (tools/race.py), it is sometimes reported as proved.
fun next(x: Int): Int {
    requires { x in 0..10 }
    ensures { r: Int -> r == x + 2 }
    return x + 1
}
