package shelf.core

import korrekt.*

// 1. A decision: ranges in the types, a sealed result, and contracts that say when each result comes.

public const val MAX_WEIGHT: Int = 1_000_000

public data class Weight(val grams: Int) {
    init { require(grams in 1..MAX_WEIGHT) } // stays in the compiled code, and every proof can rely on it
}

public sealed interface Answer
public data class Fits(val left: Int) : Answer
public data class TooHeavy(val excess: Int) : Answer

public fun check(free: Int, w: Weight): Answer {
    // "Fits, exactly if ...": with "if it fits, then ..." alone, a function that always refuses would be correct.
    ensures { r: Answer -> r is Fits == (w.grams <= free) }
    ensures { r: Answer -> r !is Fits || r.left == free - w.grams }
    ensures { r: Answer -> r !is TooHeavy || free < 0 || r.excess == w.grams - free }
    if (w.grams <= free) return Fits(free - w.grams)
    return TooHeavy(if (free < 0) w.grams else w.grams - free) // without the `if`: overflow for free = Int.MIN_VALUE
}

// 2. A loop: the invariant says what is true before every round.

internal fun price(base: Int, days: Int): Int {
    requires { base in 0..1000 && days in 0..366 }
    ensures { r: Int -> r == base * days }
    var sum = 0
    for (d in 0 until days) {
        invariant { sum == base * d }
        sum += base
    }
    return sum
}

// 3. A law: nobody calls it. It says something about two calls that no single contract can say.

internal fun heavierIsNeverBetter(free: Int, a: Weight, b: Weight): Boolean {
    requires { a.grams <= b.grams }
    ensures { r: Boolean -> r }
    return check(free, b) !is Fits || check(free, a) is Fits
}
