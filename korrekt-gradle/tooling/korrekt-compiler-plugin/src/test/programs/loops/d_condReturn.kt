package bank.core

import korrekt.*

// `return` in the condition of a `while` loop, behind its first branch. The Lean translator looks for the `return`s of a loop in its
// body only, so this one stays a `return` inside Lean's loop, where the rule for the loop knows nothing but the invariant about the
// value that leaves. The Lean backend rejects the true functions of this file, and the wrong ones for more than the claim that is
// wrong: its `obligation` is the exit fact, asked for at the `return`. Here the `return` ends the function
// like any other: its value is checked against the `ensures` there, and the exit fact where the condition is false.
// `JVM:` says what the function returns there.
// A `return` in the first branch makes the exit fact false in both backends: l_cond.kt.

/** JVM: 8. The loop ends by its condition at i == 2. */
fun condReturnSecond(a: Int): Int {
    ensures { r: Int -> r == 8 }
    var i = 0
    while (if (i < 3) i < 2 else return 7) {
        invariant { 0 <= i && i <= 2 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 7. The loop ends by the `return` only. */
fun condReturnAlways(a: Int): Int {
    ensures { r: Int -> r == 7 }
    var i = 0
    while (if (i < 3) true else return 7) {
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 8. */
fun condReturnEither(a: Int): Int {
    ensures { r: Int -> r == 7 || r == 8 }
    var i = 0
    while (if (i < 3 || a > 0) i < 2 else return 7) {
        invariant { 0 <= i && i <= 2 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 7. */
fun condReturnAlwaysWrong(a: Int): Int {
    ensures { r: Int -> r == 8 }
    var i = 0
    while (if (i < 3) true else return 7) {
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 8 for a > 0, else 7. */
fun condReturnEitherWrong(a: Int): Int {
    ensures { r: Int -> r == 8 }
    var i = 0
    while (if (i < 2 || a > 0) i < 2 else return 7) {
        invariant { 0 <= i && i <= 2 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 71. The `return` behind `&&`. */
fun condReturnAnd(a: Int): Int {
    ensures { r: Int -> r == 71 }
    var i = 0
    while (i < 3 && (if (i == 1) return 70 + i else true)) {
        invariant { 0 <= i && i <= 1 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 71. */
fun condReturnAndWrong(a: Int): Int {
    ensures { r: Int -> r == 8 }
    var i = 0
    while (i < 3 && (if (i == 1) return 70 + i else true)) {
        invariant { 0 <= i && i <= 1 }
        decreases { 3 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 9 for a > 5, else 8. The `return` in the third branch of a `when`. */
fun condReturnThird(a: Int): Int {
    ensures { r: Int -> if (a > 5) r == 9 else r == 8 }
    var i = 0
    while (when { i < 2 -> true; a <= 5 -> false; else -> return 9 }) {
        invariant { 0 <= i && i <= 2 }
        decreases { 2 - i }
        i = i + 1
    }
    return 8
}

/** JVM: 9 for a > 5, else 8. */
fun condReturnThirdWrong(a: Int): Int {
    ensures { r: Int -> r == 8 }
    var i = 0
    while (when { i < 2 -> true; a <= 5 -> false; else -> return 9 }) {
        invariant { 0 <= i && i <= 2 }
        decreases { 2 - i }
        i = i + 1
    }
    return 8
}
