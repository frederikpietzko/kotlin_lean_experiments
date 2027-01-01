package kb.f36
import korrekt.*

// The compiler puts this function into a class kb.f36.CoreKt. The program has a Java class with that name too.
// FALSE on the JVM when the Java class is the one that is loaded: other.run(), which calls one(0), is 2.
fun one(x: Int): Int {
    ensures { r: Int -> r == 1 }
    return 1
}
