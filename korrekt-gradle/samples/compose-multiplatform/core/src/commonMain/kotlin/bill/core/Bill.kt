package bill.core

import korrekt.*

public const val MAX_TOTAL: Long = 9_999_999L
public const val MAX_TIP: Int = 30
public const val MAX_PEOPLE: Int = 20

/** Everything the screen shows is derived from this state. Amounts are in cents. */
public data class Bill(val total: Long = 0, val tipPercent: Int = 10, val people: Int = 2) {
    init {
        require(total in 0..MAX_TOTAL && people in 1..MAX_PEOPLE)
        require(tipPercent in 0..MAX_TIP && tipPercent % 5 == 0) // otherwise LessTip could go below zero
    }
}

public sealed interface Event
public data class Digit(val value: Int) : Event { init { require(value in 0..9) } }
public data object Backspace : Event
public data object Clear : Event
public data object MoreTip : Event
public data object LessTip : Event
public data object MorePeople : Event
public data object FewerPeople : Event

/** Appends a digit, as on a pocket calculator; ignored if the amount would get too large. */
internal fun type(bill: Bill, digit: Digit): Bill =
    if (bill.total * 10 + digit.value <= MAX_TOTAL) bill.copy(total = bill.total * 10 + digit.value) else bill

internal fun erase(bill: Bill): Bill = bill.copy(total = bill.total / 10)

/** There is no invalid state to handle: every bill satisfies its `init` check, for every order of events. */
public fun reduce(bill: Bill, event: Event): Bill {
    // Typing changes the amount only, the other buttons never do.
    ensures { r: Bill -> event !is Digit || (r.tipPercent == bill.tipPercent && r.people == bill.people) }
    ensures { r: Bill -> event is Digit || event is Backspace || event is Clear || r.total == bill.total }
    return when (event) {
        is Digit -> type(bill, event)
        is Backspace -> erase(bill)
        is Clear -> Bill()
        is MoreTip -> if (bill.tipPercent < MAX_TIP) bill.copy(tipPercent = bill.tipPercent + 5) else bill
        is LessTip -> if (bill.tipPercent > 0) bill.copy(tipPercent = bill.tipPercent - 5) else bill
        is MorePeople -> if (bill.people < MAX_PEOPLE) bill.copy(people = bill.people + 1) else bill
        is FewerPeople -> if (bill.people > 1) bill.copy(people = bill.people - 1) else bill
    }
}

/** What everybody pays: [oneCentMore] people pay a cent more than [share], so that the restaurant gets exactly the sum. */
public data class Split(val tip: Long, val share: Long, val oneCentMore: Int)

/** The tip, rounded to the nearest cent. */
internal fun tip(bill: Bill): Long {
    ensures { r: Long -> r in 0..bill.total && 100 * r - bill.total * bill.tipPercent in -50..50 }
    return (bill.total * bill.tipPercent + 50) / 100
}

public fun split(bill: Bill): Split {
    ensures { r: Split -> r.share * bill.people + r.oneCentMore == bill.total + r.tip }
    ensures { r: Split -> r.oneCentMore in 0 until bill.people && r.share >= 0 }
    ensures { r: Split -> r.tip == tip(bill) }
    val tip = tip(bill)
    val sum = bill.total + tip
    return Split(tip, sum / bill.people, (sum % bill.people).toInt())
}

/** Backspace takes back a digit that was accepted. */
internal fun eraseUndoesType(bill: Bill, digit: Digit): Boolean {
    ensures { r: Boolean -> r }
    val typed = type(bill, digit)
    return typed == bill || erase(typed) == bill
}
