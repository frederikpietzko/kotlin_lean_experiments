import korrekt.*

// No package line. TRUE on the JVM: twice(4) is 8.
fun twice(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == 2 * x }
    return x + x
}
