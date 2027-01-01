package kb.r05
import korrekt.*

// TRUE on the JVM: gap(2, 9) is 0. program.kt with the `if` as a part of a calculation; the measure is the same number.
fun gap(a: Int, b: Int): Int {
    requires { a >= 0 && b >= 0 && a <= 1000 && b <= 1000 }
    ensures { r: Int -> r == 0 }
    decreases { 1 + (if (a > b) a - b else b - a) }
    return if (a > b) gap(a - 1, b) else if (b > a) gap(a, b - 1) else 0
}
