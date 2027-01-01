package bank.core

import korrekt.*

fun noMeasure(n: Int): Int {
    var i = 0
    while (i < n) {
        invariant { i >= 0 }
        i = i + 1
    }
    return i
}

fun twoMeasures(n: Int): Int {
    var i = 0
    while (i < n) {
        decreases { n - i }
        decreases { n - i }
        i = i + 1
    }
    return i
}

fun doWhile(n: Int): Int {
    var i = 0
    do {
        i = i + 1
    } while (i < n)
    return i
}

fun closedRange(n: Int): Int {
    var s = 0
    for (i in 0..n) { s = s + 1 }
    return s
}

fun longRange(n: Long): Int {
    var s = 0
    for (i in 0L until n) { s = s + 1 }
    return s
}

fun stepRange(n: Int): Int {
    var s = 0
    for (i in 0 until n step 2) { s = s + 1 }
    return s
}

fun downRange(n: Int): Int {
    var s = 0
    for (i in n downTo 0) { s = s + 1 }
    return s
}

fun outerBreak(n: Int): Int {
    var s = 0
    outer@ for (i in 0 until n) {
        for (j in 0 until n) {
            if (j == 3) break@outer
            s = s + 1
        }
    }
    return s
}

fun outerContinue(n: Int): Int {
    var s = 0
    var i = 0
    outer@ while (i < n) {
        decreases { n - i }
        i = i + 1
        for (j in 0 until n) {
            if (j == 3) continue@outer
            s = s + 1
        }
    }
    return s
}

fun clauseLate(n: Int): Int {
    var i = 0
    while (i < n) {
        decreases { n - i }
        i = i + 1
        invariant { i >= 0 }
    }
    return i
}

fun conditionCounts(n: Int): Int {
    var i = 0
    while (i++ < n) {
        decreases { n - i }
    }
    return i
}

fun twice(x: Int): Int { requires { x >= 0 && x <= 1000 }; return 2 * x }

fun measureCalls(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = 0
    while (i < n) {
        decreases { twice(n) - i }
        i = i + 1
    }
    return i
}

/** Two things are wrong: what is wrong in the body is reported, the missing measure is not. */
fun bodyFirst(n: Int): Int {
    var i = 0
    while (i < n) {
        do { i = i + 1 } while (i < 0)
    }
    return i
}

/** The condition comes before the body. */
fun conditionFirst(n: Int): Int {
    var i = 0
    while (if (i < n) { do { i = i + 1 } while (i < 0); true } else false) {
        do { i = i + 1 } while (i < 0)
    }
    return i
}

/** The invariant comes before the measure, which is missing. */
fun invariantFirst(n: Int): Int {
    var i = 0
    while (i < n) {
        invariant { i++ >= 0 }
        i = i + 1
    }
    return i
}

/** The measure comes before what holds at the end. */
fun measureFirst(n: Int, b: Boolean): Int {
    var i = 0
    while (i++ < n) {
        decreases { b }
    }
    return i
}

/** A measure that is no number. */
fun measureKind(n: Int, b: Boolean): Int {
    var i = 0
    while (i < n) {
        decreases { b }
        i = i + 1
    }
    return i
}

/** A `break` in the condition of a loop belongs to the loop around it. */
fun breakInCondition(n: Int): Int {
    var i = 0
    while (i < n) {
        decreases { n - i }
        var j = 0
        while (if (j == 3) break else j < n) {
            decreases { n - j }
            j = j + 1
        }
        i = i + 1
    }
    return i
}
