package bank.core
import korrekt.*

/** A core that any translator can read, for the tests that exchange parts of the pipeline. */
fun twice(x: Int): Int {
    requires { x in 0..1000 }
    ensures { r: Int -> r == 2 * x }
    return x + x
}

fun todoHalf(x: Int): Int {
    requires { x in 0..1000 }
    ensures { r: Int -> r <= x }
    return x / 2
}

fun fourTimes(x: Int): Int {
    requires { x in 0..100 }
    ensures { r: Int -> r == 4 * x }
    return twice(twice(x))
}
