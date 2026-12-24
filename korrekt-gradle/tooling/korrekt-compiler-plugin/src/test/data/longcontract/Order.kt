// The counterexample search has to cope with a contract of many clauses.
package bank.core.order

import korrekt.*

const val MAX_CENTS = 1_000_000_00L

/** The life cycle of an order. An `init` check runs for every caller, so the proofs may rely on it. */
sealed interface Order
data object Draft : Order
data class Placed(val total: Long, val paid: Long) : Order {
    init { require(total in 1..MAX_CENTS && paid in 0..total) }
}
data class Shipped(val total: Long) : Order
data class Cancelled(val refund: Long) : Order

sealed interface Command
data class Place(val total: Long) : Command
data class Pay(val amount: Long) : Command
data object Ship : Command
data object Cancel : Command

enum class Reason { WRONG_STATE, INVALID_AMOUNT, NOT_FULLY_PAID }

sealed interface Decision
data class Accepted(val order: Order) : Decision
data class Rejected(val reason: Reason) : Decision

fun decide(order: Order, command: Command): Decision {
    // Nothing is shipped before it is paid in full.
    ensures { r: Decision -> r !is Accepted || r.order !is Shipped || (order is Placed && order.paid == order.total) }
    // Cancelling returns exactly what was paid.
    ensures { r: Decision -> r !is Accepted || r.order !is Cancelled || r.order.refund == (if (order is Placed) order.paid else 0) }
    // An order starts with the requested price and nothing paid.
    ensures { r: Decision -> r !is Accepted || command !is Place || (r.order is Placed && r.order.total == command.total && r.order.paid == 0L) }
    // A payment is recorded in full, and the price does not change.
    ensures { r: Decision ->
        r !is Accepted || command !is Pay || order !is Placed || r.order !is Placed ||
            (r.order.paid == order.paid + command.amount && r.order.total == order.total)
    }
    // Refusing everything would satisfy all of the above, so: a valid command is accepted.
    ensures { r: Decision -> command !is Place || order !is Draft || command.total !in 1..MAX_CENTS || r is Accepted }
    ensures { r: Decision -> command !is Pay || order !is Placed || command.amount !in 1..order.total - order.paid || r is Accepted }
    ensures { r: Decision -> command !is Ship || order !is Placed || order.paid < order.total || r is Accepted }
    return when (command) {
        is Place ->
            if (order !is Draft) Rejected(Reason.WRONG_STATE)
            else if (command.total !in 2..MAX_CENTS) Rejected(Reason.INVALID_AMOUNT)
            else Accepted(Placed(command.total, paid = 0))
        is Pay ->
            if (order !is Placed) Rejected(Reason.WRONG_STATE)
            else if (command.amount !in 1..order.total - order.paid) Rejected(Reason.INVALID_AMOUNT)
            else Accepted(order.copy(paid = order.paid + command.amount))
        is Ship ->
            if (order !is Placed) Rejected(Reason.WRONG_STATE)
            else if (order.paid < order.total) Rejected(Reason.NOT_FULLY_PAID)
            else Accepted(Shipped(order.total))
        is Cancel -> when (order) {
            is Draft -> Accepted(Cancelled(refund = 0))
            is Placed -> Accepted(Cancelled(order.paid))
            is Shipped, is Cancelled -> Rejected(Reason.WRONG_STATE)
        }
    }
}
