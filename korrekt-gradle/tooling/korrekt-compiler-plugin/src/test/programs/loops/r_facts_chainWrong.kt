package bank.core

import korrekt.*

// The chains of r_facts_KKChain.kt, r_facts_KThenDef.kt and r_facts_KReqDef.kt with claims that are wrong: a function with a
// loop is known to the others by its contract only, and a contract that is wrong is not proved.

fun k(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == x + 1 }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

fun g(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == k(x) }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

/** Wrong: g(x) is x + 1. */
fun fWrong(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> g(x) == r }
    return x + 2
}

/** Wrong: the loop of gWrong adds 2, and k(x) is x + 1. */
fun gWrong(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == k(x) }
    var i = 0
    while (i < 2) {
        invariant { i >= 0 && i <= 2 }
        decreases { 2 - i }
        i = i + 1
    }
    return x + i
}

/** Right by its contract, whatever its code: a caller knows `r == k(x)` of gWrong and nothing else. */
fun usesWrong(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == x + 1 }
    return gWrong(x)
}

/** Wrong: nothing says what the loop of `loose` gives, so its value is not known to a caller. */
fun loose(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

fun usesLoose(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == x + 1 }
    return loose(x)
}

fun mentionsLoose(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == loose(x) }
    return x + 1
}

fun plain(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    return x + 1
}

fun g2(x: Int): Int {
    requires { plain(x) > 0 }
    ensures { r: Int -> r == 7 }
    var i = 0
    while (i < 7) {
        invariant { i >= 0 && i <= 7 }
        decreases { 7 - i }
        i = i + 1
    }
    return i
}

/** Wrong: g2(x) is 7. */
fun f3Wrong(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> g2(x) == r }
    return 8
}

/** Wrong: the call is outside of what g2 asks for (plain(-5) is -4). */
fun callsOutside(x: Int): Int {
    requires { x == -5 }
    ensures { r: Int -> r == 7 }
    return g2(x)
}
