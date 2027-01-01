package kb.c37
import korrekt.*

class Box(val v: Int, var w: Int)

// The same with a `val` whose type is a class with a `var`. TRUE on the JVM: unusedObject(3) is 3.
fun unusedObject(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r == x }
    if (x < 0) { val b: Box = error("no") }
    return x
}

// FALSE on the JVM: unusedObjectWrong(-1) throws IllegalStateException.
fun unusedObjectWrong(x: Int): Int {
    ensures { r: Int -> r == x }
    if (x < 0) { val b: Box = error("no") }
    return x
}
