package kb.f36
import korrekt.*

// TRUE on the JVM: the Java class of this program is in a package of its own. other.run() is 1.
fun one(x: Int): Int {
    ensures { r: Int -> r == 1 }
    return 1
}
