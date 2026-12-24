package bank.core

import korrekt.*

public const val MAX_BALANCE: Long = 1_000_000_000_00L
public const val MAX_OVERDRAFT: Long = 100_000_00L
public const val DAILY_LIMIT: Long = 10_000_00L

public enum class Currency { EUR, USD, CHF }

/** All amounts are in cents. */
public data class Account(
    val id: String,
    val currency: Currency,
    val balance: Long,
    val overdraft: Long,
    val frozen: Boolean,
) {
    init {
        require(overdraft in 0..MAX_OVERDRAFT) { "overdraft out of range" }
        require(balance in -overdraft..MAX_BALANCE) { "balance out of range" }
    }

    /** What can be taken from the account right now. */
    val available: Long get() = balance + overdraft
}

public enum class Refusal { SAME_ACCOUNT, ACCOUNT_FROZEN, CURRENCY_MISMATCH, INVALID_AMOUNT, DAILY_LIMIT_EXCEEDED, INSUFFICIENT_FUNDS, RECIPIENT_LIMIT_EXCEEDED }

public sealed interface TransferDecision
public data class Booked(val from: Account, val to: Account, val fee: Long) : TransferDecision
public data class Refused(val reason: Refusal) : TransferDecision

/** 0.15 percent, rounded up to a full cent. */
internal fun feeFor(amount: Long): Long {
    requires { amount in 1..DAILY_LIMIT }
    ensures { r: Long -> r in 1..amount }
    ensures { r: Long -> r * 10_000 >= amount * 15 && (r - 1) * 10_000 < amount * 15 }
    return (amount * 15 + 9_999) / 10_000
}

/**
 * Decides a transfer of [amount]. The fee is charged to the sender on top.
 * [spentToday] is what the sender has already transferred today, without fees.
 */
public fun decideTransfer(from: Account, to: Account, amount: Long, spentToday: Long): TransferDecision {
    // No money appears or disappears.
    ensures { r: TransferDecision -> r !is Booked || from.balance + to.balance == r.from.balance + r.to.balance + r.fee }
    ensures { r: TransferDecision -> r !is Booked || (r.to.balance == to.balance + amount && amount > 0) }
    // Only the balances change.
    ensures { r: TransferDecision -> r !is Booked || (r.from == from.copy(balance = r.from.balance) && r.to == to.copy(balance = r.to.balance)) }
    // The rules of the bank.
    ensures { r: TransferDecision -> r !is Booked || (!from.frozen && !to.frozen && from.id != to.id && from.currency == to.currency) }
    ensures { r: TransferDecision -> r !is Booked || spentToday + amount <= DAILY_LIMIT }
    // Refusing everything would satisfy all of the above, so: the reason for a refusal is true.
    ensures { r: TransferDecision ->
        r !is Refused || when (r.reason) {
            Refusal.SAME_ACCOUNT -> from.id == to.id
            Refusal.ACCOUNT_FROZEN -> from.frozen || to.frozen
            Refusal.CURRENCY_MISMATCH -> from.currency != to.currency
            Refusal.INVALID_AMOUNT -> amount <= 0
            Refusal.DAILY_LIMIT_EXCEEDED -> spentToday < 0 || spentToday + amount > DAILY_LIMIT
            Refusal.INSUFFICIENT_FUNDS -> from.balance + from.overdraft < amount + feeFor(amount)
            Refusal.RECIPIENT_LIMIT_EXCEEDED -> to.balance + amount > MAX_BALANCE
        }
    }
    if (from.id == to.id) return Refused(Refusal.SAME_ACCOUNT)
    if (from.frozen || to.frozen) return Refused(Refusal.ACCOUNT_FROZEN)
    if (from.currency != to.currency) return Refused(Refusal.CURRENCY_MISMATCH)
    if (amount <= 0) return Refused(Refusal.INVALID_AMOUNT)
    // Not `amount + spentToday > DAILY_LIMIT`: that sum wraps around for a huge amount, and the check would pass.
    if (spentToday !in 0..DAILY_LIMIT || amount > DAILY_LIMIT - spentToday) return Refused(Refusal.DAILY_LIMIT_EXCEEDED)
    val fee = feeFor(amount)
    if (from.available < amount + fee) return Refused(Refusal.INSUFFICIENT_FUNDS)
    if (to.balance + amount > MAX_BALANCE) return Refused(Refusal.RECIPIENT_LIMIT_EXCEEDED)
    return Booked(
        from = from.copy(balance = from.balance - amount - fee),
        to = to.copy(balance = to.balance + amount),
        fee = fee,
    )
}
