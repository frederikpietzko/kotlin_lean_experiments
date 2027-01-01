package c
import korrekt.*

// A variable that a loop changes inside a scope function (`let`, `run`, `also`, a `repeat` in a `repeat`) is forgotten like any other:
// each of the first four claims says that it kept its value, and is false. `forgotten` (VprLoops.kt) reads the statement tree, and the
// frontend has written the body of such a lambda into the function before the translator sees it. If lambdas are ever translated in
// another way, an assignment that the tree of the loop does not show would make these claims provable.
// On the JVM (for 0, 1, 5): viaLet, viaRun, viaAlso, viaLetTrue, viaRunTrue n; viaRepeatInRepeat 2 * n.
fun viaLet(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var s = 0
    var k = 0
    while (k < n) { invariant { k <= n }; decreases { n - k }; k.let { s = s + 1 }; k = k + 1 }
    return s
}

fun viaRun(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var s = 0
    for (i in 0 until n) { run { s = s + 1 } }
    return s
}

fun viaAlso(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var s = 0
    for (i in 0 until n) { val d = i.also { s = s + 1 } }
    return s
}

fun viaRepeatInRepeat(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var s = 0
    repeat(n) { repeat(2) { s = s + 1 } }
    return s
}



// The same loops with what is true.
fun viaLetTrue(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    var k = 0
    while (k < n) { invariant { k <= n && s == k }; decreases { n - k }; k.let { s = s + 1 }; k = k + 1 }
    return s
}

fun viaRunTrue(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0 until n) { invariant { s == i }; run { s = s + 1 } }
    return s
}
