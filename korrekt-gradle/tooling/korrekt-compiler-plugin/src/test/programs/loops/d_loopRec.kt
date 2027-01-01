package bank.core

import korrekt.*

// A recursive call inside a loop. The Lean backend writes a model that Lean does not accept ("Could not prove ... to be monotone in
// its recursive calls"): an internal error for the whole file. Here the call is checked against the measure of the function.

/** A recursive call in a loop: the measure of the function is that of the start, in every round. */
fun tree(n: Int): Int {
    requires { n >= 0 && n <= 5 }
    ensures { r: Int -> r >= 0 && r <= 1000 }
    decreases { n }
    if (n == 0) return 1
    var s = 0
    for (i in 0 until 2) {
        invariant { 0 <= s && s <= 500 * i }
        val t = tree(n - 1)
        s = s + (if (t > 500) 500 else t)
    }
    return s
}

/** The same with a call that does not get smaller. */
fun treeWrong(n: Int): Int {
    requires { n >= 0 && n <= 5 }
    ensures { r: Int -> r >= 0 && r <= 1000 }
    decreases { n }
    if (n == 0) return 1
    var s = 0
    for (i in 0 until 2) {
        invariant { 0 <= s && s <= 500 * i }
        val t = treeWrong(n)
        s = s + (if (t > 500) 500 else t)
    }
    return s
}
