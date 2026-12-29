package bank.core

import korrekt.*

// Jumps to an outer loop. They were once translated like a jump to the inner one, which proved wrong results.

/** On the JVM this returns 1000: `x = 5` is never reached. */
fun outerBreak(): Int {
    ensures { r: Int -> r % 1000 == 5 * (r / 1000) && r / 1000 in 0..1 }
    var i = 0
    var x = 0
    outer@ while (i < 1) {
        decreases { 1 - i }
        invariant { i in 0..1 && x == 5 * i }
        i++
        var j = 0
        while (j < 1) {
            decreases { 1 - j }
            invariant { j in 0..1 && i == 1 }
            j++
            break@outer // ! outer loop
        }
        x = 5
    }
    return 1000 * i + x
}
fun outerContinue(): Int {
    var x = 0
    outer@ for (i in 0 until 3) {
        for (j in 0 until 3) { if (j == 1) continue@outer } // ! outer loop
        x = 1
    }
    return x
}
