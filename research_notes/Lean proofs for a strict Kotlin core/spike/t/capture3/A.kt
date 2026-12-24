package bank.core
import korrekt.*

enum class Option { some, none }
data class Int32(val v: Int)
data object True
fun max(a: Int, b: Int): Int {
    ensures { r: Int -> r >= a && r >= b && (r == a || r == b) }
    return if (a > b) a else b
}
fun pure(x: Int): Int = x
fun none(x: Int?): Boolean {
    ensures { r: Boolean -> r == (x == null) }
    return x == null
}
fun decide(a: Int, b: Int): Boolean { val r = a < b; return r }
fun upTo(n: Int): Int {
    requires { n <= 100 }
    ensures { r: Int -> r <= 100 }
    var c = 0
    for (i in 0 until n) { invariant { c <= i }; c++ }
    return max(c, 0)
}
