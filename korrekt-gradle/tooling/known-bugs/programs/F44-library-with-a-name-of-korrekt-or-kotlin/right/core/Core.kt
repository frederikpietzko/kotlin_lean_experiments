package kb.f44
import korrekt.*

// TRUE on the JVM: twice() is 1 and inc(1) is 2. These are korrekt's `parallel` and Kotlin's `let`.
fun twice(): Int {
    ensures { r: Int -> r == 1 }
    var n = 0
    return parallel({ n = n + 1; n }, { 0 }, { x: Int, y: Int -> x + y })
}

fun inc(x: Int): Int {
    requires { x in 0..10 }
    ensures { r: Int -> r == x + 1 }
    return x.let { it + 1 }
}
