package bank.core

import korrekt.*

data class Account(val id: Int, val balance: Long)

sealed interface TransferResult
data class Done(val from: Account, val to: Account) : TransferResult
data class InsufficientFunds(val missing: Long) : TransferResult
data object InvalidAmount : TransferResult

fun transfer(from: Account, to: Account, amount: Long): TransferResult {
    requires { from.balance >= 0 && to.balance >= 0 && from.balance + to.balance <= Long.MAX_VALUE }
    ensures { r: TransferResult ->
        r !is Done ||
            (r.from.balance + r.to.balance == from.balance + to.balance &&
                r.from.balance >= 0 && r.from.id == from.id && r.to.id == to.id)
    }
    ensures { r: TransferResult -> r !is InsufficientFunds || r.missing > 0 }
    if (amount <= 0) return InvalidAmount
    if (from.balance < amount) return InsufficientFunds(amount - from.balance)
    return Done(
        from = from.copy(balance = from.balance - amount),
        to = Account(to.id, to.balance + amount),
    )
}

/** Uses only the contract of transfer. */
fun transferTotal(a: Account, b: Account, amount: Long): Long {
    requires { a.balance >= 0 && b.balance >= 0 && a.balance + b.balance <= Long.MAX_VALUE }
    ensures { r: Long -> r == a.balance + b.balance }
    return when (val r = transfer(a, b, amount)) {
        is Done -> r.from.balance + r.to.balance
        is InsufficientFunds -> a.balance + b.balance
        InvalidAmount -> a.balance + b.balance
    }
}
