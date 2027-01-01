package c
import korrekt.*

// Variables with one name in and around loops. `forgotten` (VprLoops.kt) goes by the names of the variables in the statement tree: it
// is right only as long as every declaration has a name of its own there. If two declarations ever shared one, the loop of `shadowBody`
// would not forget the outer x (the round declares "it"), and `shadowBodyWrong` would be proved. On the JVM (for 0, 1, 2,
// 5, 10): shadowCounter n * 100 + 7, shadowBody 5 + n, shadowNested 3 * n, sameCounter 2 * n, unused n, twice 3 * n.

// The loop variable has the name of a variable around the loop.
fun shadowCounter(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n * 100 + 7 }
    val i = 7
    var s = 0
    for (i in 0 until n) { invariant { s == i }; s = s + 1 }
    return s * 100 + i
}

fun shadowCounterWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n * 100 + n }
    val i = 7
    var s = 0
    for (i in 0 until n) { invariant { s == i }; s = s + 1 }
    return s * 100 + i
}

// The body assigns the variable around the loop, and then declares one with its name.
fun shadowBody(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 5 + n }
    var x = 5
    var k = 0
    while (k < n) {
        invariant { k <= n && x == 5 + k }
        decreases { n - k }
        x = x + 1
        var x = 1
        x = x + 40
        k = k + x - 40
    }
    return x
}

fun shadowBodyWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 5 }
    var x = 5
    var k = 0
    while (k < n) {
        invariant { k <= n }
        decreases { n - k }
        x = x + 1
        var x = 1
        x = x + 40
        k = k + x - 40
    }
    return x
}

// The same with a loop in a loop: the inner loop declares the name, the outer loop assigns the outer variable behind it.
fun shadowNested(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 3 * n }
    var x = 0
    for (a in 0 until n) {
        invariant { x == 3 * a }
        for (b in 0 until 2) {
            invariant { b <= 2 }
            var x = b
            x = x + 1
        }
        x = x + 3
    }
    return x
}

fun shadowNestedWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var x = 0
    for (a in 0 until n) {
        for (b in 0 until 2) {
            var x = b
            x = x + 1
        }
        x = x + 3
    }
    return x
}

// A loop variable that nothing reads.
fun unused(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r >= 0 }
    var s = 0
    for (_ in 0 until n) { invariant { s >= 0 && s <= 100 }; if (s < 50) s = s + 1 }
    return s
}

fun unusedWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var s = 0
    for (_ in 0 until n) { invariant { s >= 0 && s <= 100 }; if (s < 50) s = s + 1 }
    return s
}

// Two loops, one behind the other, with the same names for the counter and for a variable of the body.
fun twice(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 3 * n }
    var s = 0
    for (i in 0 until n) { invariant { s == i }; val d = 1; s = s + d }
    for (i in 0 until n) { invariant { s == n + 2 * i }; val d = 2; s = s + d }
    return s
}

fun twiceWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    for (i in 0 until n) { invariant { s == i }; val d = 1; s = s + d }
    for (i in 0 until n) { invariant { s == n + 2 * i }; val d = 2; s = s + d }
    return s
}

// A loop in a loop, and both counters have one name.
fun sameCounter(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == 2 * i }
        val o = i
        for (i in 0 until 2) { invariant { s == 2 * o + i }; s = s + 1 }
    }
    return s
}

fun sameCounterWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == 2 * i }
        val o = i
        for (i in 0 until 2) { invariant { s == 2 * o + i }; s = s + 1 }
    }
    return s
}
