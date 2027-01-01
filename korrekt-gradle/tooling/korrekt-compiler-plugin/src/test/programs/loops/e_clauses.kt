package bank.core

import korrekt.*

// A clause that nobody reads is refused: `requires` and `ensures` at the start of a loop body, `invariant` at the start of a function,
// and a measure next to another one where the two count as none. The Lean backend leaves each of them out without a word and proves
// every function of this file. `JVM:` says what the function returns there.
// The first four were proved by this backend too, before it refused such clauses.

/** JVM: 3. */
fun ensuresInWhile(a: Int): Int {
    var i = 0
    while (i < 3) {
        ensures { r: Int -> r == 77 }
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}

/** JVM: 3, for every a. */
fun requiresInWhile(a: Int): Int {
    var i = 0
    while (i < 3) {
        requires { a > 100 }
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}

/** JVM: 0. Two clauses are refused; the first one is reported. */
fun requiresInFor(a: Int): Int {
    var s = 0
    for (i in 0 until 3) {
        requires { a > 100 }
        ensures { r: Int -> r == 77 }
        invariant { s == 0 }
    }
    return s
}

/** JVM: a. */
fun invariantInFunction(a: Int): Int {
    invariant { a > 100 }
    return a
}

/** JVM: 0. `..<`, a clause without a parameter, behind the invariant. */
fun ensuresInRangeUntil(a: Int): Int {
    var s = 0
    for (i in 0..<3) {
        invariant { s == 0 }
        ensures { s == 77 }
    }
    return s
}

/** JVM: 0. The clause is the whole body. */
fun requiresAsBody(a: Int): Int {
    var s = 0
    for (i in 0 until 3) requires { a > 100 }
    return s
}

/** JVM: 0. The loop inside. */
fun ensuresInInner(a: Int): Int {
    var s = 0
    for (i in 0 until 3) {
        invariant { s == 0 }
        for (j in 0 until 3) {
            invariant { s == 0 }
            ensures { s == 77 }
        }
    }
    return s
}

/** JVM: 3 for a > 0, else 0. A loop in a branch. */
fun requiresInBranch(a: Int): Int {
    var i = 0
    if (a > 0) {
        while (i < 3) {
            invariant { 0 <= i && i <= 3 }
            requires { a > 100 }
            decreases { 3 - i }
            i = i + 1
        }
    }
    return i
}

/** The loop of an inline function is verified where the function is used. */
inline fun each(n: Int, f: (Int) -> Unit) { for (i in 0 until n) { ensures { n == 77 }; f(i) } }

/** JVM: 0. */
fun ensuresInTemplate(a: Int): Int {
    var s = 0
    each(3) { s = 0 }
    return s
}

/** JVM: a. Behind the clauses of a function, and false. */
fun invariantBehind(a: Int): Int {
    requires { a < 10 }
    ensures { r: Int -> r == a }
    invariant { false }
    return a
}

/** JVM: 0 for a >= 0. */
fun invariantInRecursive(a: Int): Int {
    requires { a >= 0 }
    invariant { a > 100 }
    decreases { a }
    return if (a == 0) 0 else invariantInRecursive(a - 1)
}

/** JVM: returns. */
fun invariantInUnit(a: Int) {
    invariant { a > 100 }
}

/** JVM: 7. */
val seven: Int get() { invariant { false }; return 7 }

/** JVM: twice the number. */
fun Int.twice(): Int { invariant { this > 100 }; requires { this >= 0 && this <= 1000 }; return this * 2 }

/** JVM: 0. Alone, each of the two measures is refused: it does not get smaller. Two were none, and the loop had the generated one. */
fun twoMeasuresInFor(a: Int): Int {
    var s = 0
    for (i in 0 until 3) {
        decreases { 7 + a }
        decreases { 5 + a }
        invariant { s == 0 }
    }
    return s
}

/** JVM: 0. */
fun twoMeasuresInRepeat(a: Int): Int {
    var s = 0
    repeat(3) {
        decreases { 7 + a }
        invariant { s == 0 }
        decreases { 5 + a }
    }
    return s
}

/** JVM: 0. One measure at the loop and one in a lambda that runs in it: the frontend puts the lambda's clauses in front of the loop's. */
fun measureInLambdaToo(a: Int): Int {
    var s = 0
    for (i in 0 until 3) {
        invariant { s == 0 }
        decreases { 3 - i }
        val step = { x: Int -> decreases { 9 + a }; x + 0 }
        s = step(s)
    }
    return s
}

fun lim(x: Int): Int { requires { x >= 0 && x < 100 }; return x + 1 }

/** JVM: a. Without recursion nothing asks for a measure. Alone, each of the two is refused for the call in it. */
fun twoMeasuresInFunction(a: Int): Int {
    decreases { lim(a) }
    decreases { lim(a) }
    return a
}
