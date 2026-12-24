package bank.core
import korrekt.*

data class Acc(val id: Int, val balance: Long)
sealed interface Res
data class Ok(val from: Acc, val to: Acc) : Res
data class No(val missing: Long) : Res

fun midpointNaive(lo: Int, hi: Int): Int {
    requires { 0 <= lo && lo <= hi }
    ensures { r: Int -> lo <= r && r <= hi }
    return (lo + hi) / 2
}

/** Credits the amount twice. */
fun transferDouble(from: Acc, to: Acc, amount: Long): Res {
    requires { 0 <= from.balance && from.balance <= 1_000_000_000 && 0 <= to.balance && to.balance <= 1_000_000_000 && 0 < amount }
    ensures { r: Res -> r !is Ok || r.from.balance + r.to.balance == from.balance + to.balance }
    if (from.balance < amount) return No(amount - from.balance)
    return Ok(from.copy(balance = from.balance - amount), to.copy(balance = to.balance + 2 * amount))
}

/** Lock check inverted. */
fun mayLogIn(lockedUntil: Long?, now: Long): Boolean {
    ensures { r: Boolean -> !r || lockedUntil == null || lockedUntil <= now }
    return lockedUntil == null || now < lockedUntil
}

fun divide(a: Int, b: Int): Int = a / b
